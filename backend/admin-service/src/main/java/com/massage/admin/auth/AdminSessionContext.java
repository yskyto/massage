package com.massage.admin.auth;

import com.massage.admin.dto.AdminSessionDTO;

/**
 * 管理端会话上下文：JWT 过滤器解析成功后写入 ThreadLocal，
 * Controller 通过 {@link #get()} 获取当前登录会话（含角色、权限点、数据权限范围）。
 */
public final class AdminSessionContext {

    private static final ThreadLocal<AdminSessionDTO> HOLDER = new ThreadLocal<>();

    private AdminSessionContext() {
    }

    public static void set(AdminSessionDTO session) {
        HOLDER.set(session);
    }

    /** 当前请求会话；未登录或 token 无效时为 null */
    public static AdminSessionDTO get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
