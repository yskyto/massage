-- C1 交易域订单模型建表（幂等：t_order 无数据可重建；其余表 IF NOT EXISTS）
USE `massage_trade`;

-- 订单主表（对齐 PRD 状态机：0待支付 1待接单 2已接单 3技师出发 4技师到达 5服务中 6服务完成 7待评价 8已完成 9已取消 10退款中 11已退款）
DROP TABLE IF EXISTS `t_order`;
CREATE TABLE `t_order` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_no` varchar(64) NOT NULL COMMENT '业务订单编号（雪花ID），唯一',
  `user_id` bigint NOT NULL COMMENT '下单用户ID',
  `technician_id` bigint DEFAULT NULL COMMENT '技师ID，派单/接单成功后写入',
  `store_id` bigint DEFAULT NULL COMMENT '冗余门店ID（技师挂靠门店时同步），可空',
  `service_item_id` bigint NOT NULL COMMENT '服务项目ID',
  `service_name` varchar(128) NOT NULL COMMENT '服务项目名称快照',
  `category_id` bigint DEFAULT NULL COMMENT '服务分类ID快照（运营筛选）',
  `duration_min` int NOT NULL DEFAULT '0' COMMENT '服务时长（分钟）快照',
  `city_code` varchar(32) NOT NULL COMMENT '服务城市编码（数据权限过滤维度）',
  `order_type` tinyint NOT NULL DEFAULT '1' COMMENT '1普通订单，2加钟子订单',
  `parent_order_id` bigint DEFAULT NULL COMMENT '加钟订单关联父订单ID',
  `book_date` date NOT NULL COMMENT '预约日期',
  `book_start` time NOT NULL COMMENT '预约开始时间',
  `book_end` time NOT NULL COMMENT '预约结束时间',
  `address_snapshot` varchar(512) NOT NULL COMMENT '上门地址快照（省市区+详细地址）',
  `contact_name` varchar(32) NOT NULL COMMENT '联系人姓名',
  `contact_phone` varchar(20) NOT NULL COMMENT '联系人手机号',
  `total_amount` decimal(10,2) NOT NULL COMMENT '订单总金额（原价）',
  `coupon_amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '优惠券抵扣金额（预留，E阶段接入）',
  `pay_amount` decimal(10,2) NOT NULL COMMENT '用户实付金额',
  `commission_ratio` decimal(5,2) NOT NULL DEFAULT '0.20' COMMENT '抽佣比例快照（技师结算用）',
  `order_status` tinyint NOT NULL DEFAULT '0' COMMENT '0待支付 1待接单 2已接单 3技师出发 4技师到达 5服务中 6服务完成 7待评价 8已完成 9已取消 10退款中 11已退款',
  `pay_status` tinyint NOT NULL DEFAULT '0' COMMENT '0未支付 1已支付 2已退款',
  `pay_time` datetime DEFAULT NULL COMMENT '支付时间',
  `transaction_no` varchar(64) DEFAULT NULL COMMENT '第三方支付单号（微信）',
  `cancel_reason` varchar(512) DEFAULT NULL COMMENT '取消原因',
  `cancel_time` datetime DEFAULT NULL COMMENT '取消时间',
  `cancel_fee` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '取消违约金（扣除金额）',
  `refund_status` tinyint NOT NULL DEFAULT '0' COMMENT '0无退款 1退款中 2已退款',
  `refund_amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '退款金额',
  `refund_time` datetime DEFAULT NULL COMMENT '退款时间',
  `evaluate_status` tinyint NOT NULL DEFAULT '0' COMMENT '0未评价 1已评价',
  `complete_time` datetime DEFAULT NULL COMMENT '服务完成时间',
  `finish_time` datetime DEFAULT NULL COMMENT '订单完结时间（评价提交或超时）',
  `remark` varchar(512) DEFAULT NULL COMMENT '订单备注',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_tech_id` (`technician_id`),
  KEY `idx_city_code` (`city_code`),
  KEY `idx_order_status` (`order_status`),
  KEY `idx_book_date` (`book_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单主表';

-- 履约流水（节点上报）
CREATE TABLE IF NOT EXISTS `t_order_fulfill_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `event_type` varchar(32) NOT NULL COMMENT '事件类型：accept、depart、arrive、start_service、finish_service',
  `event_desc` varchar(255) DEFAULT NULL,
  `event_time` datetime NOT NULL,
  `technician_id` bigint NOT NULL,
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单履约流水';

-- 派单流水归档
CREATE TABLE IF NOT EXISTS `t_dispatch_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL COMMENT '订单ID',
  `dispatch_type` tinyint NOT NULL DEFAULT '0' COMMENT '0智能派单 1用户自选',
  `candidate_technician_ids` varchar(2048) DEFAULT NULL COMMENT '候选技师ID列表，逗号分隔',
  `final_technician_id` bigint DEFAULT NULL COMMENT '最终接单技师ID',
  `dispatch_result` tinyint NOT NULL DEFAULT '0' COMMENT '0派单中 1成功 2超时取消',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='派单流水归档';

-- 技师评价表
CREATE TABLE IF NOT EXISTS `t_review` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `technician_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `score` int NOT NULL COMMENT '星级1-5',
  `content` text COMMENT '评价文字',
  `img_urls` varchar(1024) DEFAULT NULL COMMENT '多张图片逗号分隔',
  `is_anonymous` tinyint NOT NULL DEFAULT '0' COMMENT '是否匿名评价',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_tech_id` (`technician_id`),
  KEY `idx_order_id` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='技师评价表';
