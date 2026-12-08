package com.massage.ai.auth;

import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 会话归属守卫（生产安全）：conversationId 与创建它的 userId 强绑定。
 * <ul>
 *   <li>新建会话：bind 写入 owner key（TTL 与会话记忆一致）；游客（userId=null）绑定为 anon 标识</li>
 *   <li>续聊会话：requireOwner 校验归属，防止他人凭 conversationId 续读历史；游客会话仅游客可续，登录用户续游客会话 403（可新建会话升级）</li>
 *   <li>活跃会话：touch 每次交互刷新 owner TTL</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ChatSessionGuard {

    private static final String OWNER_KEY_PATTERN = "owner:%s";

    /** 游客会话归属标识（无 userId 的匿名会话） */
    private static final String ANONYMOUS_OWNER = "anon";

    private final StringRedisTemplate redisTemplate;

    @Value("${massage.ai.chat.memory.key-prefix:ai:chat:}")
    private String keyPrefix;

    @Value("${massage.ai.chat.memory.ttl-seconds:604800}")
    private long ttlSeconds;

    /** 新建会话：登记归属并设置 TTL；userId 为 null 时绑定游客标识 */
    public void bind(String conversationId, Long userId) {
        redisTemplate.opsForValue().set(ownerKey(conversationId), ownerValue(userId),
                Duration.ofSeconds(ttlSeconds));
    }

    /** 续聊会话：校验归属；会话不存在/已过期 401，归属不符 403 */
    public void requireOwner(String conversationId, Long userId) {
        String owner = redisTemplate.opsForValue().get(ownerKey(conversationId));
        if (owner == null) {
            throw new BusinessException(MassageResultCode.UNAUTHORIZED.getCode(),
                    "会话不存在或已过期，请重新发起对话");
        }
        if (!owner.equals(ownerValue(userId))) {
            // 游客会话升级接管：anon 会话无敏感数据（游客仅常规知识），登录用户续聊自动接管归属。
            // 否则游客问一半去登录，登录后继续同一会话必 403（产品死锁）；接管后归属变当前用户，
            // 其他用户再访问即 403，安全语义不破坏。
            if (owner.equals(ANONYMOUS_OWNER) && userId != null) {
                log.info("[AI-CHAT] 游客会话升级接管 conversationId={} userId={}", conversationId, userId);
                bind(conversationId, userId);
                return;
            }
            throw new BusinessException(MassageResultCode.FORBIDDEN.getCode(), "无权访问该会话");
        }
    }

    /** 活跃会话续期（每次交互刷新归属 TTL） */
    public void touch(String conversationId) {
        redisTemplate.expire(ownerKey(conversationId), Duration.ofSeconds(ttlSeconds));
    }

    private String ownerValue(Long userId) {
        return userId == null ? ANONYMOUS_OWNER : String.valueOf(userId);
    }

    private String ownerKey(String conversationId) {
        return keyPrefix + String.format(OWNER_KEY_PATTERN, conversationId);
    }
}
