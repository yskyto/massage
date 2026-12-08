SELECT id, username, password_hash, org_id, city_code FROM massage_admin.t_admin_user WHERE is_deleted=0;
SELECT id, role_code, role_name, data_scope, status FROM massage_admin.t_role WHERE is_deleted=0;
SELECT u.username, r.role_code FROM massage_admin.t_admin_user u JOIN massage_admin.t_admin_user_role ur ON ur.admin_user_id=u.id AND ur.is_deleted=0 JOIN massage_admin.t_role r ON r.id=ur.role_id WHERE u.is_deleted=0;
SELECT id, org_code, org_name, org_type, city_code, parent_id, status FROM massage_admin.t_sys_org WHERE is_deleted=0;
SELECT COUNT(*) AS user_cnt FROM massage_user.t_user WHERE is_deleted=0;
