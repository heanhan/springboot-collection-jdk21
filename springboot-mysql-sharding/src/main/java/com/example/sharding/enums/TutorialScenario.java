package com.example.sharding.enums;

import lombok.Getter;

/**
 * 教程场景枚举：一个场景 = 一个 Spring Profile = 一份 ShardingSphere 规则文件
 *
 * <p>本模块刻意把「分库分表 / 自定义算法 / 读写分离 / 数据加密 / 影子库」拆成五个互不干扰的 profile，
 * 而不是把五种规则塞进同一个 YAML。原因是每个场景需要连接不同的库，混在一起时：
 * <br>· 元数据加载会同时访问所有库，某个库没建好就整体启动失败；
 * <br>· 日志里难以判断某条 SQL 究竟是被分片规则还是读写分离规则改写；
 * <br>· 学习者无法单独观察一种能力的效果。
 *
 * <p>切换方式：修改 {@code application.yml} 中 {@code spring.profiles.active} 的第二段，
 * 例如 {@code active: dev,readwrite}。启动日志会打印当前场景、规则文件与观察要点（见 ShardingTutorialStartupReporter）。
 */
@Getter
public enum TutorialScenario {

    /**
     * 场景一：标准分库分表。user_id 分库、id 分表、SNOWFLAKE 主键、绑定表 JOIN、广播表、分片审计
     */
    SHARDING("sharding", "classpath:sharding/sharding-rule.yaml",
            "分库分表（2 库 × 2 表）+ 主键生成 + 绑定表 + 广播表 + 分片审计",
            "观察 SQL 中的 t_travel_order 被改写成 t_travel_order_0/1；JOIN 订单明细时确认没有产生笛卡尔积；"
                    + "不带分片键查询时会路由到全部 4 张表（全表扫描型 SQL）；"
                    + "分片算法用自定义 ABS_MOD 与内置 CLASS_BASED 而非内置 MOD，原因见规则文件注释；"
                    + "分片审计挂在发票表 t_travel_invoice 上（/api/invoice/audit-compare），"
                    + "审计器连 SELECT 一起拦，所以不能挂在本场景要演示全路由的订单表上。"),

    /**
     * 场景二：自定义分片算法 SPI。user_id 分库、comment_date 按月分表
     */
    CUSTOM("custom", "classpath:sharding/custom-sharding-rule.yaml",
            "自定义 StandardShardingAlgorithm（按 user_id 绝对值取余分库 + 按月份分表）",
            "对比内置 MOD / INTERVAL 算法：路由过程发生在自己实现的 doSharding 里，"
                    + "可打断点确认精确分片与范围分片分别在什么时候被调用。"),

    /**
     * 场景三：读写分离。1 写 2 读，ROUND_ROBIN 负载均衡，事务内强制走主库
     */
    READWRITE("readwrite", "classpath:sharding/readwrite-splitting-rule.yaml",
            "读写分离（1 主 2 从）+ 负载均衡 + 事务内读主库",
            "同一个查询接口连续调用两次，观察 FROM 目标在 rw_slave_0 / rw_slave_1 之间轮转；"
                    + "INSERT 固定走 rw_master；事务中的 SELECT 因 transactionalReadQueryStrategy=PRIMARY 回到主库。"),

    /**
     * 场景四：数据加密。对上层应用透明地加密姓名 / 手机号 / 身份证
     */
    ENCRYPT("encrypt", "classpath:sharding/encrypt-rule.yaml",
            "透明数据加密（AES 密文列 + MD5 等值查询辅助列）",
            "SELECT 语句中出现的是逻辑列 real_name，实际执行的是 real_name_cipher；"
                    + "按 phone 等值查询会自动改写成 phone_assisted = MD5(明文+salt)，从而避免全表扫描解密。"),

    /**
     * 场景五：影子库。压测流量与生产流量物理隔离
     */
    SHADOW("shadow", "classpath:sharding/shadow-rule.yaml",
            "影子库（按 stress_tag 标记把压测写入导到独立库）",
            "stress_tag=1 的 INSERT 落到 sharding_shadow_test 库，stress_tag=0 落到 sharding_shadow_prod 库；"
                    + "查询不带该标记时始终读写生产库，压测数据不会污染真实报表。");

    /**
     * 对应的 Spring Profile 名，同时是 application-{profile}.yml 的文件名后缀
     */
    private final String profile;

    /**
     * 该 profile 下 spring.datasource.url 引用的规则文件位置
     */
    private final String ruleFile;

    /**
     * 场景标题，用于启动日志与 /tutorial/guide 接口返回
     */
    private final String title;

    /**
     * 学习时应重点观察的现象
     */
    private final String observation;

    TutorialScenario(final String profile, final String ruleFile, final String title, final String observation) {
        this.profile = profile;
        this.ruleFile = ruleFile;
        this.title = title;
        this.observation = observation;
    }

    /**
     * 按 profile 名查找场景，找不到返回 null（说明当前激活的是 dev/prod 等非教程 profile）
     */
    public static TutorialScenario findByProfile(final String profile) {
        if (null == profile || profile.trim().isEmpty()) {
            return null;
        }
        for (TutorialScenario each : values()) {
            if (each.profile.equalsIgnoreCase(profile.trim())) {
                return each;
            }
        }
        return null;
    }
}
