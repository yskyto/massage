package com.massage.admin.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.admin.entity.AdminUser;
import com.massage.admin.entity.AdminUserRole;
import com.massage.admin.mapper.AdminUserMapper;
import com.massage.admin.mapper.AdminUserRoleMapper;
import com.massage.admin.service.AdminSessionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 开发期初始化：默认管理端账号（admin / admin123）幂等补全。
 * ① 账号不存在 → 创建并绑定 super_admin 角色；
 * ② 账号存在但缺角色关联 → 补绑（避免半初始化状态导致"账号未分配角色"）。
 * TODO 生产环境移除：默认账号由运营后台创建，密码策略强制修改。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminUserInitRunner implements ApplicationRunner {

    private static final String DEFAULT_USERNAME = "admin";
    private static final String SUPER_ADMIN_ROLE = "super_admin";

    private final AdminUserMapper adminUserMapper;
    private final AdminUserRoleMapper adminUserRoleMapper;
    private final AdminSessionService adminSessionService;
    private final BCryptPasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        Long superRoleId = adminSessionService.findRoleIdByCode(SUPER_ADMIN_ROLE);
        if (superRoleId == null) {
            log.warn("[dev-init] 角色表缺少 {}，请先执行 sql/admin-rbac.sql 初始化", SUPER_ADMIN_ROLE);
            return;
        }
        AdminUser admin = adminUserMapper.selectOne(
                new LambdaQueryWrapper<AdminUser>().eq(AdminUser::getUsername, DEFAULT_USERNAME));
        if (admin == null) {
            admin = new AdminUser();
            admin.setUsername(DEFAULT_USERNAME);
            admin.setPasswordHash(passwordEncoder.encode("admin123"));
            admin.setRealName("系统管理员");
            admin.setUserType(0);
            admin.setStatus(1);
            adminUserMapper.insert(admin);
            bindRole(admin.getId(), superRoleId);
            log.warn("[dev-init] 已创建默认管理端账号：admin / admin123（生产环境请移除本初始化）");
        } else {
            Long linkCount = adminUserRoleMapper.selectCount(
                    new LambdaQueryWrapper<AdminUserRole>()
                            .eq(AdminUserRole::getAdminUserId, admin.getId())
                            .eq(AdminUserRole::getRoleId, superRoleId));
            if (linkCount == null || linkCount == 0) {
                bindRole(admin.getId(), superRoleId);
                log.warn("[dev-init] 已为 admin 补绑角色 {}", SUPER_ADMIN_ROLE);
            }
        }
    }

    private void bindRole(Long adminUserId, Long roleId) {
        AdminUserRole link = new AdminUserRole();
        link.setAdminUserId(adminUserId);
        link.setRoleId(roleId);
        adminUserRoleMapper.insert(link);
    }
}
