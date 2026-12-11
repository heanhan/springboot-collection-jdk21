package com.example.sharding.algorithm;

import org.apache.shardingsphere.sharding.api.sharding.hint.HintShardingAlgorithm;
import org.apache.shardingsphere.sharding.api.sharding.hint.HintShardingValue;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Properties;

/**
 * 自定义 Hint 分表算法：把 HintManager 塞入的「分表下标」翻译成物理表名
 * （对应 YAML 中的 {@code type: TABLE_INDEX_FROM_HINT}）
 *
 * <p>与 {@link UserIdAbsModDatabaseShardingAlgorithm} 的关键差别：
 * <br>· Standard 算法从 <b>SQL 条件</b> 中取值（{@code where id = ?}），入参是单个值；
 * <br>· Hint 算法从 <b>线程上下文</b> 中取值（{@code HintManager.addTableShardingValue("表名", 1)}），
 * 入参是一组值，因此返回集合而不是单个名字；SQL 里<b>不需要</b>出现分片键。
 *
 * <p>适用场景：分片键不在 SQL 里，例如「先按用户算好分片，再执行一条完全不含用户 ID 的统计 SQL」，
 * 或者查询条件来自缓存/上游透传的提示值。代价是路由意图从 SQL 转移到了代码，
 * 必须保证「设置 Hint」和「执行 SQL」在<b>同一线程、同一 try-with-resources 作用域</b>内完成，
 * 否则 Hint 会污染线程池里复用的下一个请求。
 */
public final class RouteLogTableHintShardingAlgorithm implements HintShardingAlgorithm<Comparable<?>> {

    /**
     * 物理表名前缀
     */
    private static final String TABLE_PREFIX = "t_travel_route_log_";

    /**
     * SPI 初始化回调，本算法无需额外 props
     */
    @Override
    public void init(final Properties props) {
        // 表名前缀固定，无需配置；如需可配置可在此读取 props
    }

    /**
     * 根据 Hint 值计算目标表
     *
     * <p>Hint 值可以是下标（0 / 1），也可以是完整表名，两种写法都能命中，方便演示。
     */
    @Override
    public Collection<String> doSharding(final Collection<String> availableTargetNames, final HintShardingValue<Comparable<?>> shardingValue) {
        Collection<String> result = new LinkedHashSet<String>();
        for (Comparable<?> each : shardingValue.getValues()) {
            String value = String.valueOf(each);
            String candidate = value.startsWith(TABLE_PREFIX) ? value : TABLE_PREFIX + value;
            for (String availableTargetName : availableTargetNames) {
                if (availableTargetName.equals(candidate)) {
                    result.add(availableTargetName);
                }
            }
        }
        // Hint 未设置或全部未命中时返回全部节点，保证查询不至于报错（生产建议改为抛异常以暴露漏配）
        return result.isEmpty() ? availableTargetNames : result;
    }

    @Override
    public String getType() {
        return "TABLE_INDEX_FROM_HINT";
    }
}
