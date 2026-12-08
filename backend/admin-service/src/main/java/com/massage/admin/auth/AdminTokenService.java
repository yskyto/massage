package com.massage.admin.auth;

import com.massage.admin.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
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
 * 管理端 JWT 签发与解析（无状态鉴权，非对称 RS256）：
 * - 签发：RSA 私钥签名（私钥仅本服务持有，公钥下发网关统一验签）
 * - 解析：RSA 公钥校验签名与过期，返回账号 ID；黑名单中的 jti 视为已注销
 * - 注销：JWT 本身无状态，revoke 时将 jti 写入 Redis 黑名单（TTL 与 token 一致）
 */
@Service
@RequiredArgsConstructor
public class AdminTokenService {

    private final JwtProperties jwtProperties;
    private final StringRedisTemplate redisTemplate;

    private static final String BLACKLIST_PREFIX = "massage:admin:jwt:blacklist:";
    private static final String AUD_ADMIN = "ADMIN";

    /** 签发 JWT，返回 token 字符串（RS256） */
    public String create(Long adminUserId) {
        if (adminUserId == null) {
            throw new IllegalArgumentException("adminUserId 不能为空");
        }
        long now = System.currentTimeMillis();
        long expireMillis = Duration.ofHours(jwtProperties.getExpireHours()).toMillis();
        return Jwts.builder()
                .subject(String.valueOf(adminUserId))
                // audience 标识身份域：ADMIN（C 端 token 为 CLIENT），resolve 时强制校验，防止跨域撞号越权
                .audience().add(AUD_ADMIN).and()
                .id(UUID.randomUUID().toString().replace("-", ""))
                .issuedAt(new Date(now))
                .expiration(new Date(now + expireMillis))
                .signWith(privateKey())
                .compact();
    }

    /** 解析 JWT：签名/过期/黑名单/身份域(ADMIN) 校验通过返回账号 ID，否则 null */
    public Long resolve(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            Claims claims = parseClaims(token);
            if (!claims.getAudience().contains(AUD_ADMIN)) {
                return null;
            }
            if (claims.getId() != null && isBlacklisted(claims.getId())) {
                return null;
            }
            return Long.valueOf(claims.getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    /** 注销 token：解析出 jti 写入黑名单（解析失败忽略，幂等） */
    public void revoke(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        try {
            String jti = parseClaims(token).getId();
            if (jti != null) {
                blacklist(jti);
            }
        } catch (JwtException | IllegalArgumentException ignored) {
            // token 已失效则无需注销
        }
    }

    /** 按 jti 直接注销（拦截链路已解析过 token 时的快捷方式） */
    public void revokeJti(String jti) {
        if (jti != null && !jti.isBlank()) {
            blacklist(jti);
        }
    }

    /** 提取 token 的 jti；解析失败返回 null */
    public String jtiOf(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            return parseClaims(token).getId();
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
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
            byte[] der = Base64.getDecoder().decode(jwtProperties.getPrivateKeyBase64());
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException("JWT 私钥配置无效", e);
        }
    }

    /** RSA 公钥（X509 DER）：验签 */
    private PublicKey publicKey() {
        try {
            byte[] der = Base64.getDecoder().decode(jwtProperties.getPublicKeyBase64());
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException("JWT 公钥配置无效", e);
        }
    }

    private boolean isBlacklisted(String jti) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(BLACKLIST_PREFIX + jti));
    }

    private void blacklist(String jti) {
        redisTemplate.opsForValue().set(BLACKLIST_PREFIX + jti, "1",
                Duration.ofHours(jwtProperties.getExpireHours()));
    }
}
