package com.example.sharding.algorithm;

import org.apache.shardingsphere.sharding.api.sharding.standard.PreciseShardingValue;
import org.apache.shardingsphere.sharding.api.sharding.standard.RangeShardingValue;
import org.apache.shardingsphere.sharding.api.sharding.standard.StandardShardingAlgorithm;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/**
 * 自定义分库算法：按 user_id 绝对值取余挑选数据源（对应 YAML 中的 {@code type: USER_ID_ABS_MOD_DB}）
 *
 * <p>实现分库分表算法只需三步：
 * <br>1）实现 {@link StandardShardingAlgorithm}（单分片键）或 ComplexKeysShardingAlgorithm（多分片键）；
 * <br>2）实现 {@code getType()}，返回值就是规则文件里 {@code shardingAlgorithms.xxx.type} 要写的名字；
 * <br>3）在 {@code META-INF/services/org.apache.shardingsphere.sharding.spi.ShardingAlgorithm} 中登记本类全名，
 * 让 ShardingSphere 的 SPI 能加载到它。
 *
 * <p>{@link #doSharding(Collection, PreciseShardingValue)} 处理 {@code =} / {@code IN} 这类精确条件，
 * 返回<b>唯一</b>目标数据源名；{@link #doSharding(Collection, RangeShardingValue)} 处理 {@code BETWEEN} 这类范围条件，
 * 返回<b>一组</b>目标数据源名。参数 {@code availableTargetNames} 是规则里声明的候选节点集合
 * （本案例是 ds_0、ds_1），返回值必须从中挑选，不能凭空造名字。
 *
 * <p>为什么要自己写而不直接用内置的 MOD？内置 {@code MOD} 内部用 {@code BigInteger.mod()}（欧几里得取余，
 * 结果恒为非负且按数学取模定义），本算法用 {@code Math.abs(value % count)}（Java 余数保留被除数符号后再取绝对值）。
 * 两者对正数分片键完全等价，对<b>负数</b>分片键结果不同：以 count=3、user_id=-4 为例，
 * 内置 MOD 落在 2，本算法落在 1。业务上若历史数据的落库规则是按 Java 余数计算的（例如老系统用 {@code %} 实现），
 * 迁移到 ShardingSphere 时就必须自定义算法才能保持路由一致——这也是「自定义算法」最常见真实动机：
 * <b>让路由规则与既有数据的分布规则严格对齐</b>，而不是随意换一种取余方式。
 */
public final class UserIdAbsModDatabaseShardingAlgorithm implements StandardShardingAlgorithm<Comparable<?>> {

    /**
     * 分片数量，与规则文件 shardingAlgorithms.xxx.props.sharding-count 对应
     */
    private static final String SHARDING_COUNT_KEY = "sharding-count";

    /**
     * 默认分片数，未配置 props 时使用
     */
    private static final int DEFAULT_SHARDING_COUNT = 1;

    private int shardingCount;

    /**
     * SPI 初始化回调，规则文件中的 props 在这里读取
     */
    @Override
    public void init(final Properties props) {
        String configured = props.getProperty(SHARDING_COUNT_KEY);
        if (null == configured || configured.trim().isEmpty()) {
            shardingCount = DEFAULT_SHARDING_COUNT;
            return;
        }
        shardingCount = Integer.parseInt(configured.trim());
        if (shardingCount <= 0) {
            throw new IllegalArgumentException("sharding-count 必须是正整数，当前配置为：" + configured);
        }
    }

    /**
     * 精确分片：user_id = ? 或 user_id IN (?, ?) 时调用
     */
    @Override
    public String doSharding(final Collection<String> availableTargetNames, final PreciseShardingValue<Comparable<?>> shardingValue) {
        long userId = toLong(shardingValue.getValue());
        int index = (int) Math.abs(userId % shardingCount);
        // 候选数据源顺序不保证稳定，排序后用下标定位，保证同一 user_id 始终路由到同一分片
        List<String> sortedTargets = new ArrayList<String>(availableTargetNames);
        Collections.sort(sortedTargets);
        if (index >= sortedTargets.size()) {
            throw new IllegalStateException(String.format(
                    "user_id=%d 计算出的分片下标 %d 超出候选数据源数量 %d，请检查 sharding-count 与 dataSources 是否一致",
                    userId, index, sortedTargets.size()));
        }
        return sortedTargets.get(index);
    }

    /**
     * 范围分片：user_id BETWEEN ? AND ? 时调用
     *
     * <p>用户 ID 的范围与实际落库分布没有对应关系（取余后天然打散），无法裁剪，
     * 因此这里直接返回全部候选节点——这也是分库场景下最常见的取舍：宁可全路由，也不能漏数据。
     */
    @Override
    public Collection<String> doSharding(final Collection<String> availableTargetNames, final RangeShardingValue<Comparable<?>> shardingValue) {
        return availableTargetNames;
    }

    /**
     * 算法类型名，必须与规则文件中的 type 完全一致（大小写敏感）
     */
    @Override
    public String getType() {
        return "USER_ID_ABS_MOD_DB";
    }

    /**
     * 分片键值转 long：JDBC 参数可能是 Long、Integer 或字符串，统一兼容
     */
    private long toLong(final Comparable<?> value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value instanceof CharSequence) {
            return Long.parseLong(value.toString().trim());
        }
        throw new IllegalStateException("USER_ID_ABS_MOD_DB 只支持数值型分片键，实际收到类型：" + value.getClass().getName());
    }
}
