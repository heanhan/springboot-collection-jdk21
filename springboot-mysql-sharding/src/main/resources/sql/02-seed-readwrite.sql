-- =====================================================================================
-- 读写分离场景演示数据（profile = readwrite）
-- 目标实例：172.16.75.105:3306
-- 执行方式：mysql -h172.16.75.105 -uroot -p < src/main/resources/sql/02-seed-readwrite.sql
--
-- 为什么需要这个脚本？
--   本案例的「主库 / 从库」是三个彼此独立的 MySQL 库，没有配置 binlog 主从复制，
--   所以通过应用写入主库的数据不会自动出现在从库，读接口从从库拿到的始终是空表。
--   这里给三个库分别插入 remark 标明了来源的数据，于是：
--     · GET /sharding/api/readwrite/read-twice 连续两次读，
--       返回的 remark 会在 row-from-slave-0-* 与 row-from-slave-1-* 之间交替
--       → 直接证明 ROUND_ROBIN 负载均衡生效；
--     · GET /sharding/api/readwrite/read-in-transaction 在事务内读，
--       返回恒为 row-from-master-*
--       → 证明 transactionalReadQueryStrategy=PRIMARY 生效；
--     · GET /sharding/api/readwrite/read-force-master 用 HintManager 强制主库，
--       同样只返回 row-from-master-*。
--   真实环境不需要这种「给从库造数据」的操作，从库数据由复制链路保证。
--
-- 脚本使用固定主键 + INSERT IGNORE，可重复执行。
-- =====================================================================================

USE sharding_rw_master;
INSERT IGNORE INTO t_travel_order (id, user_id, travel_id, travel_date, total_amount, order_status, remark, stress_tag, created_time, last_modified_time, is_deleted)
VALUES (1, 1, 1, '2025-10-01', 2970.50, 'CREATED', 'row-from-master-1', '0', NOW(), NOW(), 0),
       (2, 2, 1, '2025-11-11', 1990.00, 'PAID', 'row-from-master-2', '0', NOW(), NOW(), 0),
       (3, 3, 2, '2025-12-25', 4950.00, 'FINISHED', 'row-from-master-3', '0', NOW(), NOW(), 0);

USE sharding_rw_slave_0;
INSERT IGNORE INTO t_travel_order (id, user_id, travel_id, travel_date, total_amount, order_status, remark, stress_tag, created_time, last_modified_time, is_deleted)
VALUES (1, 1, 1, '2025-10-01', 2970.50, 'CREATED', 'row-from-slave-0-1', '0', NOW(), NOW(), 0),
       (2, 2, 1, '2025-11-11', 1990.00, 'PAID', 'row-from-slave-0-2', '0', NOW(), NOW(), 0),
       (3, 3, 2, '2025-12-25', 4950.00, 'FINISHED', 'row-from-slave-0-3', '0', NOW(), NOW(), 0);

USE sharding_rw_slave_1;
INSERT IGNORE INTO t_travel_order (id, user_id, travel_id, travel_date, total_amount, order_status, remark, stress_tag, created_time, last_modified_time, is_deleted)
VALUES (1, 1, 1, '2025-10-01', 2970.50, 'CREATED', 'row-from-slave-1-1', '0', NOW(), NOW(), 0),
       (2, 2, 1, '2025-11-11', 1990.00, 'PAID', 'row-from-slave-1-2', '0', NOW(), NOW(), 0),
       (3, 3, 2, '2025-12-25', 4950.00, 'FINISHED', 'row-from-slave-1-3', '0', NOW(), NOW(), 0);

-- 验证数据是否按计划分布（三个库分别执行）
SELECT 'master' AS ds, remark FROM sharding_rw_master.t_travel_order ORDER BY id;
SELECT 'slave-0' AS ds, remark FROM sharding_rw_slave_0.t_travel_order ORDER BY id;
SELECT 'slave-1' AS ds, remark FROM sharding_rw_slave_1.t_travel_order ORDER BY id;
