package com.massage.ai.auth;

import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import com.massage.user.api.UserFeignFacade;
import com.massage.user.api.dto.TokenValidateReq;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * C 端会话解析器（ai-service）：Bearer token → userId（经 user-service 会话校验 Feign）。
 * 与 client-service 的 ClientSessionResolver 同构，保证客服工具只能操作当前登录用户自己的数据。
 * <p>
 * 游客模式：客服对话接口（/ai/chat、/ai/chat/stream）为匿名可访问（网关白名单），
 * 未携带 token 时解析为游客（userId=null），对话照常进行；涉及个人数据的工具在
 * 工具层返回"需要登录"引导。携带 token 时仍严格校验（无效/过期 → 401），
 * 不静默降级为游客。
 */
@Component
@RequiredArgsConstructor
public class AiSessionResolver {

    private static final String TOKEN_HEADER = "Authorization";
    private static final String TOKEN_PREFIX = "Bearer ";

    private final UserFeignFacade userFeignFacade;

    /** 从 Authorization 头解析当前 C 端用户；未登录 401 */
    public Long requireUserId(String auth) {
        String token = extractToken(auth);
        if (token == null) {
            throw new BusinessException(MassageResultCode.UNAUTHORIZED);
        }
        return resolveUserId(token);
    }

    /**
     * 从 Authorization 头解析当前 C 端用户（可选）：未携带 token → 游客（返回 null）；
     * 携带 token 则严格校验，无效/过期抛 401。
     */
    public Long optionalUserId(String auth) {
        String token = extractToken(auth);
        if (token == null) {
            return null;
        }
        return resolveUserId(token);
    }

    /** 按 token 解析 userId；无效 401 */
    public Long resolveUserId(String token) {
        if (token == null || token.isBlank()) {
            throw new BusinessException(MassageResultCode.UNAUTHORIZED);
        }
        TokenValidateReq req = new TokenValidateReq();
        req.setToken(token);
        MassageResult<Long> result = userFeignFacade.validateToken(req);
        if (!result.isSuccess() || result.getData() == null) {
            throw new BusinessException(MassageResultCode.UNAUTHORIZED);
        }
        return result.getData();
    }

    private String extractToken(String auth) {
        if (auth == null || !auth.startsWith(TOKEN_PREFIX)) {
            return null;
        }
        return auth.substring(TOKEN_PREFIX.length()).trim();
    }
}
