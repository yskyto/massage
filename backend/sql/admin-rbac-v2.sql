-- ============================================================
-- massage_admin 领域库：标准 RBAC + 组织架构（admin-rbac-v2.sql）
-- 覆盖：组织结构树 / 管理端账号 / 角色（功能权限+数据权限）/ 权限树（菜单·按钮·接口）
-- 幂等脚本：可重复执行
-- 数据权限语义：data_scope 0=全部数据 1=本组织及子组织 2=仅本组织 3=仅本人
-- 组织类型：org_type 1=总部 2=大区 3=城市 4=片区（小区）
-- ============================================================
CREATE DATABASE IF NOT EXISTS `massage_admin` DEFAULT CHARACTER SET utf8mb4;
USE `massage_admin`;

-- ---------- 1. 组织结构树 ----------
CREATE TABLE IF NOT EXISTS `t_sys_org` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `parent_id` bigint NOT NULL DEFAULT '0' COMMENT '父组织ID，0=根（总部）',
  `org_code` varchar(32) NOT NULL COMMENT '组织编码（唯一）',
  `org_name` varchar(64) NOT NULL COMMENT '组织名称',
  `org_type` tinyint NOT NULL DEFAULT '3' COMMENT '组织类型：1总部 2大区 3城市 4片区',
  `city_code` varchar(32) DEFAULT NULL COMMENT '城市编码（org_type=3 城市节点时映射业务城市编码）',
  `leader` varchar(64) DEFAULT NULL COMMENT '负责人',
  `leader_phone` varchar(20) DEFAULT NULL COMMENT '负责人电话',
  `sort` int NOT NULL DEFAULT '0' COMMENT '排序',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0停用',
  `is_deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_org_code` (`org_code`),
  KEY `idx_parent_id` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='组织结构树（总部/大区/城市/片区）';

-- 根组织：总部（幂等）
INSERT INTO `t_sys_org` (`parent_id`, `org_code`, `org_name`, `org_type`, `sort`, `status`)
SELECT 0, 'HQ', '总部', 1, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM `t_sys_org` WHERE `org_code` = 'HQ');

-- ---------- 2. t_admin_user 增加组织归属 ----------
SET @org_col = (SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = 'massage_admin' AND TABLE_NAME = 't_admin_user' AND COLUMN_NAME = 'org_id');
SET @org_ddl = IF(@org_col = 0,
  'ALTER TABLE `t_admin_user` ADD COLUMN `org_id` bigint DEFAULT NULL COMMENT ''归属组织ID（数据权限组织维度依据）'' AFTER `city_code`',
  'SELECT 1');
PREPARE org_stmt FROM @org_ddl; EXECUTE org_stmt; DEALLOCATE PREPARE org_stmt;

-- 既有 admin 账号绑定总部（幂等：org_id 为空时补）
UPDATE `t_admin_user` u
SET u.`org_id` = (SELECT o.`id` FROM `t_sys_org` o WHERE o.`org_code` = 'HQ')
WHERE u.`org_id` IS NULL;

-- ---------- 3. t_permission 增强：菜单路由 / 图标 / 排序 ----------
SET @path_col = (SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = 'massage_admin' AND TABLE_NAME = 't_permission' AND COLUMN_NAME = 'path');
SET @path_ddl = IF(@path_col = 0,
  'ALTER TABLE `t_permission` ADD COLUMN `path` varchar(128) DEFAULT NULL COMMENT ''菜单路由（perm_type=1 菜单）'' AFTER `parent_id`, ADD COLUMN `icon` varchar(64) DEFAULT NULL COMMENT ''菜单图标'' AFTER `path`, ADD COLUMN `sort` int NOT NULL DEFAULT ''0'' COMMENT ''排序'' AFTER `icon`',
  'SELECT 1');
PREPARE path_stmt FROM @path_ddl; EXECUTE path_stmt; DEALLOCATE PREPARE path_stmt;

-- ---------- 4. 权限树数据（菜单节点 + 操作点，幂等） ----------
-- 4.1 一级菜单（模块）
INSERT INTO `t_permission` (`perm_code`, `perm_name`, `perm_type`, `parent_id`, `path`, `icon`, `sort`) VALUES
('dashboard', '工作台', 1, NULL, '/admin/home', 'home', 1),
('user', '用户管理', 1, NULL, '/admin/users', 'user', 2),
('technician', '技师管理', 1, NULL, '/admin/techs', 'team', 3),
('order', '订单管理', 1, NULL, '/admin/orders', 'order', 4),
('finance', '财务结算', 1, NULL, '/admin/finance', 'finance', 5),
('ops', '运营配置', 1, NULL, '/admin/ops', 'ops', 6),
('org', '组织架构', 1, NULL, '/admin/orgs', 'org', 7),
('perm', '权限管理', 1, NULL, '/admin/permissions', 'perm', 8),
('account', '账号管理', 1, NULL, '/admin/accounts', 'account', 9),
('role', '角色权限', 1, NULL, '/admin/rbac', 'role', 10)
ON DUPLICATE KEY UPDATE `perm_name` = VALUES(`perm_name`), `path` = VALUES(`path`), `icon` = VALUES(`icon`), `sort` = VALUES(`sort`);

-- 4.2 操作/按钮权限（挂到对应菜单下；父 ID 先用会话变量缓存，避免 1093）
SET @m_dashboard = (SELECT id FROM `t_permission` WHERE `perm_code` = 'dashboard');
SET @m_user = (SELECT id FROM `t_permission` WHERE `perm_code` = 'user');
SET @m_technician = (SELECT id FROM `t_permission` WHERE `perm_code` = 'technician');
SET @m_order = (SELECT id FROM `t_permission` WHERE `perm_code` = 'order');
SET @m_finance = (SELECT id FROM `t_permission` WHERE `perm_code` = 'finance');
SET @m_ops = (SELECT id FROM `t_permission` WHERE `perm_code` = 'ops');
SET @m_org = (SELECT id FROM `t_permission` WHERE `perm_code` = 'org');
SET @m_perm = (SELECT id FROM `t_permission` WHERE `perm_code` = 'perm');
SET @m_account = (SELECT id FROM `t_permission` WHERE `perm_code` = 'account');
SET @m_role = (SELECT id FROM `t_permission` WHERE `perm_code` = 'role');

INSERT INTO `t_permission` (`perm_code`, `perm_name`, `perm_type`, `parent_id`, `sort`) VALUES
('dashboard:view', '工作台查看', 2, @m_dashboard, 1),
('user:list', '用户列表查看', 2, @m_user, 1),
('user:detail', '用户详情查看', 2, @m_user, 2),
('user:status', '用户禁用/启用', 2, @m_user, 3),
('technician:list', '技师列表查看', 2, @m_technician, 1),
('order:list', '订单列表查看', 2, @m_order, 1),
('order:detail', '订单详情查看', 2, @m_order, 2),
('finance:list', '财务结算查看', 2, @m_finance, 1),
('ops:list', '运营配置查看', 2, @m_ops, 1),
('org:create', '组织新增', 2, @m_org, 1),
('org:update', '组织编辑', 2, @m_org, 2),
('org:delete', '组织删除', 2, @m_org, 3),
('perm:create', '权限新增', 2, @m_perm, 1),
('perm:update', '权限编辑', 2, @m_perm, 2),
('perm:delete', '权限删除', 2, @m_perm, 3),
('account:create', '账号新增', 2, @m_account, 1),
('account:update', '账号编辑', 2, @m_account, 2),
('account:status', '账号启停', 2, @m_account, 3),
('account:reset', '账号重置密码', 2, @m_account, 4),
('role:create', '角色新增', 2, @m_role, 1),
('role:update', '角色编辑', 2, @m_role, 2),
('role:status', '角色启停', 2, @m_role, 3),
('role:assign', '角色分配权限', 2, @m_role, 4),
-- 旧权限点补挂到新菜单（幂等 UPDATE parent_id）
('coupon:list', '优惠券管理查看', 2, @m_ops, 2),
('account:list', '后台账号管理', 2, @m_account, 5),
('role:list', '角色权限配置', 2, @m_role, 5)
ON DUPLICATE KEY UPDATE `perm_name` = VALUES(`perm_name`), `parent_id` = VALUES(`parent_id`);

-- ---------- 5. 角色数据权限语义更新（幂等） ----------
-- data_scope：0 全部数据；1 本组织及子组织；2 仅本组织；3 仅本人
INSERT INTO `t_role` (`role_code`, `role_name`, `data_scope`) VALUES
('super_admin', '超级管理员', 0),
('agent_admin', '大区/城市管理员', 1),
('cs_admin', '客服', 3)
ON DUPLICATE KEY UPDATE `role_name` = VALUES(`role_name`), `data_scope` = VALUES(`data_scope`);

-- ---------- 6. 角色-权限映射（幂等，先清重建避免脏映射） ----------
-- 超级管理员：全部启用权限
INSERT INTO `t_role_permission` (`role_id`, `perm_id`)
SELECT r.id, p.id FROM `t_role` r, `t_permission` p
WHERE r.role_code = 'super_admin' AND p.`status` = 1
  AND NOT EXISTS (SELECT 1 FROM `t_role_permission` rp WHERE rp.role_id = r.id AND rp.perm_id = p.id);

-- 大区/城市管理员：工作台 + 用户/技师/订单（数据范围受组织限制）
INSERT INTO `t_role_permission` (`role_id`, `perm_id`)
SELECT r.id, p.id FROM `t_role` r, `t_permission` p
WHERE r.role_code = 'agent_admin'
  AND p.perm_code IN ('dashboard','dashboard:view','user','user:list','user:detail',
                      'technician','technician:list','order','order:list','order:detail')
  AND NOT EXISTS (SELECT 1 FROM `t_role_permission` rp WHERE rp.role_id = r.id AND rp.perm_id = p.id);

-- 客服：工作台 + 订单
INSERT INTO `t_role_permission` (`role_id`, `perm_id`)
SELECT r.id, p.id FROM `t_role` r, `t_permission` p
WHERE r.role_code = 'cs_admin'
  AND p.perm_code IN ('dashboard','dashboard:view','order','order:list','order:detail')
  AND NOT EXISTS (SELECT 1 FROM `t_role_permission` rp WHERE rp.role_id = r.id AND rp.perm_id = p.id);

-- ---------- 7. 从 massage_user 迁移既有数据（幂等） ----------
INSERT INTO `t_admin_user` (`id`, `username`, `password_hash`, `real_name`, `user_type`, `agent_id`, `city_code`, `org_id`, `status`, `is_deleted`, `create_time`, `update_time`)
SELECT `id`, `username`, `password_hash`, `real_name`, `user_type`, `agent_id`, `city_code`,
       (SELECT o.`id` FROM `t_sys_org` o WHERE o.`org_code` = 'HQ'),
       `status`, `is_deleted`, `create_time`, `update_time`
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
