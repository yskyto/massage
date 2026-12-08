-- C4 履约轨迹表（幂等）
USE `massage_trade`;

CREATE TABLE IF NOT EXISTS `t_order_track` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL COMMENT '订单ID',
  `technician_id` bigint NOT NULL COMMENT '技师ID',
  `lat` decimal(10,7) NOT NULL COMMENT '纬度',
  `lng` decimal(10,7) NOT NULL COMMENT '经度',
  `report_time` datetime NOT NULL COMMENT '上报时间',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_tech_time` (`technician_id`, `report_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单技师轨迹点';
