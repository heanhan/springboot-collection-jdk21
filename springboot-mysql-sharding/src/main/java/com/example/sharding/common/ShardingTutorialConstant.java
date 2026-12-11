package com.example.sharding.common;

/**
 * 教程常量：集中定义规则文件与示例数据中反复出现的字面量
 *
 * <p>这些值必须与 {@code src/main/resources/sharding/*.yaml}、{@code sql/01-schema.sql} 保持一致。
 * 之所以写成常量而不是散落在各 Service 里，是因为分库分表 demo 的关键结论都依赖「用了哪个分片键值」——
 * 例如 user_id=1 必然落 ds_0、user_id=2 必然落 ds_1，改动常量前需要同时确认路由预期。
 */
public final class ShardingTutorialConstant {

    /**
     * 逻辑表：旅游订单（分库分表主表）
     */
    public static final String LOGIC_TABLE_TRAVEL_ORDER = "t_travel_order";

    /**
     * 逻辑表：订单明细（与订单表构成绑定表）
     */
    public static final String LOGIC_TABLE_TRAVEL_ORDER_ITEM = "t_travel_order_item";

    /**
     * 逻辑表：旅游产品（广播表）
     */
    public static final String LOGIC_TABLE_TRAVEL = "t_travel";

    /**
     * 逻辑表：评价（自定义按月分表）
     */
    public static final String LOGIC_TABLE_TRAVEL_COMMENT = "t_travel_comment";

    /**
     * 逻辑表：发票（分片审计示例表）
     */
    public static final String LOGIC_TABLE_TRAVEL_INVOICE = "t_travel_invoice";

    /**
     * 内置分片审计器名，必须与 sharding-rule.yaml 中 auditors 段的 key 完全一致（小写）
     */
    public static final String AUDIT_NAME_DML_SHARDING_CONDITIONS = "dml_sharding_conditions";

    /**
     * ShardingSphere 内联 SQL Hint：临时关闭指定审计器。
     *
     * <p>语法由 infra-common 的 SQLHintUtils 决定：以 {@code /* SHARDINGSPHERE_HINT: 键=值 *&#47;} 开头，
     * 键名取 SQLHintPropertiesKey.DISABLE_AUDIT_NAMES_KEY（别名 disableAuditNames 也可），
     * 多个审计器名用空格分隔。生效前提是该表 auditStrategy 配了 {@code allowHintDisable: true}
     * （见 ShardingSQLAuditor#audit）。
     *
     * <p>注意大小写：ShardingSQLAuditor 用 {@code disableAuditNames.contains(审计器名.toLowerCase())} 比较，
     * Hint 值本身不做归一化，所以这里必须写小写，写 DML_SHARDING_CONDITIONS 不生效。
     */
    public static final String SQL_HINT_DISABLE_AUDIT = "/* SHARDINGSPHERE_HINT: DISABLE_AUDIT_NAMES="
            + AUDIT_NAME_DML_SHARDING_CONDITIONS + " */";

    /**
     * 分库键：用户 ID
     */
    public static final String SHARDING_COLUMN_USER_ID = "user_id";

    /**
     * 场景一的库分片数（ds_0、ds_1）
     */
    public static final int DATABASE_SHARD_COUNT = 2;

    /**
     * 场景一的表分片数（每张表 _0、_1）
     */
    public static final int TABLE_SHARD_COUNT = 2;

    /**
     * 场景一总节点数 = 2 库 × 2 表 = 4，用于演示「不带分片键时扇出多少张表」
     */
    public static final int TOTAL_NODE_COUNT = DATABASE_SHARD_COUNT * TABLE_SHARD_COUNT;

    /**
     * 演示用户 ID：1 % 2 = 1，落 ds_1
     */
    public static final Long DEMO_USER_ID_ODD = 1L;

    /**
     * 演示用户 ID：2 % 2 = 0，落 ds_0
     */
    public static final Long DEMO_USER_ID_EVEN = 2L;

    /**
     * 演示用户 ID：3 % 2 = 1，与 DEMO_USER_ID_ODD 同库不同表，用于验证「同库不同表」
     */
    public static final Long DEMO_USER_ID_ODD_OTHER = 3L;

    /**
     * 负数用户 ID：本案例 sharding-count=2 时，-4 的 Java 余数与欧几里得取模结果相同（都落 ds_0）；
     * 若把分片数改为 3，内置 MOD 得到 2、自定义绝对值取余得到 1，差异才会显现（见算法类注释）
     */
    public static final Long DEMO_USER_ID_NEGATIVE = -4L;

    /**
     * 自定义分库场景的月份分表日期（2025-11 落 t_travel_comment_202511）
     */
    public static final String DEMO_COMMENT_DATE = "2025-11-05";

    /**
     * 影子库压测标记值：命中后写入影子库
     */
    public static final String STRESS_TAG_ON = "1";

    /**
     * 影子库正常流量标记值
     */
    public static final String STRESS_TAG_OFF = "0";

    /**
     * HintManager 强制走主库时使用的数据源逻辑名（读写分离规则中的逻辑数据源组名）
     */
    public static final String LOGIC_DATA_SOURCE_RW_GROUP = "travel_rw";

    /**
     * 读写分离场景的主库名，用于接口返回时说明预期路由结果
     */
    public static final String WRITE_DATA_SOURCE_NAME = "rw_master";

    /**
     * 教学接口的统一路径前缀
     */
    public static final String API_PREFIX = "/api/sharding";

    private ShardingTutorialConstant() {
        // 常量类不允许实例化
    }
}
