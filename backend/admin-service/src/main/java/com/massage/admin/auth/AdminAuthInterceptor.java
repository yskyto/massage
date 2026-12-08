package com.massage.admin.auth;

import com.massage.admin.dto.AdminSessionDTO;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 管理端统一权限拦截器：按 @RequirePerm 注解做 401 / 403 判定。
 * - 方法或类无 @RequirePerm：公开接口，放行（如登录）
 * - 有注解但会话为空：401 未登录
 * - 有注解且 value 为空：仅需登录
 * - 有注解且 value 非空：校验权限点，缺失返回 403
 */
@Component
public class AdminAuthInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }
        RequirePerm requirePerm = handlerMethod.getMethodAnnotation(RequirePerm.class);
        if (requirePerm == null) {
            requirePerm = handlerMethod.getBeanType().getAnnotation(RequirePerm.class);
        }
        if (requirePerm == null) {
            return true;
        }
        AdminSessionDTO session = AdminSessionContext.get();
        if (session == null) {
            throw new BusinessException(MassageResultCode.UNAUTHORIZED);
        }
        String permCode = requirePerm.value();
        if (permCode.isBlank()) {
            return true;
        }
        if (session.getPermCodes() == null || !session.getPermCodes().contains(permCode)) {
            throw new BusinessException(MassageResultCode.FORBIDDEN);
        }
        return true;
    }
}
