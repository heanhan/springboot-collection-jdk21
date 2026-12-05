-- MyBatis-Plus 学习模块初始化脚本。
-- 本文件不使用任何配置文件占位符，直接执行到目标库即可。
-- 建议库：springboot-mybatis
-- 注意：如果当前月份不是 2026-12，请复制 mp_operation_log_202612 为 mp_operation_log_yyyyMM 后再测试动态表名。

CREATE TABLE IF NOT EXISTS user (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '用户 id',
    username VARCHAR(64) DEFAULT NULL COMMENT '用户名',
    sex VARCHAR(16) DEFAULT NULL COMMENT '性别',
    password VARCHAR(128) DEFAULT NULL COMMENT '密码',
    phone VARCHAR(32) DEFAULT NULL COMMENT '手机号',
    email VARCHAR(128) DEFAULT NULL COMMENT '邮箱',
    class_name VARCHAR(64) DEFAULT NULL COMMENT '班级名称',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除，1 已删除',
    PRIMARY KEY (id),
    KEY idx_user_class_name (class_name),
    KEY idx_user_deleted (deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '最初示例用户表';

CREATE TABLE IF NOT EXISTS mp_dept (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '部门 id',
    dept_name VARCHAR(128) NOT NULL COMMENT '部门名称',
    parent_id BIGINT DEFAULT 0 COMMENT '父部门 id',
    leader VARCHAR(64) DEFAULT NULL COMMENT '负责人',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除，1 已删除',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    KEY idx_mp_dept_parent (parent_id),
    KEY idx_mp_dept_name (dept_name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '部门表';

CREATE TABLE IF NOT EXISTS mp_employee (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '员工 id',
    emp_no VARCHAR(64) NOT NULL COMMENT '工号',
    name VARCHAR(64) NOT NULL COMMENT '姓名',
    dept_id BIGINT DEFAULT NULL COMMENT '部门 id',
    salary DECIMAL(12, 2) DEFAULT NULL COMMENT '薪资',
    status INT DEFAULT 0 COMMENT '状态：0 待入职，1 在职，2 离职',
    extra_info JSON DEFAULT NULL COMMENT '扩展信息',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除，1 已删除',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_mp_employee_emp_no (emp_no),
    KEY idx_mp_employee_dept (dept_id),
    KEY idx_mp_employee_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '员工表';

CREATE TABLE IF NOT EXISTS mp_role (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '角色 id',
    role_code VARCHAR(64) NOT NULL COMMENT '角色编码',
    role_name VARCHAR(128) NOT NULL COMMENT '角色名称',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除，1 已删除',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_mp_role_code (role_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '角色表';

CREATE TABLE IF NOT EXISTS mp_employee_role (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    employee_id BIGINT NOT NULL COMMENT '员工 id',
    role_id BIGINT NOT NULL COMMENT '角色 id',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除，1 已删除',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    KEY idx_mp_employee_role_employee (employee_id),
    KEY idx_mp_employee_role_role (role_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '员工角色中间表';

CREATE TABLE IF NOT EXISTS mp_article (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '文章 id',
    title VARCHAR(255) NOT NULL COMMENT '标题',
    content TEXT COMMENT '内容',
    author_id BIGINT DEFAULT NULL COMMENT '作者员工 id',
    status INT DEFAULT 0 COMMENT '状态：0 草稿，1 已发布，2 已下线',
    view_count INT DEFAULT 0 COMMENT '浏览量',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除，1 已删除',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    KEY idx_mp_article_author (author_id),
    KEY idx_mp_article_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '文章表';

CREATE TABLE IF NOT EXISTS mp_product (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '商品 id',
    product_code VARCHAR(64) NOT NULL COMMENT '商品编码',
    product_name VARCHAR(128) NOT NULL COMMENT '商品名称',
    price DECIMAL(12, 2) DEFAULT NULL COMMENT '价格',
    stock INT NOT NULL DEFAULT 0 COMMENT '库存',
    tags JSON DEFAULT NULL COMMENT '标签列表',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除，1 已删除',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_mp_product_code (product_code),
    KEY idx_mp_product_stock (stock)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '商品表';

CREATE TABLE IF NOT EXISTS mp_order (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '订单 id',
    order_no VARCHAR(64) NOT NULL COMMENT '订单号',
    employee_id BIGINT DEFAULT NULL COMMENT '下单员工 id',
    total_amount DECIMAL(12, 2) DEFAULT NULL COMMENT '订单总额',
    status INT DEFAULT 0 COMMENT '状态：0 待支付，1 已支付，2 已发货，3 已完成，4 已取消',
    pay_time DATETIME DEFAULT NULL COMMENT '支付时间',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除，1 已删除',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_mp_order_no (order_no),
    KEY idx_mp_order_employee (employee_id),
    KEY idx_mp_order_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '订单主表';

CREATE TABLE IF NOT EXISTS mp_order_item (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '订单明细 id',
    order_id BIGINT NOT NULL COMMENT '订单 id',
    product_id BIGINT NOT NULL COMMENT '商品 id',
    price DECIMAL(12, 2) DEFAULT NULL COMMENT '下单单价',
    quantity INT DEFAULT 1 COMMENT '数量',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除，1 已删除',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    KEY idx_mp_order_item_order (order_id),
    KEY idx_mp_order_item_product (product_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '订单明细表';

CREATE TABLE IF NOT EXISTS mp_tenant_account (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '租户账号 id',
    tenant_id VARCHAR(64) DEFAULT NULL COMMENT '租户编号',
    account_no VARCHAR(64) NOT NULL COMMENT '账号编号',
    account_name VARCHAR(128) NOT NULL COMMENT '账号名称',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除，1 已删除',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    KEY idx_mp_tenant_account_tenant (tenant_id),
    KEY idx_mp_tenant_account_no (account_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '租户账号表';

CREATE TABLE IF NOT EXISTS mp_operation_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '日志 id',
    operation_module VARCHAR(64) DEFAULT NULL COMMENT '操作模块',
    operation_type VARCHAR(64) DEFAULT NULL COMMENT '操作类型',
    operation_detail VARCHAR(512) DEFAULT NULL COMMENT '操作详情',
    operator VARCHAR(64) DEFAULT NULL COMMENT '操作人',
    operation_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除，1 已删除',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    KEY idx_mp_operation_log_time (operation_time),
    KEY idx_mp_operation_log_module (operation_module)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '操作日志逻辑表';

CREATE TABLE IF NOT EXISTS mp_operation_log_202612 (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '日志 id',
    operation_module VARCHAR(64) DEFAULT NULL COMMENT '操作模块',
    operation_type VARCHAR(64) DEFAULT NULL COMMENT '操作类型',
    operation_detail VARCHAR(512) DEFAULT NULL COMMENT '操作详情',
    operator VARCHAR(64) DEFAULT NULL COMMENT '操作人',
    operation_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建人',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新人',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除，1 已删除',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    KEY idx_mp_operation_log_202612_time (operation_time),
    KEY idx_mp_operation_log_202612_module (operation_module)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '操作日志 202612 物理表';
