package com.massage.admin.controller;

import com.massage.admin.auth.AdminSessionContext;
import com.massage.admin.auth.RequirePerm;
import com.massage.admin.dto.AdminSessionDTO;
import com.massage.admin.service.AdminAuthService;
import com.massage.admin.service.vo.AdminLoginVO;
import com.massage.common.result.MassageResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.Serializable;

/**
 * 管理端登录（业务维度：登录/当前会话/退出；鉴权机制在 AdminJwtAuthFilter / AdminAuthInterceptor）。
 * 路由 /admin/auth 为既有契约（管理端前端已对接），类名按业务语义命名。
 */
@RestController
@RequestMapping("/admin/auth")
@RequiredArgsConstructor
public class AdminLoginController {

    private final AdminAuthService adminAuthService;

    /** 登录：JWT + RBAC 会话（角色/权限点/数据权限）。公开接口，无需 token */
    @PostMapping("/login")
    public MassageResult<AdminLoginVO> login(@RequestBody @Valid LoginReq req) {
        return MassageResult.success(adminAuthService.login(req.getUsername(), req.getPassword()));
    }

    /** 当前会话（刷新恢复账号信息）。仅需登录 */
    @RequirePerm
    @GetMapping("/me")
    public MassageResult<AdminLoginVO.AdminUserVO> me() {
        AdminSessionDTO session = AdminSessionContext.get();
        return MassageResult.success(adminAuthService.me(session.getAdminUserId()));
    }

    /** 退出登录：注销当前 JWT（黑名单）。仅需登录 */
    @RequirePerm
    @PostMapping("/logout")
    public MassageResult<Void> logout() {
        AdminSessionDTO session = AdminSessionContext.get();
        adminAuthService.logout(session.getJti());
        return MassageResult.success(null);
    }

    @Data
    public static class LoginReq implements Serializable {
        @NotBlank(message = "用户名不能为空")
        private String username;

        @NotBlank(message = "密码不能为空")
        private String password;
    }
}
