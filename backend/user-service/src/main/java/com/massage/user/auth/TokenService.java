package com.massage.user.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

/**
 * C 端会话：JWT 签发 / 解析（无状态，非对称 RS256）。
 * - 签发：RSA 私钥签名（独立密钥对 massage.user.jwt.*，与管理端 massage.admin.jwt.* 职责分离）
 * - 解析：RSA 公钥校验签名、过期与 audience=CLIENT，返回 userId；网关用同一公钥统一验签
 * - 注销：JWT 无状态不可即时撤销；如需即时失效可扩展 Redis 黑名单（当前 C 端无注销场景）
 */
@Service
public class TokenService {

    private static final String AUD_CLIENT = "CLIENT";
    private static final Duration TOKEN_TTL = Duration.ofDays(7);

    @Value("${massage.user.jwt.private-key-base64:}")
    private String privateKeyBase64;

    @Value("${massage.user.jwt.public-key-base64:}")
    private String publicKeyBase64;

    /** 签发 C 端 JWT，返回 token 字符串（RS256，7 天有效） */
    public String create(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("userId 不能为空");
        }
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .audience().add(AUD_CLIENT).and()
                .id(UUID.randomUUID().toString().replace("-", ""))
                .issuedAt(new Date(now))
                .expiration(new Date(now + TOKEN_TTL.toMillis()))
                .signWith(privateKey())
                .compact();
    }

    /** 解析 C 端 JWT：签名/过期/audience 校验通过返回 userId，否则 null */
    public Long resolve(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            Claims claims = parseClaims(token);
            if (!claims.getAudience().contains(AUD_CLIENT)) {
                return null;
            }
            return Long.valueOf(claims.getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    /** 注销：JWT 无状态，当前实现为空操作（如需要可扩展 Redis 黑名单） */
    public void revoke(String token) {
        // no-op：C 端无注销场景；如需即时失效，参考管理端 AdminTokenService 黑名单方案
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(publicKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /** RSA 私钥（PKCS8 DER）：签发 */
    private PrivateKey privateKey() {
        try {
            byte[] der = Base64.getDecoder().decode(privateKeyBase64);
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException("JWT 私钥配置无效", e);
        }
    }

    /** RSA 公钥（X509 DER）：验签 */
    private PublicKey publicKey() {
        try {
            byte[] der = Base64.getDecoder().decode(publicKeyBase64);
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException("JWT 公钥配置无效", e);
        }
    }
}
