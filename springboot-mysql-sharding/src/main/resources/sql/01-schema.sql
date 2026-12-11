-- =====================================================================================
-- ShardingSphere-JDBC 学习案例初始化脚本（分库分表 / 自定义算法 / 读写分离 / 加密 / 影子库）
-- 目标实例：172.16.75.105:3306（本地开发虚拟机，MySQL 8）
-- 执行方式：mysql -h172.16.75.105 -uroot -p < src/main/resources/sql/01-schema.sql
--          或 bash scripts/init-sharding-mysql.sh
-- 说明：
--   1. 脚本可重复执行（IF NOT EXISTS），只新增不删除，不会破坏已有库表；
--   2. 每个 Spring Profile 对应一套独立库，避免场景之间互相干扰，便于单独启动验证；
--   3. 分片表的物理表名带分片下标（t_travel_order_0 / _1），应用侧只写逻辑表名 t_travel_order；
--   4. 分片表主键不使用 AUTO_INCREMENT：主键由 ShardingSphere 的 SNOWFLAKE 算法生成（见 YAML 中 keyGenerators）；
--   5. 读写分离 / 影子库场景下逻辑表即物理表（不分表），主键继续用 AUTO_INCREMENT。
-- =====================================================================================

-- -------------------------------------------------------------------------------------
-- 场景一（profile = sharding）：分库 + 分表 + 绑定表 + 广播表 + 分布式主键
-- 库：sharding_ds_0、sharding_ds_1
-- -------------------------------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS sharding_ds_0 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS sharding_ds_1 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

USE sharding_ds_0;

-- 旅游订单：分库键 user_id（2 库），分表键 id（2 表），主键由 SNOWFLAKE 生成
CREATE TABLE IF NOT EXISTS t_travel_order_0
(
    id                 BIGINT         NOT NULL COMMENT '订单ID，分表键，ShardingSphere SNOWFLAKE 生成（非数据库自增）',
    user_id            BIGINT         NOT NULL COMMENT '下单用户ID，分库键',
    travel_id          BIGINT         NOT NULL COMMENT '旅游线路ID，关联广播表 t_travel.id',
    travel_date        DATE           NOT NULL COMMENT '出行日期',
    total_amount       DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '订单总金额',
    order_status       VARCHAR(20)    NOT NULL DEFAULT 'CREATED' COMMENT '订单状态：CREATED/PAID/CANCELLED/FINISHED',
    remark             VARCHAR(200)   DEFAULT NULL COMMENT '备注',
    stress_tag         VARCHAR(8)     NOT NULL DEFAULT '0' COMMENT '压测标记：0正常流量 1压测流量（影子场景的路由依据，见 shadow-rule.yaml）',
    created_time       DATETIME       NOT NULL COMMENT '创建时间',
    last_modified_time DATETIME       NOT NULL COMMENT '最后修改时间',
    creator_id         BIGINT         DEFAULT NULL COMMENT '创建人ID',
    last_modifier_id   BIGINT         DEFAULT NULL COMMENT '最后修改人ID',
    is_deleted         TINYINT(1)     NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0无效 1有效',
    PRIMARY KEY (id),
    KEY idx_user_id (user_id),
    KEY idx_travel_date (travel_date)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '旅游订单（分片主表）';

CREATE TABLE IF NOT EXISTS t_travel_order_1 LIKE t_travel_order_0;

-- 旅游订单明细：与主表构成绑定表（同样按 user_id 分库、按 order_id 分表，路由结果天然对齐）
CREATE TABLE IF NOT EXISTS t_travel_order_item_0
(
    id                 BIGINT         NOT NULL COMMENT '明细ID，ShardingSphere SNOWFLAKE 生成',
    order_id           BIGINT         NOT NULL COMMENT '订单ID，分表键（与主表绑定）',
    user_id            BIGINT         NOT NULL COMMENT '下单用户ID，分库键',
    traveler_name      VARCHAR(64)    NOT NULL COMMENT '出行人姓名',
    traveler_id_card   VARCHAR(32)    NOT NULL COMMENT '出行人证件号',
    price              DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '单价',
    created_time       DATETIME       NOT NULL COMMENT '创建时间',
    last_modified_time DATETIME       NOT NULL COMMENT '最后修改时间',
    creator_id         BIGINT         DEFAULT NULL COMMENT '创建人ID',
    last_modifier_id   BIGINT         DEFAULT NULL COMMENT '最后修改人ID',
    is_deleted         TINYINT(1)     NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    PRIMARY KEY (id),
    KEY idx_order_id (order_id),
    KEY idx_user_id (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '旅游订单明细（绑定表）';

CREATE TABLE IF NOT EXISTS t_travel_order_item_1 LIKE t_travel_order_item_0;

-- 旅游线路：广播表（每个分库存一份完整数据，JOIN 时可与分片表在本地下推）
-- 广播表主键不使用自增：多库同时写入会得到不同自增值，案例由应用侧雪花 ID 显式赋值
CREATE TABLE IF NOT EXISTS t_travel
(
    id                 BIGINT         NOT NULL COMMENT '线路ID，应用侧雪花ID',
    travel_name        VARCHAR(128)   NOT NULL COMMENT '线路名称',
    destination        VARCHAR(64)    NOT NULL COMMENT '目的地',
    days               INT            NOT NULL DEFAULT 1 COMMENT '行程天数',
    price              DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '线路挂牌价',
    status             VARCHAR(20)    NOT NULL DEFAULT 'ON_SALE' COMMENT '上架状态：ON_SALE/OFF_SALE',
    created_time       DATETIME       NOT NULL COMMENT '创建时间',
    last_modified_time DATETIME       NOT NULL COMMENT '最后修改时间',
    creator_id         BIGINT         DEFAULT NULL COMMENT '创建人ID',
    last_modifier_id   BIGINT         DEFAULT NULL COMMENT '最后修改人ID',
    is_deleted         TINYINT(1)     NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    PRIMARY KEY (id),
    KEY idx_destination (destination)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '旅游线路（广播表）';

-- 链路日志：Hint 分表示例。刻意不设计分片键列，路由完全依赖代码中的 HintManager
CREATE TABLE IF NOT EXISTS t_travel_route_log_0
(
    id                 BIGINT       NOT NULL COMMENT '日志ID，ShardingSphere SNOWFLAKE 生成',
    trace_id           VARCHAR(64)  NOT NULL COMMENT '调用链ID（普通列，非分片键）',
    log_content        VARCHAR(500) NOT NULL COMMENT '日志内容',
    hint_target_index  VARCHAR(16)  DEFAULT NULL COMMENT '写入时 Hint 指定的分表下标，便于肉眼验证路由结果',
    created_time       DATETIME     NOT NULL COMMENT '创建时间',
    last_modified_time DATETIME     NOT NULL COMMENT '最后修改时间',
    creator_id         BIGINT       DEFAULT NULL COMMENT '创建人ID',
    last_modifier_id   BIGINT       DEFAULT NULL COMMENT '最后修改人ID',
    is_deleted         TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    PRIMARY KEY (id),
    KEY idx_trace_id (trace_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '链路日志（Hint 分表示例，无分片键）';

CREATE TABLE IF NOT EXISTS t_travel_route_log_1 LIKE t_travel_route_log_0;

-- 发票申请：分片审计（auditStrategy）专用表
-- 为什么单独建一张表，而不是把审计直接挂到 t_travel_order 上？
-- 5.5.3 的 DMLShardingConditionsShardingAuditAlgorithm 判定条件是「sqlStatement instanceof DMLStatement」，
-- 而 SelectStatement 正是 DMLStatement 的子类 —— 也就是说 SELECT 同样受审计约束。
-- 若挂在订单主表上，本场景演示「不带分片键就广播到 4 张表」的 /api/order/status、/range、/group 会直接被拦下，
-- 两个知识点互相打架。拆成独立表后：订单表专心演示路由，发票表专心演示审计。
CREATE TABLE IF NOT EXISTS t_travel_invoice_0
(
    id                 BIGINT         NOT NULL COMMENT '发票ID，ShardingSphere SNOWFLAKE 生成（分表键）',
    user_id            BIGINT         NOT NULL COMMENT '申请用户ID，分库键（审计要求 SQL 必须带上它）',
    order_id           BIGINT         NOT NULL COMMENT '关联订单ID',
    invoice_title      VARCHAR(128)   NOT NULL COMMENT '发票抬头',
    tax_no             VARCHAR(32)    DEFAULT NULL COMMENT '纳税人识别号',
    amount             DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '开票金额',
    invoice_status     VARCHAR(20)    NOT NULL DEFAULT 'APPLYING' COMMENT '开票状态：APPLYING/ISSUED/VOID',
    created_time       DATETIME       NOT NULL COMMENT '创建时间',
    last_modified_time DATETIME       NOT NULL COMMENT '最后修改时间',
    creator_id         BIGINT         DEFAULT NULL COMMENT '创建人ID',
    last_modifier_id   BIGINT         DEFAULT NULL COMMENT '最后修改人ID',
    is_deleted         TINYINT(1)     NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    PRIMARY KEY (id),
    KEY idx_user_id (user_id),
    KEY idx_order_id (order_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '旅游发票（分片审计示例，SQL 必须带分片键）';

CREATE TABLE IF NOT EXISTS t_travel_invoice_1 LIKE t_travel_invoice_0;

-- 第二个分片库：结构与第一个分片库完全一致（分库分表要求同一逻辑表在各分片结构相同）
USE sharding_ds_1;
CREATE TABLE IF NOT EXISTS t_travel_order_0 LIKE sharding_ds_0.t_travel_order_0;
CREATE TABLE IF NOT EXISTS t_travel_order_1 LIKE sharding_ds_0.t_travel_order_1;
CREATE TABLE IF NOT EXISTS t_travel_order_item_0 LIKE sharding_ds_0.t_travel_order_item_0;
CREATE TABLE IF NOT EXISTS t_travel_order_item_1 LIKE sharding_ds_0.t_travel_order_item_1;
CREATE TABLE IF NOT EXISTS t_travel LIKE sharding_ds_0.t_travel;
CREATE TABLE IF NOT EXISTS t_travel_route_log_0 LIKE sharding_ds_0.t_travel_route_log_0;
CREATE TABLE IF NOT EXISTS t_travel_route_log_1 LIKE sharding_ds_0.t_travel_route_log_1;
CREATE TABLE IF NOT EXISTS t_travel_invoice_0 LIKE sharding_ds_0.t_travel_invoice_0;
CREATE TABLE IF NOT EXISTS t_travel_invoice_1 LIKE sharding_ds_0.t_travel_invoice_1;

-- -------------------------------------------------------------------------------------
-- 场景二（profile = custom）：自定义分片算法（SPI）按出行月份分表
-- 库：sharding_custom_0、sharding_custom_1；表：t_travel_comment_yyyyMM（3 个月 × 2 库）
-- -------------------------------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS sharding_custom_0 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS sharding_custom_1 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

USE sharding_custom_0;
CREATE TABLE IF NOT EXISTS t_travel_comment_202510
(
    id                 BIGINT       NOT NULL COMMENT '评价ID，ShardingSphere SNOWFLAKE 生成',
    user_id            BIGINT       NOT NULL COMMENT '评价用户ID，分库键',
    travel_id          BIGINT       NOT NULL COMMENT '旅游线路ID',
    order_id           BIGINT       DEFAULT NULL COMMENT '关联订单ID',
    content            VARCHAR(500) NOT NULL COMMENT '评价内容',
    score              INT          NOT NULL DEFAULT 5 COMMENT '评分 1-5',
    comment_date       DATE         NOT NULL COMMENT '评价日期，分表键（自定义算法按 yyyyMM 取表下标）',
    created_time       DATETIME     NOT NULL COMMENT '创建时间',
    last_modified_time DATETIME     NOT NULL COMMENT '最后修改时间',
    creator_id         BIGINT       DEFAULT NULL COMMENT '创建人ID',
    last_modifier_id   BIGINT       DEFAULT NULL COMMENT '最后修改人ID',
    is_deleted         TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    PRIMARY KEY (id),
    KEY idx_comment_date (comment_date),
    KEY idx_user_id (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '旅游评价（自定义分片算法分表示例）';

CREATE TABLE IF NOT EXISTS t_travel_comment_202511 LIKE t_travel_comment_202510;
CREATE TABLE IF NOT EXISTS t_travel_comment_202512 LIKE t_travel_comment_202510;

USE sharding_custom_1;
CREATE TABLE IF NOT EXISTS t_travel_comment_202510 LIKE sharding_custom_0.t_travel_comment_202510;
CREATE TABLE IF NOT EXISTS t_travel_comment_202511 LIKE sharding_custom_0.t_travel_comment_202511;
CREATE TABLE IF NOT EXISTS t_travel_comment_202512 LIKE sharding_custom_0.t_travel_comment_202512;

-- -------------------------------------------------------------------------------------
-- 场景三（profile = readwrite）：读写分离（一主二从）
-- 库：sharding_rw_master、sharding_rw_slave_0、sharding_rw_slave_1
-- 不分表，逻辑表名即物理表名；主键沿用数据库自增
-- -------------------------------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS sharding_rw_master DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS sharding_rw_slave_0 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS sharding_rw_slave_1 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

USE sharding_rw_master;
CREATE TABLE IF NOT EXISTS t_travel_order
(
    id                 BIGINT         NOT NULL AUTO_INCREMENT COMMENT '订单ID，本场景不分片，仍由 MySQL 自增生成',
    user_id            BIGINT         NOT NULL COMMENT '下单用户ID',
    travel_id          BIGINT         NOT NULL COMMENT '旅游线路ID',
    travel_date        DATE           NOT NULL COMMENT '出行日期',
    total_amount       DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '订单总金额',
    order_status       VARCHAR(20)    NOT NULL DEFAULT 'CREATED' COMMENT '订单状态',
    remark             VARCHAR(200)   DEFAULT NULL COMMENT '备注',
    stress_tag         VARCHAR(8)     NOT NULL DEFAULT '0' COMMENT '压测标记（实体字段与分片库保持一致）',
    created_time       DATETIME       NOT NULL COMMENT '创建时间',
    last_modified_time DATETIME       NOT NULL COMMENT '最后修改时间',
    creator_id         BIGINT         DEFAULT NULL COMMENT '创建人ID',
    last_modifier_id   BIGINT         DEFAULT NULL COMMENT '最后修改人ID',
    is_deleted         TINYINT(1)     NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    PRIMARY KEY (id),
    KEY idx_user_id (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '旅游订单（读写分离示例表）';

-- 从库表结构与主库一致（真实环境由 MySQL 主从复制同步，这里只为演示手工建表）
USE sharding_rw_slave_0;
CREATE TABLE IF NOT EXISTS t_travel_order LIKE sharding_rw_master.t_travel_order;
USE sharding_rw_slave_1;
CREATE TABLE IF NOT EXISTS t_travel_order LIKE sharding_rw_master.t_travel_order;

-- -------------------------------------------------------------------------------------
-- 场景四（profile = encrypt）：字段加密（密文列 + 辅助查询列）
-- 库：sharding_encrypt；表：t_travel_customer
-- 逻辑列 real_name / phone 在物理表中不存在，物理列是 *_cipher（密文）与 *_assisted（摘要）
-- -------------------------------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS sharding_encrypt DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

USE sharding_encrypt;
CREATE TABLE IF NOT EXISTS t_travel_customer
(
    id                 BIGINT       NOT NULL AUTO_INCREMENT COMMENT '客户ID',
    real_name_cipher   VARCHAR(255) DEFAULT NULL COMMENT '真实姓名密文列（逻辑列 real_name）',
    phone_cipher       VARCHAR(255) DEFAULT NULL COMMENT '手机号密文列（逻辑列 phone）',
    phone_assisted     VARCHAR(255) DEFAULT NULL COMMENT '手机号 MD5 摘要列，支撑等值查询',
    id_card_cipher     VARCHAR(255) DEFAULT NULL COMMENT '证件号密文列（逻辑列 id_card）',
    prefer_destination VARCHAR(64)  DEFAULT NULL COMMENT '偏好目的地（普通列，演示混合查询）',
    created_time       DATETIME     NOT NULL COMMENT '创建时间',
    last_modified_time DATETIME     NOT NULL COMMENT '最后修改时间',
    creator_id         BIGINT       DEFAULT NULL COMMENT '创建人ID',
    last_modifier_id   BIGINT       DEFAULT NULL COMMENT '最后修改人ID',
    is_deleted         TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    PRIMARY KEY (id),
    KEY idx_phone_assisted (phone_assisted)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '旅游客户（字段加密示例表）';

-- -------------------------------------------------------------------------------------
-- 场景五（profile = shadow）：影子库（压测流量整库隔离）
-- 库：sharding_shadow_prod（生产库）、sharding_shadow_test（影子库）
-- 两个库表结构完全一致，压测数据落到影子库，不污染生产数据
-- -------------------------------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS sharding_shadow_prod DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS sharding_shadow_test DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

USE sharding_shadow_prod;
CREATE TABLE IF NOT EXISTS t_travel_order
(
    id                 BIGINT         NOT NULL AUTO_INCREMENT COMMENT '订单ID',
    user_id            BIGINT         NOT NULL COMMENT '下单用户ID',
    travel_id          BIGINT         NOT NULL COMMENT '旅游线路ID',
    travel_date        DATE           NOT NULL COMMENT '出行日期',
    total_amount       DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '订单总金额',
    order_status       VARCHAR(20)    NOT NULL DEFAULT 'CREATED' COMMENT '订单状态',
    remark             VARCHAR(200)   DEFAULT NULL COMMENT '备注',
    stress_tag         VARCHAR(8)     NOT NULL DEFAULT '0' COMMENT '压测标记：0正常流量 1压测流量（影子路由依据）',
    created_time       DATETIME       NOT NULL COMMENT '创建时间',
    last_modified_time DATETIME       NOT NULL COMMENT '最后修改时间',
    creator_id         BIGINT         DEFAULT NULL COMMENT '创建人ID',
    last_modifier_id   BIGINT         DEFAULT NULL COMMENT '最后修改人ID',
    is_deleted         TINYINT(1)     NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    PRIMARY KEY (id),
    KEY idx_stress_tag (stress_tag)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '旅游订单（影子库示例表，生产库）';

USE sharding_shadow_test;
CREATE TABLE IF NOT EXISTS t_travel_order LIKE sharding_shadow_prod.t_travel_order;
