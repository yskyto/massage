package com.massage.gateway.filter;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.List;

/**
 * 网关统一鉴权（第一层防线）：除白名单外，所有 /api/** 请求必须携带有效 JWT。
 * <ul>
 *   <li>白名单：管理端登录、C 端注册登录、所有 /health 健康检查</li>
 *   <li>校验：非对称 RS256 公钥验签 + 过期时间；按路径前缀选择身份域公钥——admin-service 用 massage.admin.jwt.public-key-base64，client-service 用 massage.user.jwt.public-key-base64（密钥独立，职责单一）</li>
 *   <li>私钥仅 admin-service / user-service 各自持有（签发），公钥非机密，可放公共配置下发</li>
 *   <li>细粒度权限点 / 数据权限仍在 admin-service 内二次校验（第二层防线），保持单一来源</li>
 *   <li>未登录 / 无效 token → HTTP 401 + MassageResult 结构（前端 error 分支可解析）</li>
 * </ul>
 * 路由层已收口：功能服务（user/trade/ops/technician）不对外暴露，仅 admin/client 聚合服务可经网关访问。
 */
@Slf4j
@Component
public class JwtAuthGlobalFilter implements GlobalFilter, Ordered {

    /** 公开白名单：无需登录即可访问 */
    private static final List<String> WHITELIST = List.of(
            // 管理端登录
            "/api/admin-service/admin/auth/login",
            // C 端注册登录（验证码下发/注册/登录；me 及业务接口仍需登录）
            "/api/client-service/client/account/sms-code",
            "/api/client-service/client/account/register",
            "/api/client-service/client/account/login",
            // C 端公开浏览（获客入口：首页聚合/技师列表/技师详情/技师评价/城市，均无需登录）
            "/api/client-service/client/home",
            "/api/client-service/client/technicians/**",
            "/api/client-service/client/cities",
            // 技师端公开接口（独立登录体系：验证码下发/登录/入驻申请免登录；工作台其余接口需技师 JWT）
            "/api/client-service/client/technician/sms-code",
            "/api/client-service/client/technician/login",
            "/api/client-service/client/technician/apply",
            // 智能客服对话（匿名可聊：游客可发起对话；涉及个人数据的话题由 ai-service 内工具层引导登录。
            // 注意：ai-service 其余接口——如 RAG 知识库索引 /ai/kb/**——不在白名单，仍要求登录）
            "/api/ai-service/ai/chat",
            "/api/ai-service/ai/chat/stream",
            // 质量回归评测（运维能力）：网关匿名放行，但 ai-service 内必须 X-Eval-Token 匹配
            //（massage.ai.eval.admin-token）；生产若需更严可改为内网直连 ai-service 端口绕过网关
            "/api/ai-service/ai/eval/**",
            // token 成本账单（P2-3，运营能力）：同上，ai-service 内必须 X-Cost-Token 匹配
            "/api/ai-service/ai/cost/**",
            // 本地文件存储静态资源（图片公开访问，走 ops-service 静态映射）
            "/uploads/**"
    );

    /** 管理端路由前缀（用管理端公钥验签） */
    private static final String ADMIN_ROUTE_PREFIX = "/api/admin-service/";

    /** 技师端路由前缀（用技师公钥验签，与 C 端 user 公钥域隔离） */
    private static final String TECHNICIAN_ROUTE_PREFIX = "/api/client-service/client/technician/";

    /** AI 客服中台路由前缀：被 C 端（匿名对话/游客）与 admin 端（评测/成本/RAG/知识库）共用，
     *  验签时 admin 公钥与 user 公钥任验其一通过即放行（chat/eval/cost 已在白名单匿名放行）。 */
    private static final String AI_ROUTE_PREFIX = "/api/ai-service/";

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    /** 管理端 RSA 公钥（X509 DER，Base64）：验签 admin-service 签发 token */
    @Value("${massage.admin.jwt.public-key-base64:}")
    private String adminPublicKeyBase64;

    /** C 端 RSA 公钥（X509 DER，Base64）：验签 user-service 签发 token */
    @Value("${massage.user.jwt.public-key-base64:}")
    private String userPublicKeyBase64;

    /** 技师端 RSA 公钥（X509 DER，Base64）：验签 technician-service 签发 token */
    @Value("${massage.technician.jwt.public-key-base64:}")
    private String technicianPublicKeyBase64;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        if (isWhitelist(path)) {
            return chain.filter(exchange);
        }
        String auth = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (auth != null && auth.startsWith("Bearer ") && verifyToken(auth.substring(7), path)) {
            return chain.filter(exchange);
        }
        return unauthorized(exchange);
    }

    @Override
    public int getOrder() {
        // 优先于网关内置过滤器执行
        return -100;
    }

    private boolean isWhitelist(String path) {
        if (path.endsWith("/health")) {
            return true;
        }
        for (String w : WHITELIST) {
            if (pathMatcher.match(w, path)) {
                return true;
            }
        }
        return false;
    }

    private boolean verifyToken(String token, String path) {
        try {
            if (path.startsWith(ADMIN_ROUTE_PREFIX)) {
                return verifyWith(adminPublicKey(), token);
            }
            if (path.startsWith(TECHNICIAN_ROUTE_PREFIX)) {
                return verifyWith(technicianPublicKey(), token);
            }
            if (path.startsWith(AI_ROUTE_PREFIX)) {
                // C 端 user token 或 admin token 任一有效即可（AI 中台双端共用）
                return verifyWith(adminPublicKey(), token) || verifyWith(userPublicKey(), token);
            }
            return verifyWith(userPublicKey(), token);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private boolean verifyWith(PublicKey key, String token) {
        try {
            Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    private PublicKey adminPublicKey() {
        try {
            byte[] der = Base64.getDecoder().decode(adminPublicKeyBase64);
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException("管理端 JWT 公钥配置无效", e);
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

    private PublicKey technicianPublicKey() {
        try {
            byte[] der = Base64.getDecoder().decode(technicianPublicKeyBase64);
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException("技师端 JWT 公钥配置无效", e);
        }
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] body = "{\"code\":401,\"message\":\"未登录或登录已过期\",\"success\":false}".getBytes(StandardCharsets.UTF_8);
        return exchange.getResponse().writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(body)));
    }
}
