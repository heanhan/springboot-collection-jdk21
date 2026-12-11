package com.example.sharding.algorithm;

import org.apache.shardingsphere.sharding.api.sharding.standard.PreciseShardingValue;
import org.apache.shardingsphere.sharding.api.sharding.standard.RangeShardingValue;
import org.apache.shardingsphere.sharding.api.sharding.standard.StandardShardingAlgorithm;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Properties;
import java.util.Set;

/**
 * 自定义分表算法：按 comment_date 落到 {@code t_travel_comment_yyyyMM} 月表（对应 YAML 中的 {@code type: COMMENT_MONTH_TABLE}）
 *
 * <p>这是「按时间分表」的另一种思路，和内置 INTERVAL 算法相比：
 * <br>· INTERVAL 靠 {@code datetime-lower}/{@code datetime-upper} 圈定区间，超出区间的值直接报错，且要求表名后缀格式与配置严格对应；
 * <br>· 本算法只在<b>实际存在的候选表</b>里找后缀匹配的那张，配合 {@code actualDataNodes} 显式列出节点，
 * 新增月份只需要改一行配置，不会因为「日期越过 upper」而让整条 SQL 失败。
 *
 * <p>精确分片（{@code comment_date = ?}）返回一张表；范围分片（{@code BETWEEN}）把区间覆盖到的每个月表都返回，
 * 由 ShardingSphere 的归并引擎做多路结果集合并——这正是范围查询必然「扇出」的原因，也是按时间分表时
 * 需要提醒业务方「范围尽量收敛到单月」的性能依据。
 */
public final class CommentMonthTableShardingAlgorithm implements StandardShardingAlgorithm<Comparable<?>> {

    /**
     * 物理表名后缀格式，与建表脚本中的 t_travel_comment_202510 保持一致
     */
    private static final DateTimeFormatter SUFFIX_FORMATTER = DateTimeFormatter.ofPattern("yyyyMM");

    /**
     * 表名前缀，用于从候选表名中截出后缀
     */
    private static final String LOGIC_TABLE_PREFIX = "t_travel_comment_";

    /**
     * 范围查询没有下界时的兜底起始月（建表脚本中最早的一张月表）
     */
    private static final YearMonth DEFAULT_LOWER_MONTH = YearMonth.of(2025, 10);

    /**
     * 范围查询没有上界时的兜底结束月（建表脚本中最晚的一张月表）
     */
    private static final YearMonth DEFAULT_UPPER_MONTH = YearMonth.of(2025, 12);

    /**
     * 精确分片：等值 / IN 条件，按日期算出目标月表名
     */
    @Override
    public String doSharding(final Collection<String> availableTargetNames, final PreciseShardingValue<Comparable<?>> shardingValue) {
        LocalDate commentDate = toLocalDate(shardingValue.getValue());
        String targetName = LOGIC_TABLE_PREFIX + SUFFIX_FORMATTER.format(commentDate);
        for (String each : availableTargetNames) {
            if (each.equals(targetName)) {
                return each;
            }
        }
        throw new IllegalStateException(String.format(
                "评价日期 %s 对应的月表 %s 不存在，请先建表并在 actualDataNodes 中登记该节点", commentDate, targetName));
    }

    /**
     * 范围分片：BETWEEN / 大于小于条件，逐月推进收集命中的表
     */
    @Override
    public Collection<String> doSharding(final Collection<String> availableTargetNames, final RangeShardingValue<Comparable<?>> shardingValue) {
        YearMonth lowerMonth = shardingValue.getValueRange().hasLowerBound()
                ? YearMonth.from(toLocalDate(shardingValue.getValueRange().lowerEndpoint()))
                : DEFAULT_LOWER_MONTH;
        YearMonth upperMonth = shardingValue.getValueRange().hasUpperBound()
                ? YearMonth.from(toLocalDate(shardingValue.getValueRange().upperEndpoint()))
                : DEFAULT_UPPER_MONTH;
        Set<String> result = new LinkedHashSet<String>();
        for (YearMonth month = lowerMonth; !month.isAfter(upperMonth); month = month.plusMonths(1)) {
            String targetName = LOGIC_TABLE_PREFIX + month.atDay(1).format(SUFFIX_FORMATTER);
            for (String each : availableTargetNames) {
                if (each.equals(targetName)) {
                    result.add(each);
                }
            }
        }
        // 区间完全落在未建表的月份时返回全部节点，交由归并引擎得到空结果，避免直接抛错影响读接口
        return result.isEmpty() ? availableTargetNames : result;
    }

    /**
     * 无 props 需要初始化，保留空实现便于后续扩展（例如把前缀、后缀格式做成可配置项）
     */
    @Override
    public void init(final Properties props) {
        // 本算法不依赖额外配置
    }

    @Override
    public String getType() {
        return "COMMENT_MONTH_TABLE";
    }

    /**
     * 分片键值转 LocalDate
     *
     * <p>Hibernate 传给 JDBC 的日期参数可能是 LocalDate、java.sql.Date、java.util.Date、LocalDateTime 或字符串，
     * 自定义算法必须把这些形态都收敛成同一种类型，否则同一条业务语句会因绑定类型不同而路由失败。
     */
    private LocalDate toLocalDate(final Comparable<?> value) {
        if (value instanceof LocalDate) {
            return (LocalDate) value;
        }
        if (value instanceof LocalDateTime) {
            return ((LocalDateTime) value).toLocalDate();
        }
        if (value instanceof java.sql.Date) {
            return ((java.sql.Date) value).toLocalDate();
        }
        if (value instanceof java.sql.Timestamp) {
            // java.sql.Timestamp 没有 toLocalDate()，它继承自 java.util.Date，需先转 LocalDateTime
            return ((java.sql.Timestamp) value).toLocalDateTime().toLocalDate();
        }
        if (value instanceof java.util.Date) {
            return new java.sql.Date(((java.util.Date) value).getTime()).toLocalDate();
        }
        if (value instanceof CharSequence) {
            String text = value.toString().trim();
            // 兼容 "2025-11-05" 与 "2025-11-05 10:00:00" 两种字符串入参
            if (text.length() > 10) {
                text = text.substring(0, 10);
            }
            return LocalDate.parse(text);
        }
        throw new IllegalStateException("COMMENT_MONTH_TABLE 只接受日期类型的分片键，实际收到类型：" + value.getClass().getName());
    }
}
