package com.example.sharding.algorithm;

import org.apache.shardingsphere.sharding.api.sharding.standard.PreciseShardingValue;
import org.apache.shardingsphere.sharding.api.sharding.standard.RangeShardingValue;
import org.apache.shardingsphere.sharding.api.sharding.standard.StandardShardingAlgorithm;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

/**
 * 自定义取余算法：按分片键的绝对值取余挑选目标节点，<b>既能当分库算法也能当分表算法</b>
 * （对应 YAML 中的 {@code type: ABS_MOD}，另可被内置 CLASS_BASED 算法包装复用）
 *
 * <p><b>为什么场景一不直接用内置的 MOD？</b>
 * <br>这是 ShardingSphere 5.4+ 一条很容易被忽略的硬性约束，源码为证：
 * <br>{@code ModShardingAlgorithm implements StandardShardingAlgorithm, ShardingAutoTableAlgorithm}
 * ——它同时实现了「自动分表算法」标记接口（要提供 {@code getAutoTablesAmount()}）；
 * 而 {@code ShardingRule.checkManualShardingAlgorithm()} 明确规定：
 * 写在 {@code tables:} 段（手工枚举 actualDataNodes）的规则<b>不得</b>引用 {@code ShardingAutoTableAlgorithm}，
 * 否则首次连库即抛 {@code Algorithm 'ModShardingAlgorithm' initialization failed, reason is:
 * `t_travel_order` tables sharding configuration can not use auto sharding algorithm.}
 * <br>本模块实测过这条改动：该异常发生在 Hibernate 取元数据的 {@code getConnection()} 里，
 * 被降级成 {@code HHH000342} 警告，应用照常启动、接口全部返回 {@code code:500}，
 * 真正的提示在 {@code ShardingTutorialStartupReporter} 的「数据源自检」日志（推导见 docs §3.1、§7.3）。
 * <br>同理被禁的还有 HASH_MOD、AUTO_INTERVAL、VOLUME_RANGE、BOUNDARY_RANGE；
 * 它们只能配在 {@code autoTables:} 段。可在 {@code tables:} 段使用的内置算法只有
 * INLINE、COMPLEX_INLINE、INTERVAL、CLASS_BASED、HINT_INLINE。
 *
 * <p><b>那为什么不干脆改用 autoTables？</b>
 * <br>{@code ShardingTable} 处理 autoTables 的构造器里把分库策略写死成 {@code NoneShardingStrategy}，
 * 而 {@code NoneShardingStrategy.doSharding()} 直接 {@code return availableTargetNames}（全部数据源）。
 * 也就是说 autoTables 只能「分表不分库」，一旦 actualDataSources 写了两个库，同一条 INSERT 会落到两个库造成重复。
 * 本案例要演示的是「user_id 分库 + id 分表」的双维度路由，只能走 tables + 自定义非自动算法这条路。
 *
 * <p><b>算法本身与内置 MOD 的异同</b>
 * <br>相同：都是「分片键对 sharding-count 取余」。
 * <br>不同：内置 MOD 用 {@code BigInteger.mod()}（欧几里得取余，恒非负），本算法用 {@code Math.abs(v % count)}
 * （先按 Java 余数取符号再取绝对值）。正数分片键两者结果一致，负数分片键结果不同，
 * 详见 docs/shardingsphere-learning-guide.md §7.1 的对照表。
 *
 * <p>目标节点名的匹配采取「先按后缀数字，再按名称排序取下标」两级策略：
 * {@code ds_0/ds_1}、{@code t_travel_order_0/t_travel_order_1}、{@code ds0/ds1} 都能直接按后缀命中；
 * 若节点名不带数字后缀（例如 {@code ds_shanghai}），则退化为按名称字典序取第 index 个，仍然稳定可复现。
 */
public final class AbsModShardingAlgorithm implements StandardShardingAlgorithm<Comparable<?>> {

    /**
     * 分片数量，必填；对应规则文件 shardingAlgorithms.xxx.props.sharding-count
     */
    private static final String SHARDING_COUNT_KEY = "sharding-count";

    private int shardingCount;

    /**
     * SPI / CLASS_BASED 两条路都会回调这里读取 props
     */
    @Override
    public void init(final Properties props) {
        String configured = props.getProperty(SHARDING_COUNT_KEY);
        if (null == configured || configured.trim().isEmpty()) {
            throw new IllegalArgumentException("ABS_MOD 必须配置 sharding-count（正整数），当前规则文件未提供该属性");
        }
        shardingCount = Integer.parseInt(configured.trim());
        if (shardingCount <= 0) {
            throw new IllegalArgumentException("sharding-count 必须是正整数，当前配置为：" + configured);
        }
    }

    /**
     * 精确分片：{@code =} / {@code IN} 条件，每个分片键值算出唯一一个目标节点
     */
    @Override
    public String doSharding(final Collection<String> availableTargetNames, final PreciseShardingValue<Comparable<?>> shardingValue) {
        long index = Math.abs(toLong(shardingValue.getValue()) % shardingCount);
        return resolveTarget(availableTargetNames, index);
    }

    /**
     * 范围分片：{@code BETWEEN} / {@code >} / {@code <} 条件
     *
     * <p>取舍与内置 MOD 一致：区间无界、或区间跨度已经不小于分片数时，取余后必然覆盖全部分片，
     * 此时直接返回全部节点（裁剪没有意义，还会漏数据）；只有区间足够窄时才逐值枚举，把路由收敛下来。
     * 这也是分库分表的一条通用经验：<b>数值取余类分片键上的范围条件几乎等于全路由</b>，
     * 需要裁剪就得改用时间或哈希桶之类「值域与落点相关」的算法。
     */
    @Override
    public Collection<String> doSharding(final Collection<String> availableTargetNames, final RangeShardingValue<Comparable<?>> shardingValue) {
        if (!shardingValue.getValueRange().hasLowerBound() || !shardingValue.getValueRange().hasUpperBound()) {
            return availableTargetNames;
        }
        long lower = toLong(shardingValue.getValueRange().lowerEndpoint());
        long upper = toLong(shardingValue.getValueRange().upperEndpoint());
        if (upper - lower >= shardingCount) {
            return availableTargetNames;
        }
        Set<String> result = new LinkedHashSet<String>();
        for (long value = lower; value <= upper; value++) {
            result.add(resolveTarget(availableTargetNames, Math.abs(value % shardingCount)));
        }
        return result;
    }

    /**
     * 算法类型名，规则文件里 {@code type: ABS_MOD} 与此处一一对应（大小写敏感）
     */
    @Override
    public String getType() {
        return "ABS_MOD";
    }

    /**
     * 下标转目标节点名：优先匹配「结尾数字等于该下标」的节点，其次按名称字典序取下标位置
     */
    private String resolveTarget(final Collection<String> availableTargetNames, final long index) {
        for (String each : availableTargetNames) {
            if (index == trailingNumber(each)) {
                return each;
            }
        }
        List<String> sortedTargets = new ArrayList<String>(availableTargetNames);
        Collections.sort(sortedTargets);
        if (index >= sortedTargets.size()) {
            throw new IllegalStateException(String.format(
                    "分片下标 %d 超出候选节点数量 %d，请检查 sharding-count 与 actualDataNodes 是否一致（候选节点：%s）",
                    index, sortedTargets.size(), sortedTargets));
        }
        return sortedTargets.get((int) index);
    }

    /**
     * 取节点名结尾的连续数字，没有数字后缀时返回 -1
     */
    private long trailingNumber(final String targetName) {
        int start = targetName.length();
        while (start > 0 && Character.isDigit(targetName.charAt(start - 1))) {
            start--;
        }
        if (start == targetName.length()) {
            return -1L;
        }
        String digits = targetName.substring(start);
        // 后缀按数值比较，因此 _0/_1 与补零写法 _00/_01 都能还原成同一个下标
        return Long.parseLong(digits);
    }

    /**
     * 分片键值转 long：兼容 Long、Integer、字符串等绑定形态
     */
    private long toLong(final Comparable<?> value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value instanceof CharSequence) {
            return Long.parseLong(value.toString().trim());
        }
        throw new IllegalStateException("ABS_MOD 只支持数值型分片键，实际收到类型：" + value.getClass().getName());
    }
}
