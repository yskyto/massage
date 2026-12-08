SELECT id, perm_code, perm_name, perm_type, parent_id FROM massage_admin.t_permission WHERE is_deleted=0 AND (perm_code LIKE 'order%' OR perm_code LIKE '%order%') ORDER BY id;
SELECT '-- agent_admin 权限 --' AS info;
SELECT p.perm_code FROM massage_admin.t_role_permission rp JOIN massage_admin.t_permission p ON p.id=rp.perm_id WHERE rp.role_id=(SELECT id FROM massage_admin.t_role WHERE role_code='agent_admin' AND is_deleted=0);
