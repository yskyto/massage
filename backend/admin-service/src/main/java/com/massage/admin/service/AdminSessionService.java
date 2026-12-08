package com.massage.admin.service;

import com.massage.admin.dto.AdminSessionDTO;

/**
 * 管理端 RBAC 会话服务：账号 → 角色 → 权限点 / 数据权限范围（admin-service 领域内）
 */
public interface AdminSessionService {

    /**
     * 解析账号 RBAC 会话（角色编码 + 数据范围 + 代理商/城市归属）。
     * 账号不存在或已禁用返回 null。
     */
    AdminSessionDTO resolve(Long adminUserId);

    /**
     * 校验账号是否拥有指定权限点（功能权限）。
     * 账号无启用角色或无该权限点返回 false。
     */
    boolean hasPerm(Long adminUserId, String permCode);

    /**
     * 按角色编码查询角色 ID（角色不存在返回 null）。
     */
    Long findRoleIdByCode(String roleCode);
}
