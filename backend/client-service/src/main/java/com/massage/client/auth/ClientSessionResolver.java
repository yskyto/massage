package com.massage.client.auth;

import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import com.massage.user.api.UserFeignFacade;
import com.massage.user.api.dto.TokenValidateReq;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * C 端会话解析器（client-service BFF）：Bearer token → userId（经 user-service 会话校验 Feign）。
 */
@Component
@RequiredArgsConstructor
public class ClientSessionResolver {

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

    public String extractToken(String auth) {
        if (auth == null || !auth.startsWith(TOKEN_PREFIX)) {
            return null;
        }
        return auth.substring(TOKEN_PREFIX.length()).trim();
    }
}
