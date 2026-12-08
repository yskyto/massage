package com.massage.admin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.admin.dto.AdminSessionDTO;
import com.massage.admin.entity.AdminUser;
import com.massage.admin.entity.AdminUserRole;
import com.massage.admin.entity.Permission;
import com.massage.admin.entity.Role;
import com.massage.admin.entity.RolePermission;
import com.massage.admin.mapper.AdminUserMapper;
import com.massage.admin.mapper.AdminUserRoleMapper;
import com.massage.admin.mapper.PermissionMapper;
import com.massage.admin.mapper.RoleMapper;
import com.massage.admin.mapper.RolePermissionMapper;
import com.massage.admin.service.AdminOrgService;
import com.massage.admin.service.AdminSessionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * RBAC 会话服务实现：账号 → 角色（data_scope）→ 权限点。
 * 数据权限范围由角色 data_scope 决定，归属维度（agentId/cityCode）来自账号资料。
 */
@Service
@RequiredArgsConstructor
public class AdminSessionServiceImpl implements AdminSessionService {

    private final AdminUserMapper adminUserMapper;
    private final AdminUserRoleMapper adminUserRoleMapper;
    private final RoleMapper roleMapper;
    private final RolePermissionMapper rolePermissionMapper;
    private final PermissionMapper permissionMapper;
    private final AdminOrgService adminOrgService;

    @Override
    public AdminSessionDTO resolve(Long adminUserId) {
        if (adminUserId == null) {
            return null;
        }
        AdminUser admin = adminUserMapper.selectById(adminUserId);
        if (admin == null || admin.getStatus() == null || admin.getStatus() != 1) {
            return null;
        }
        Role role = loadEnabledRole(adminUserId);
        if (role == null) {
            return null;
        }
        AdminSessionDTO session = new AdminSessionDTO();
        session.setAdminUserId(admin.getId());
        session.setUsername(admin.getUsername());
        session.setRealName(admin.getRealName());
        session.setUserType(admin.getUserType());
        session.setAgentId(admin.getAgentId());
        session.setCityCode(admin.getCityCode());
        session.setOrgId(admin.getOrgId());
        session.setOrgName(adminOrgService.getOrgName(admin.getOrgId()));
        session.setStoreId(admin.getStoreId());
        session.setRoleCode(role.getRoleCode());
        session.setRoleName(role.getRoleName());
        session.setDataScope(role.getDataScope());
        session.setPermCodes(new ArrayList<>(listPermCodes(role.getId())));
        return session;
    }

    @Override
    public boolean hasPerm(Long adminUserId, String permCode) {
        if (adminUserId == null || permCode == null || permCode.isBlank()) {
            return false;
        }
        Role role = loadEnabledRole(adminUserId);
        if (role == null) {
            return false;
        }
        return listPermCodes(role.getId()).contains(permCode);
    }

    @Override
    public Long findRoleIdByCode(String roleCode) {
        if (roleCode == null || roleCode.isBlank()) {
            return null;
        }
        Role role = roleMapper.selectOne(
                new LambdaQueryWrapper<Role>()
                        .eq(Role::getRoleCode, roleCode)
                        .eq(Role::getStatus, 1));
        return role == null ? null : role.getId();
    }

    /** 加载账号第一个启用角色（角色停用或已删除则跳过） */
    private Role loadEnabledRole(Long adminUserId) {
        List<AdminUserRole> links = adminUserRoleMapper.selectList(
                new LambdaQueryWrapper<AdminUserRole>()
                        .eq(AdminUserRole::getAdminUserId, adminUserId));
        if (links.isEmpty()) {
            return null;
        }
        List<Long> roleIds = links.stream().map(AdminUserRole::getRoleId).collect(Collectors.toList());
        List<Role> roles = roleMapper.selectByIds(roleIds).stream()
                .filter(r -> r.getStatus() != null && r.getStatus() == 1)
                .collect(Collectors.toList());
        return roles.isEmpty() ? null : roles.get(0);
    }

    /** 角色拥有的权限点编码集合 */
    private Set<String> listPermCodes(Long roleId) {
        List<RolePermission> links = rolePermissionMapper.selectList(
                new LambdaQueryWrapper<RolePermission>().eq(RolePermission::getRoleId, roleId));
        if (links.isEmpty()) {
            return Collections.emptySet();
        }
        List<Long> permIds = links.stream().map(RolePermission::getPermId).collect(Collectors.toList());
        return permissionMapper.selectByIds(permIds).stream()
                .filter(p -> p.getStatus() != null && p.getStatus() == 1)
                .map(Permission::getPermCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }
}
