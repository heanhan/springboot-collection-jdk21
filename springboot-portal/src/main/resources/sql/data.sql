USE `portal`;

INSERT INTO `portal_app`
(`app_key`, `app_code`, `app_name`, `description`, `icon`, `category`, `url`, `owner`, `status`, `sort`, `visible`, `sso_enabled`, `health_path`)
VALUES
('active7', 'ACTIVE7', 'Active7 请假审批', '员工请假、审批任务与流程学习平台', 'Workflow', '工作流', 'http://localhost:8890/active', '系统管理员', 1, 10, 1, 1, '/active/actuator/health'),
('oauth-center', 'OAUTH_CENTER', 'OAuth 单点中心', '统一认证、RBAC 权限与 OAuth 客户端管理', 'ShieldCheck', '基础服务', 'http://localhost:9000/doc.html', '系统管理员', 1, 20, 1, 1, '/.well-known/jwks.json'),
('agent-scope', 'AGENT_SCOPE', 'AgentScope 智能助手', '支持流式输出的企业智能问答工作台', 'Bot', '智能应用', 'http://localhost:9010', '系统管理员', 1, 30, 1, 1, '/'),
('dynamic-datasource', 'DYNAMIC_DATASOURCE', '多租户管理平台', '租户创建、续期、停用与数据源生命周期管理', 'Database', '平台管理', 'http://localhost:5173', '系统管理员', 1, 40, 1, 1, '/'),
('langchain4j', 'LANGCHAIN4J', 'LangChain4j 示例', 'Java 大模型应用开发示例服务', 'Sparkles', '智能应用', 'http://localhost:9620', '系统管理员', 1, 50, 1, 1, '/actuator/health'),
('mybatis-plus', 'MYBATIS_PLUS', 'MyBatis-Plus 学习台', 'MyBatis-Plus 从入门到高阶场景的交互实验前端', 'Database', '开发学习', 'http://localhost:5190', '系统管理员', 1, 60, 1, 1, '/')
ON DUPLICATE KEY UPDATE `app_name` = VALUES(`app_name`);

INSERT INTO `portal_announcement`
(`title`, `content`, `type`, `level`, `status`, `pinned`, `publisher_id`, `publisher_name`, `publish_time`, `expire_time`)
VALUES
('欢迎使用企业门户', '门户已接入 OAuth 单点中心，可在应用中心统一访问各业务系统。应用访问会生成一次性单点登录票据，业务后端可通过 /portal/api/sso/exchange 换取用户身份。', 'NOTICE', 'INFO', 1, 1, 1001, '超级管理员', NOW(), DATE_ADD(NOW(), INTERVAL 30 DAY)),
('应用接入规范', '新增应用时请填写稳定的 appKey、appCode 和健康检查地址。生产环境应使用 HTTPS，并在网关侧完成域名与访问策略配置。', 'NOTICE', 'WARNING', 1, 0, 1001, '超级管理员', NOW(), DATE_ADD(NOW(), INTERVAL 30 DAY)),
('统计与审计已启用', '工作台会汇总应用访问量、独立用户数、接口耗时和错误率；后台操作会写入审计日志，不记录密码、令牌和请求体。', 'NEWS', 'SUCCESS', 1, 0, 1001, '超级管理员', NOW(), DATE_ADD(NOW(), INTERVAL 30 DAY))
ON DUPLICATE KEY UPDATE `title` = VALUES(`title`);

INSERT INTO `portal_todo` (`user_id`, `title`, `description`, `priority`, `due_date`, `completed`)
VALUES
(1001, '完善门户应用清单', '核对应用负责人、访问地址和健康检查路径。', 'HIGH', DATE_ADD(NOW(), INTERVAL 2 DAY), 0),
(1001, '检查网关限流策略', '根据实际访问量调整 Redis 限流参数。', 'MEDIUM', DATE_ADD(NOW(), INTERVAL 5 DAY), 0),
(1002, '体验应用中心', '收藏常用应用并查看最近访问记录。', 'LOW', DATE_ADD(NOW(), INTERVAL 7 DAY), 0)
ON DUPLICATE KEY UPDATE `title` = VALUES(`title`);
