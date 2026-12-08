-- 同城上门服务管理端领域库（massage_admin）：账号 / 角色 / 权限 / 数据权限
-- 幂等脚本：可重复执行；首次从 massage_user 迁移既有管理端数据
CREATE DATABASE IF NOT EXISTS `massage_admin` DEFAULT CHARACTER SET utf8mb4;
USE `massage_admin`;

-- 后台/代理商账号
CREATE TABLE IF NOT EXISTS `t_admin_user` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(64) NOT NULL COMMENT '登录用户名',
  `password_hash` varchar(128) NOT NULL COMMENT '密码hash(BCrypt)',
  `real_name` varchar(64) DEFAULT NULL COMMENT '真实姓名',
  `user_type` tinyint NOT NULL DEFAULT '0' COMMENT '0平台运营 1代理商 2客服',
  `agent_id` bigint DEFAULT NULL COMMENT '代理商ID',
  `city_code` varchar(32) DEFAULT NULL COMMENT '归属城市编码（数据权限本城市依据）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1正常 0禁用',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='后台/代理商账号';

-- 角色
CREATE TABLE IF NOT EXISTS `t_role` (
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

-- 权限点
CREATE TABLE IF NOT EXISTS `t_permission` (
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
CREATE TABLE IF NOT EXISTS `t_admin_user_role` (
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
CREATE TABLE IF NOT EXISTS `t_role_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `role_id` bigint NOT NULL,
  `perm_id` bigint NOT NULL,
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_role_id` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色-权限关联';

-- ---------- 初始化数据（角色 / 权限点 / 映射） ----------
INSERT INTO `t_role` (`role_code`, `role_name`, `data_scope`) VALUES
('super_admin', '超级管理员', 0),
('agent_admin', '城市代理管理员', 1),
('cs_admin', '客服', 2)
ON DUPLICATE KEY UPDATE `role_name` = VALUES(`role_name`), `data_scope` = VALUES(`data_scope`);

INSERT INTO `t_permission` (`perm_code`, `perm_name`, `perm_type`) VALUES
('dashboard:view', '仪表盘查看', 1),
('user:list', '用户管理查看', 2),
('user:detail', '用户详情查看', 2),
('user:status', '用户禁用/启用', 2),
('technician:list', '技师管理查看', 2),
('order:list', '订单管理查看', 2),
('order:detail', '订单详情查看', 2),
('finance:list', '财务结算查看', 2),
('coupon:list', '优惠券管理查看', 2),
('ops:list', '运营配置查看', 2),
('account:list', '后台账号管理', 2),
('role:list', '角色权限配置', 2)
ON DUPLICATE KEY UPDATE `perm_name` = VALUES(`perm_name`);

-- 超级管理员：全部权限
INSERT INTO `t_role_permission` (`role_id`, `perm_id`)
SELECT r.id, p.id FROM `t_role` r, `t_permission` p
WHERE r.role_code = 'super_admin'
  AND NOT EXISTS (SELECT 1 FROM `t_role_permission` rp WHERE rp.role_id = r.id AND rp.perm_id = p.id);

-- 城市代理管理员：本城市数据，开放看板/用户/技师/订单
INSERT INTO `t_role_permission` (`role_id`, `perm_id`)
SELECT r.id, p.id FROM `t_role` r, `t_permission` p
WHERE r.role_code = 'agent_admin'
  AND p.perm_code IN ('dashboard:view','user:list','user:detail','technician:list','order:list','order:detail')
  AND NOT EXISTS (SELECT 1 FROM `t_role_permission` rp WHERE rp.role_id = r.id AND rp.perm_id = p.id);

-- 客服：开放看板/订单
INSERT INTO `t_role_permission` (`role_id`, `perm_id`)
SELECT r.id, p.id FROM `t_role` r, `t_permission` p
WHERE r.role_code = 'cs_admin'
  AND p.perm_code IN ('dashboard:view','order:list','order:detail')
  AND NOT EXISTS (SELECT 1 FROM `t_role_permission` rp WHERE rp.role_id = r.id AND rp.perm_id = p.id);

-- ---------- 从 massage_user 迁移既有数据（幂等：已存在跳过） ----------
INSERT INTO `t_admin_user` (`id`, `username`, `password_hash`, `real_name`, `user_type`, `agent_id`, `city_code`, `status`, `is_deleted`, `create_time`, `update_time`)
SELECT `id`, `username`, `password_hash`, `real_name`, `user_type`, `agent_id`, `city_code`, `status`, `is_deleted`, `create_time`, `update_time`
FROM `massage_user`.`t_admin_user`
ON DUPLICATE KEY UPDATE `username` = VALUES(`username`);

INSERT INTO `t_admin_user_role` (`admin_user_id`, `role_id`)
SELECT ur.`admin_user_id`, ur.`role_id` FROM `massage_user`.`t_admin_user_role` ur
WHERE NOT EXISTS (SELECT 1 FROM `t_admin_user_role` t WHERE t.admin_user_id = ur.admin_user_id AND t.role_id = ur.role_id);

-- 已有 admin 账号补绑 super_admin（幂等）
INSERT INTO `t_admin_user_role` (`admin_user_id`, `role_id`)
SELECT u.id, r.id FROM `t_admin_user` u, `t_role` r
WHERE u.username = 'admin' AND r.role_code = 'super_admin'
  AND NOT EXISTS (SELECT 1 FROM `t_admin_user_role` ur WHERE ur.admin_user_id = u.id AND ur.role_id = r.id);
