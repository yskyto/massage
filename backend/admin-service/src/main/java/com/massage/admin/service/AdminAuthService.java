package com.massage.admin.service;

import com.massage.admin.service.vo.AdminLoginVO;

/**
 * 管理端认证服务：登录 / 当前会话（admin-service 领域内，不依赖 user-service）
 */
public interface AdminAuthService {

    /** 登录：校验账号密码，签发 token，返回 RBAC 会话信息 */
    AdminLoginVO login(String username, String password);

    /** 当前会话：按账号 ID 返回 RBAC 会话信息 */
    AdminLoginVO.AdminUserVO me(Long adminUserId);

    /** 退出登录：将 jti 加入黑名单，使对应 JWT 失效（幂等） */
    void logout(String jti);
}
