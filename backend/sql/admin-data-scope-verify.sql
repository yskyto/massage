-- ============================================================
-- 数据权限联动验证：组织树 + agent_admin 账号 + C 端用户数据
-- 幂等：可重复执行
-- 预期：agent_ny（绑定南阳城市，角色 agent_admin=本组织及子组织）
--       登录后「用户管理」列表仅显示 南阳(411300) 的用户
-- ============================================================

-- 1. 组织树：华中大区（总部下）→ 南阳城市 / 郑州城市
INSERT INTO massage_admin.t_sys_org (org_code, org_name, org_type, city_code, parent_id, sort, status, is_deleted, create_time, update_time)
SELECT 'NC-HZ', '华中大区', 2, NULL, 1, 1, 1, 0, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM massage_admin.t_sys_org WHERE org_code = 'NC-HZ' AND is_deleted = 0);

INSERT INTO massage_admin.t_sys_org (org_code, org_name, org_type, city_code, parent_id, sort, status, is_deleted, create_time, update_time)
SELECT 'NC-NY', '南阳城市', 3, '411300', (SELECT id FROM massage_admin.t_sys_org WHERE org_code = 'NC-HZ' AND is_deleted = 0 LIMIT 1), 1, 1, 0, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM massage_admin.t_sys_org WHERE org_code = 'NC-NY' AND is_deleted = 0);

INSERT INTO massage_admin.t_sys_org (org_code, org_name, org_type, city_code, parent_id, sort, status, is_deleted, create_time, update_time)
SELECT 'NC-ZZ', '郑州城市', 3, '410100', (SELECT id FROM massage_admin.t_sys_org WHERE org_code = 'NC-HZ' AND is_deleted = 0 LIMIT 1), 2, 1, 0, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM massage_admin.t_sys_org WHERE org_code = 'NC-ZZ' AND is_deleted = 0);

-- 2. agent_admin 测试账号：agent_ny / admin123（复用 admin 哈希），绑定南阳城市
INSERT INTO massage_admin.t_admin_user (username, password_hash, real_name, user_type, agent_id, city_code, org_id, status, is_deleted, create_time, update_time)
SELECT 'agent_ny', '$2a$10$2iGv6qevp1KlX1kBebrVWuDIYygF.sEX78oajr1usLTL5iXn7C4E.', '南阳代理', 1, NULL, '411300',
       (SELECT id FROM massage_admin.t_sys_org WHERE org_code = 'NC-NY' AND is_deleted = 0 LIMIT 1),
       1, 0, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM massage_admin.t_admin_user WHERE username = 'agent_ny' AND is_deleted = 0);

-- 3. 绑定角色 agent_admin
INSERT INTO massage_admin.t_admin_user_role (admin_user_id, role_id, is_deleted, create_time, update_time)
SELECT u.id, r.id, 0, NOW(), NOW()
FROM massage_admin.t_admin_user u
JOIN massage_admin.t_role r ON r.role_code = 'agent_admin' AND r.is_deleted = 0
WHERE u.username = 'agent_ny' AND u.is_deleted = 0
  AND NOT EXISTS (
      SELECT 1 FROM massage_admin.t_admin_user_role ur
      WHERE ur.admin_user_id = u.id AND ur.role_id = r.id AND ur.is_deleted = 0
  );

-- 4. C 端用户（massage_user）：南阳 1 个、郑州 1 个、无城市 1 个
INSERT IGNORE INTO massage_user.t_user (phone, nickname, real_name, city_code, is_real_auth, status, is_deleted, create_time, update_time)
VALUES ('13800000001', '南阳用户甲', '王南', '411300', 1, 1, 0, NOW(), NOW()),
       ('13800000002', '郑州用户乙', '李郑', '410100', 0, 1, 0, NOW(), NOW()),
       ('13800000003', '无城市用户丙', '赵无', NULL, 0, 1, 0, NOW(), NOW());

-- 5. 回查
SELECT '-- 组织树 --' AS info;
SELECT id, org_code, org_name, org_type, city_code, parent_id, status FROM massage_admin.t_sys_org WHERE is_deleted = 0 ORDER BY id;

SELECT '-- agent_ny 账号 --' AS info;
SELECT u.id, u.username, u.org_id, o.org_name, u.city_code, r.role_code, r.data_scope
FROM massage_admin.t_admin_user u
JOIN massage_admin.t_admin_user_role ur ON ur.admin_user_id = u.id AND ur.is_deleted = 0
JOIN massage_admin.t_role r ON r.id = ur.role_id
LEFT JOIN massage_admin.t_sys_org o ON o.id = u.org_id
WHERE u.username = 'agent_ny' AND u.is_deleted = 0;

SELECT '-- C 端用户 --' AS info;
SELECT id, phone, nickname, city_code, status FROM massage_user.t_user WHERE is_deleted = 0 ORDER BY id;

SELECT '-- agent_admin 可见城市（南阳及其子片区）--' AS info;
SELECT org_code, org_name, city_code FROM massage_admin.t_sys_org
WHERE is_deleted = 0 AND status = 1
  AND (org_code = 'NC-NY' OR parent_id IN (SELECT id FROM massage_admin.t_sys_org WHERE org_code = 'NC-NY' AND is_deleted = 0));
