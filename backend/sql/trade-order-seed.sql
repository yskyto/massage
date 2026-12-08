-- ============================================================
-- 订单数据权限验证：massage_trade.t_order 建表 + 种子（南阳/郑州订单）
-- 幂等：可重复执行
-- 预期：agent_ny（南阳，本组织及子组织）订单列表仅见南阳订单；
--       admin（super_admin）可见全部订单
-- ============================================================

CREATE DATABASE IF NOT EXISTS massage_trade DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS massage_trade.t_order (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '订单ID',
  `order_no` varchar(32) NOT NULL COMMENT '订单号',
  `user_id` bigint NOT NULL COMMENT '下单用户ID',
  `technician_id` bigint DEFAULT NULL COMMENT '技师ID',
  `service_item_id` bigint DEFAULT NULL COMMENT '服务项目ID',
  `order_status` tinyint NOT NULL DEFAULT '0' COMMENT '0待支付 1待接单 2已接单 3技师出发 4已到达 5服务中 6已完成 7已取消 8退款中',
  `amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '订单金额',
  `pay_amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '实付金额',
  `city_code` varchar(32) DEFAULT NULL COMMENT '服务城市编码（数据权限过滤维度）',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_city_code` (`city_code`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单表';

INSERT IGNORE INTO massage_trade.t_order
  (order_no, user_id, technician_id, service_item_id, order_status, amount, pay_amount, city_code, is_deleted, create_time, update_time)
VALUES
  ('MS202609280001', 1, 101, 201, 6, 268.00, 238.00, '411300', 0, '2026-09-28 10:00:00', NOW()),
  ('MS202609280002', 1, 102, 202, 5, 328.00, 298.00, '411300', 0, '2026-09-28 14:30:00', NOW()),
  ('MS202609280003', 2, 103, 203, 6, 268.00, 258.00, '410100', 0, '2026-09-28 11:00:00', NOW()),
  ('MS202609280004', 2, 104, 204, 1, 198.00, 188.00, '410100', 0, '2026-09-28 16:20:00', NOW()),
  ('MS202609290001', 1, 105, 205, 0, 388.00, 358.00, '411300', 0, '2026-09-29 09:00:00', NOW());

SELECT '-- 订单种子 --' AS info;
SELECT id, order_no, user_id, order_status, amount, pay_amount, city_code, create_time FROM massage_trade.t_order WHERE is_deleted=0 ORDER BY id;
