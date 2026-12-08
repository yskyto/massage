package com.massage.gateway.resolver;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * 限流 Key 解析器（V1 网关限流，bean 名 userKeyResolver，route.yml 经 #{@userKeyResolver} 引用）：
 * <ul>
 *   <li>优先按登录用户限流：C 端 JWT subject=userId（与 JwtAuthGlobalFilter 同一把用户公钥 RS256）</li>
 *   <li>未携带 / 无效 token：回落客户端 IP（X-Forwarded-For 首段，取不到用 remote address）</li>
 *   <li>解析失败仅降级 IP 维度，不影响请求放行（鉴权已由 JwtAuthGlobalFilter 完成）</li>
 * </ul>
 */
@Slf4j
@Component("userKeyResolver")
public class UserKeyResolver implements KeyResolver {

    private static final String X_FORWARDED_FOR = "X-Forwarded-For";

    @Value("${massage.user.jwt.public-key-base64:}")
    private String userPublicKeyBase64;

    @Override
    public Mono<String> resolve(ServerWebExchange exchange) {
        String userId = resolveUserId(
                exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
        String key = StringUtils.hasText(userId) ? "user:" + userId : "ip:" + clientIp(exchange);
        return Mono.just(key);
    }

    /** 解析 C 端 JWT subject（userId）；任何异常返回 null（由调用方回落 IP 维度） */
    private String resolveUserId(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return null;
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(userPublicKey())
                    .build()
                    .parseSignedClaims(authHeader.substring(7))
                    .getPayload();
            return claims.getSubject();
        } catch (JwtException | IllegalArgumentException | IllegalStateException e) {
            return null;
        }
    }

    private PublicKey userPublicKey() {
        try {
            byte[] der = Base64.getDecoder().decode(userPublicKeyBase64);
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException("C 端 JWT 公钥配置无效", e);
        }
    }

    private String clientIp(ServerWebExchange exchange) {
        String forwarded = exchange.getRequest().getHeaders().getFirst(X_FORWARDED_FOR);
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        InetSocketAddress remote = exchange.getRequest().getRemoteAddress();
        return remote != null && remote.getAddress() != null
                ? remote.getAddress().getHostAddress() : "unknown";
    }
}
