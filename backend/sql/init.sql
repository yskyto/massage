-- ============================================================
-- massage 上门 O2O 平台 初始化脚本（微服务分库，4 库合并版）
-- 说明：主键 bigint、逻辑删除 is_deleted、公共字段 create_time/update_time
-- 分库原则：
--   massage_user       用户与认证（原 user + auth）
--   massage_technician 技师与服务（原 technician + service-item）
--   massage_trade      交易（原 order + payment + lbs-dispatch + review，资金流水独立表）
--   massage_ops        运营（原 agent + marketing；message/file 暂无独立表）
-- 聚合服务（client-service / admin-service）不建库，数据由功能服务提供。
-- ============================================================

-- ---------- 1. massage_user 用户与认证库（原 user + auth） ----------
CREATE DATABASE IF NOT EXISTS `massage_user` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `massage_user`;

CREATE TABLE `t_user` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  `phone` varchar(32) NOT NULL COMMENT '手机号，脱敏存储',
  `nickname` varchar(64) DEFAULT NULL COMMENT '昵称',
  `avatar` varchar(255) DEFAULT NULL COMMENT '头像url',
  `real_name` varchar(32) DEFAULT NULL COMMENT '真实姓名',
  `id_card_hash` varchar(128) DEFAULT NULL COMMENT '身份证hash，不存明文',
  `city_code` varchar(32) DEFAULT NULL COMMENT '城市编码（数据权限本城市归属；C端注册定位回填）',
  `is_real_auth` tinyint NOT NULL DEFAULT '0' COMMENT '0未实名，1已实名',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1正常，0禁用',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_phone` (`phone`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='C端用户表';

CREATE TABLE `t_user_address` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `city_code` varchar(32) NOT NULL COMMENT '城市编码',
  `address_detail` varchar(512) NOT NULL COMMENT '详细上门地址',
  `longitude` decimal(12,8) DEFAULT NULL COMMENT '经度',
  `latitude` decimal(12,8) DEFAULT NULL COMMENT '纬度',
  `contact_name` varchar(32) NOT NULL COMMENT '联系人',
  `contact_phone` varchar(32) NOT NULL COMMENT '联系电话',
  `is_default` tinyint NOT NULL DEFAULT '0' COMMENT '是否默认地址',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户上门地址';

-- 后台/代理商账号（原 auth 库 t_admin_user，含管理端 RBAC 基础）
CREATE TABLE `t_admin_user` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(64) NOT NULL,
  `password_hash` varchar(128) NOT NULL,
  `real_name` varchar(32) DEFAULT NULL,
  `user_type` tinyint NOT NULL DEFAULT '0' COMMENT '0平台运营 1代理商 2客服',
  `agent_id` bigint DEFAULT NULL COMMENT '代理商ID（type=1时有值）',
  `city_code` varchar(32) DEFAULT NULL COMMENT '归属城市编码（代理商/客服账号创建时配置，数据权限本城市依据）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1正常 0禁用',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='后台/代理商账号';

-- 角色表（RBAC 功能权限 + 数据权限：data_scope 决定查询范围）
CREATE TABLE `t_role` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `role_code` varchar(32) NOT NULL COMMENT '角色编码：super_admin/agent_admin/cs_admin',
  `role_name` varchar(64) NOT NULL COMMENT '角色名称',
  `data_scope` tinyint NOT NULL DEFAULT '0' COMMENT '数据范围：0全部 1本城市 2仅本人',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0停用',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_code` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理端角色';

-- 权限点表（菜单/操作/接口）
CREATE TABLE `t_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `perm_code` varchar(64) NOT NULL COMMENT '权限编码：如 order:detail',
  `perm_name` varchar(64) NOT NULL COMMENT '权限名称',
  `perm_type` tinyint NOT NULL DEFAULT '2' COMMENT '1菜单 2操作/按钮 3接口',
  `parent_id` bigint DEFAULT NULL COMMENT '父权限ID（菜单层级）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0停用',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_perm_code` (`perm_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='权限点';

-- 账号-角色关联
CREATE TABLE `t_admin_user_role` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `admin_user_id` bigint NOT NULL,
  `role_id` bigint NOT NULL,
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_admin_user_id` (`admin_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理账号-角色关联';

-- 角色-权限关联
CREATE TABLE `t_role_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `role_id` bigint NOT NULL,
  `perm_id` bigint NOT NULL,
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_role_id` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色-权限关联';

-- ---------- RBAC 初始化数据（角色 / 权限点 / 映射） ----------
INSERT INTO `t_role` (`role_code`, `role_name`, `data_scope`) VALUES
('super_admin', '超级管理员', 0),
('agent_admin', '城市代理管理员', 1),
('cs_admin', '客服', 2);

INSERT INTO `t_permission` (`perm_code`, `perm_name`, `perm_type`) VALUES
('dashboard:view', '仪表盘查看', 1),
('user:list', '用户管理查看', 2),
('technician:list', '技师管理查看', 2),
('order:list', '订单管理查看', 2),
('order:detail', '订单详情查看', 2),
('finance:list', '财务结算查看', 2),
('coupon:list', '优惠券管理查看', 2),
('ops:list', '运营配置查看', 2);

-- 超级管理员：全部权限
INSERT INTO `t_role_permission` (`role_id`, `perm_id`)
SELECT r.id, p.id FROM `t_role` r, `t_permission` p WHERE r.role_code = 'super_admin';

-- 城市代理管理员：本城市数据，开放看板/订单/技师/用户
INSERT INTO `t_role_permission` (`role_id`, `perm_id`)
SELECT r.id, p.id FROM `t_role` r, `t_permission` p
WHERE r.role_code = 'agent_admin' AND p.perm_code IN ('dashboard:view','user:list','technician:list','order:list','order:detail');

-- 客服：本人/本城市数据，开放看板/订单
INSERT INTO `t_role_permission` (`role_id`, `perm_id`)
SELECT r.id, p.id FROM `t_role` r, `t_permission` p
WHERE r.role_code = 'cs_admin' AND p.perm_code IN ('dashboard:view','order:list','order:detail');

-- ---------- 2. massage_technician 技师与服务库（原 technician + service-item） ----------
CREATE DATABASE IF NOT EXISTS `massage_technician` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `massage_technician`;

CREATE TABLE `t_technician` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '技师ID',
  `phone` varchar(32) NOT NULL COMMENT '手机号',
  `nickname` varchar(64) NOT NULL COMMENT '技师昵称',
  `avatar` varchar(255) DEFAULT NULL,
  `real_name` varchar(32) NOT NULL,
  `id_card_hash` varchar(128) NOT NULL,
  `health_cert_url` varchar(255) DEFAULT NULL COMMENT '健康证',
  `skill_tags` varchar(255) DEFAULT NULL COMMENT '技能标签，逗号分隔：推拿,精油SPA',
  `introduce` text COMMENT '个人简介',
  `city_code` varchar(32) NOT NULL COMMENT '归属城市编码',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0待审核 1正常接单 2暂停接单 3封禁',
  `credit_score` int NOT NULL DEFAULT '100' COMMENT '信用分，满分100，扣分影响派单权重',
  `avg_score` decimal(2,1) DEFAULT '5.0' COMMENT '评价平均分',
  `order_accept_rate` decimal(4,2) DEFAULT NULL COMMENT '接单率',
  `reject_order_cnt` int NOT NULL DEFAULT '0' COMMENT '拒单次数',
  `commission_ratio` decimal(5,2) NOT NULL COMMENT '技师佣金比例，如70.00代表拿70%',
  `online_status` tinyint NOT NULL DEFAULT '0' COMMENT '0离线 1空闲 2服务中',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_phone` (`phone`),
  KEY `idx_city_status` (`city_code`,`status`,`online_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='技师主表';

-- 技师定位归档表（高频实时坐标存 Redis Geo，MySQL 只存快照 + 轨迹归档）
CREATE TABLE `t_technician_location` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `technician_id` bigint NOT NULL,
  `longitude` decimal(12,8) NOT NULL,
  `latitude` decimal(12,8) NOT NULL,
  `location_time` datetime NOT NULL COMMENT '定位上报时间',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_tech_time` (`technician_id`,`location_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='技师定位归档表';

-- 服务分类（原 service-item 库）
CREATE TABLE `t_service_category` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `category_name` varchar(64) NOT NULL COMMENT '分类名称：中式推拿/泰式SPA/精油SPA/理疗',
  `sort` int NOT NULL DEFAULT '0' COMMENT '排序',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0停用',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='服务分类';

-- 服务项目（原 service-item 库）
CREATE TABLE `t_service_item` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `item_name` varchar(128) NOT NULL COMMENT '服务名称',
  `category_id` bigint NOT NULL COMMENT '分类id',
  `price` decimal(10,2) NOT NULL COMMENT '基础价格',
  `duration_minute` int NOT NULL COMMENT '服务时长(分钟)',
  `add_clock_price` decimal(10,2) DEFAULT NULL COMMENT '加钟单价',
  `cover_img` varchar(255) DEFAULT NULL,
  `description` text COMMENT '服务描述',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1上架 0下架',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_category` (`category_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='服务项目';

-- ---------- 3. massage_trade 交易库（原 order + payment + lbs-dispatch + review） ----------
CREATE DATABASE IF NOT EXISTS `massage_trade` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `massage_trade`;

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

CREATE TABLE `t_order_fulfill_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `event_type` varchar(32) NOT NULL COMMENT '事件类型：accept、depart、arrive、start_service、finish_service',
  `event_desc` varchar(255) DEFAULT NULL,
  `event_time` datetime NOT NULL,
  `technician_id` bigint NOT NULL,
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单履约流水';

-- 派单流水归档（原 lbs-dispatch 库；派单核心状态由 Redis Geo + MQ 承载）
CREATE TABLE `t_dispatch_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL COMMENT '订单ID',
  `dispatch_type` tinyint NOT NULL DEFAULT '0' COMMENT '0智能派单 1用户自选',
  `candidate_technician_ids` varchar(2048) DEFAULT NULL COMMENT '候选技师ID列表，逗号分隔',
  `final_technician_id` bigint DEFAULT NULL COMMENT '最终接单技师ID',
  `dispatch_result` tinyint NOT NULL DEFAULT '0' COMMENT '0派单中 1成功 2超时取消',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='派单流水归档';

-- 分佣结算记录（原 payment 库）
CREATE TABLE `t_commission_record` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `order_no` varchar(64) NOT NULL,
  `receiver_type` tinyint NOT NULL COMMENT '1技师，2城市代理商，3平台',
  `receiver_id` bigint NOT NULL COMMENT '技师/代理ID',
  `origin_amount` decimal(10,2) NOT NULL COMMENT '基数金额',
  `commission_rate` decimal(5,2) NOT NULL COMMENT '分佣比例',
  `commission_amount` decimal(10,2) NOT NULL COMMENT '本次分到金额',
  `settle_status` tinyint NOT NULL DEFAULT '0' COMMENT '0待结算，1已结算，2已提现',
  `settle_time` datetime DEFAULT NULL,
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_receiver` (`receiver_type`,`receiver_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='分佣结算记录';

-- 资金流水表：担保冻结 / 解冻 / 提现明细（原 payment 库）
CREATE TABLE `t_payment_flow` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_no` varchar(64) NOT NULL,
  `flow_type` tinyint NOT NULL COMMENT '1支付冻结 2解冻 3退款 4提现',
  `amount` decimal(10,2) NOT NULL,
  `account_type` tinyint NOT NULL COMMENT '1用户 2技师 3代理商 4平台',
  `account_id` bigint NOT NULL,
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0处理中 1成功 2失败',
  `third_trade_no` varchar(64) DEFAULT NULL COMMENT '微信支付单号',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_no` (`order_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资金流水';

-- 技师评价表（原 review 库）
CREATE TABLE `t_review` (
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
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_tech_id` (`technician_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='技师评价表';

-- 订单技师轨迹点（GPS 上报，履途中按时间落库；实时坐标由 Redis Geo 承载）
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

-- ---------- 4. massage_ops 运营库（原 agent + marketing；message/file 暂无独立表） ----------
CREATE DATABASE IF NOT EXISTS `massage_ops` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `massage_ops`;

-- 城市代理商（原 agent 库）
CREATE TABLE `t_agent` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `agent_name` varchar(128) NOT NULL COMMENT '代理商名称',
  `city_code` varchar(32) NOT NULL COMMENT '负责城市编码，一个城市一个代理',
  `contact_phone` varchar(32) NOT NULL,
  `commission_ratio` decimal(5,2) NOT NULL COMMENT '代理商佣金比例',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1正常 0停用',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_city` (`city_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='城市代理商';

-- 优惠券模板（原 marketing 库）
CREATE TABLE `t_coupon` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `coupon_name` varchar(64) NOT NULL COMMENT '券名称',
  `coupon_type` tinyint NOT NULL DEFAULT '0' COMMENT '0新人券 1满减券 2折扣券',
  `amount` decimal(10,2) NOT NULL COMMENT '面额/折扣值',
  `threshold_amount` decimal(10,2) DEFAULT NULL COMMENT '满减门槛',
  `total_cnt` int NOT NULL COMMENT '发行总量',
  `issued_cnt` int NOT NULL DEFAULT '0' COMMENT '已领取',
  `valid_days` int NOT NULL COMMENT '有效天数',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0停用',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='优惠券模板';

-- 用户优惠券（原 marketing 库）
CREATE TABLE `t_user_coupon` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `coupon_id` bigint NOT NULL,
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0未使用 1已使用 2过期',
  `receive_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `used_time` datetime DEFAULT NULL,
  `expire_time` datetime DEFAULT NULL,
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户优惠券';
