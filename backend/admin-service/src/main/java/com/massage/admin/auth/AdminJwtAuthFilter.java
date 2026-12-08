package com.massage.admin.auth;

import com.massage.admin.dto.AdminSessionDTO;
import com.massage.admin.service.AdminSessionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 管理端 JWT 解析过滤器：解析 Bearer token → 账号 → 实时 RBAC 会话，
 * 写入 {@link AdminSessionContext} 供拦截器与 Controller 使用。
 * 本过滤器只做"能解析就装载"，不直接拒绝请求；
 * 是否需要登录 / 权限由 {@link AdminAuthInterceptor} 按 @RequirePerm 决定。
 */
@Component
@RequiredArgsConstructor
public class AdminJwtAuthFilter extends OncePerRequestFilter {

    private final AdminTokenService adminTokenService;
    private final AdminSessionService adminSessionService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String auth = request.getHeader(HttpHeaders.AUTHORIZATION);
            String token = parseBearer(auth);
            if (token != null) {
                Long adminId = adminTokenService.resolve(token);
                if (adminId != null) {
                    AdminSessionDTO session = adminSessionService.resolve(adminId);
                    if (session != null) {
                        session.setJti(adminTokenService.jtiOf(token));
                        AdminSessionContext.set(session);
                    }
                }
            }
        } catch (Exception ignored) {
            // 解析失败视为未登录，交由拦截器返回 401
        }
        try {
            filterChain.doFilter(request, response);
        } finally {
            AdminSessionContext.clear();
        }
    }

    private String parseBearer(String auth) {
        if (auth == null || !auth.startsWith("Bearer ")) {
            return null;
        }
        return auth.substring(7);
    }
}
