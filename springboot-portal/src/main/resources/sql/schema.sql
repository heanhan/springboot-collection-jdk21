CREATE DATABASE IF NOT EXISTS `portal` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `portal`;

CREATE TABLE IF NOT EXISTS `portal_app` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '应用主键',
    `app_key` VARCHAR(64) NOT NULL COMMENT '应用唯一标识',
    `app_code` VARCHAR(64) NOT NULL COMMENT '应用编码',
    `app_name` VARCHAR(128) NOT NULL COMMENT '应用名称',
    `description` VARCHAR(500) DEFAULT NULL COMMENT '应用描述',
    `icon` VARCHAR(64) DEFAULT 'AppWindow' COMMENT '图标名称',
    `category` VARCHAR(64) DEFAULT '其他' COMMENT '应用分类',
    `url` VARCHAR(500) NOT NULL COMMENT '应用访问地址',
    `owner` VARCHAR(128) DEFAULT NULL COMMENT '负责人',
    `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0-停用 1-启用',
    `sort` INT NOT NULL DEFAULT 0 COMMENT '排序号',
    `visible` TINYINT NOT NULL DEFAULT 1 COMMENT '是否在应用中心显示：0-否 1-是',
    `sso_enabled` TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用单点登录票据：0-否 1-是',
    `health_path` VARCHAR(255) DEFAULT '/actuator/health' COMMENT '健康检查路径',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_app_key` (`app_key`),
    UNIQUE KEY `uk_app_code` (`app_code`),
    KEY `idx_status_visible_sort` (`status`, `visible`, `sort`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='门户应用注册表';

CREATE TABLE IF NOT EXISTS `portal_favorite` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id` BIGINT NOT NULL COMMENT 'OAuth 用户ID',
    `app_id` BIGINT NOT NULL COMMENT '应用ID',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_app` (`user_id`, `app_id`),
    KEY `idx_user_create` (`user_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户应用收藏表';

CREATE TABLE IF NOT EXISTS `portal_recent` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id` BIGINT NOT NULL COMMENT 'OAuth 用户ID',
    `app_id` BIGINT NOT NULL COMMENT '应用ID',
    `visit_count` BIGINT NOT NULL DEFAULT 1 COMMENT '访问次数',
    `last_visit_time` DATETIME NOT NULL COMMENT '最近访问时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_app` (`user_id`, `app_id`),
    KEY `idx_user_visit` (`user_id`, `last_visit_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户最近访问表';

CREATE TABLE IF NOT EXISTS `portal_announcement` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '公告主键',
    `title` VARCHAR(200) NOT NULL COMMENT '公告标题',
    `content` TEXT NOT NULL COMMENT '公告内容',
    `type` VARCHAR(32) NOT NULL DEFAULT 'NOTICE' COMMENT '类型：NOTICE-通知 NEWS-新闻',
    `level` VARCHAR(32) NOT NULL DEFAULT 'INFO' COMMENT '级别：INFO-普通 WARNING-重要 SUCCESS-成功',
    `status` TINYINT NOT NULL DEFAULT 0 COMMENT '状态：0-草稿 1-已发布',
    `pinned` TINYINT NOT NULL DEFAULT 0 COMMENT '是否置顶：0-否 1-是',
    `publisher_id` BIGINT DEFAULT NULL COMMENT '发布人ID',
    `publisher_name` VARCHAR(128) DEFAULT NULL COMMENT '发布人姓名',
    `publish_time` DATETIME DEFAULT NULL COMMENT '发布时间',
    `expire_time` DATETIME DEFAULT NULL COMMENT '过期时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_title` (`title`),
    KEY `idx_status_publish` (`status`, `publish_time`),
    KEY `idx_pinned_publish` (`pinned`, `publish_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='门户公告表';

CREATE TABLE IF NOT EXISTS `portal_user_announcement` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id` BIGINT NOT NULL COMMENT 'OAuth 用户ID',
    `announcement_id` BIGINT NOT NULL COMMENT '公告ID',
    `read_time` DATETIME NOT NULL COMMENT '阅读时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_announcement` (`user_id`, `announcement_id`),
    KEY `idx_announcement` (`announcement_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户公告阅读记录表';

CREATE TABLE IF NOT EXISTS `portal_todo` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '待办主键',
    `user_id` BIGINT NOT NULL COMMENT 'OAuth 用户ID',
    `title` VARCHAR(200) NOT NULL COMMENT '待办标题',
    `description` VARCHAR(1000) DEFAULT NULL COMMENT '待办描述',
    `priority` VARCHAR(16) NOT NULL DEFAULT 'MEDIUM' COMMENT '优先级：LOW-低 MEDIUM-中 HIGH-高',
    `due_date` DATETIME DEFAULT NULL COMMENT '截止时间',
    `completed` TINYINT NOT NULL DEFAULT 0 COMMENT '是否完成：0-否 1-是',
    `completed_time` DATETIME DEFAULT NULL COMMENT '完成时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_title` (`user_id`, `title`),
    KEY `idx_user_completed` (`user_id`, `completed`),
    KEY `idx_user_due` (`user_id`, `due_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户待办表';

CREATE TABLE IF NOT EXISTS `portal_access_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '访问日志主键',
    `trace_id` VARCHAR(64) DEFAULT NULL COMMENT '请求追踪ID',
    `user_id` BIGINT DEFAULT NULL COMMENT 'OAuth 用户ID',
    `username` VARCHAR(64) DEFAULT NULL COMMENT '用户名',
    `app_id` BIGINT DEFAULT NULL COMMENT '访问的应用ID',
    `method` VARCHAR(16) NOT NULL COMMENT '请求方法',
    `uri` VARCHAR(500) NOT NULL COMMENT '请求路径',
    `ip` VARCHAR(64) DEFAULT NULL COMMENT '客户端IP',
    `user_agent` VARCHAR(500) DEFAULT NULL COMMENT '用户代理',
    `status` INT NOT NULL COMMENT 'HTTP状态码',
    `duration_ms` BIGINT NOT NULL DEFAULT 0 COMMENT '耗时（毫秒）',
    `error_msg` VARCHAR(500) DEFAULT NULL COMMENT '错误摘要',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '访问时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_create_time` (`create_time`),
    KEY `idx_user_time` (`user_id`, `create_time`),
    KEY `idx_app_time` (`app_id`, `create_time`),
    KEY `idx_trace` (`trace_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='门户访问日志表';

CREATE TABLE IF NOT EXISTS `portal_audit_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '审计日志主键',
    `trace_id` VARCHAR(64) DEFAULT NULL COMMENT '请求追踪ID',
    `user_id` BIGINT DEFAULT NULL COMMENT 'OAuth 用户ID',
    `username` VARCHAR(64) DEFAULT NULL COMMENT '用户名',
    `module` VARCHAR(64) NOT NULL COMMENT '业务模块',
    `action` VARCHAR(32) NOT NULL COMMENT '操作类型',
    `description` VARCHAR(500) DEFAULT NULL COMMENT '操作描述',
    `method` VARCHAR(16) NOT NULL COMMENT '请求方法',
    `uri` VARCHAR(500) NOT NULL COMMENT '请求路径',
    `status` INT NOT NULL COMMENT 'HTTP状态码',
    `duration_ms` BIGINT NOT NULL DEFAULT 0 COMMENT '耗时（毫秒）',
    `ip` VARCHAR(64) DEFAULT NULL COMMENT '客户端IP',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_create_time` (`create_time`),
    KEY `idx_module_action` (`module`, `action`),
    KEY `idx_user_time` (`user_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='门户审计日志表';
