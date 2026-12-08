package com.massage.ai.state;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;

/**
 * 对话状态机管理器（P1-4）：
 * <ul>
 *   <li>transition：每条用户消息到达时判定（关键词规则，不依赖 LLM），
 *       转换单调递增——NORMAL → COMPLAINT / HANDOFF_READY，ESCALATED 为终态</li>
 *   <li>markEscalated：escalateToHuman 工具被调用时写 ESCALATED（工具触发=铁证，同步/流式都可靠）</li>
 *   <li>read：供 ChatContextManager 注入行为约束 SystemMessage</li>
 * </ul>
 * 存储：Redis 独立键 ai:chat:dial-state:{conversationId}（与业务状态 ai:chat:state: 分离，
 * 职责不同：state=LLM 抽取的业务事实，dial-state=规则驱动的对话状态机），TTL 与会话一致。
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DialogueStateManager {

    private final DialogueStateProperties props;
    private final StringRedisTemplate redisTemplate;

    @Value("${massage.ai.chat.memory.key-prefix:ai:chat:}")
    private String keyPrefix;

    @Value("${massage.ai.chat.memory.ttl-seconds:604800}")
    private long ttlSeconds;

    /**
     * 消息到达时判定并推进状态；返回新状态（本次回复将携带对应行为约束）。
     * 规则优先级：ESCALATED 终态不改变 → 转人工词（HANDOFF_READY）→ 投诉词（COMPLAINT）→ 保持。
     */
    public DialogueState transition(String conversationId, String message) {
        if (!props.isEnabled()) {
            return read(conversationId);
        }
        DialogueState old = read(conversationId);
        if (old == DialogueState.ESCALATED) {
            return old;
        }
        DialogueState next = old;
        if (containsAny(message, props.getTransferWords())) {
            next = DialogueState.HANDOFF_READY;
        } else if (containsAny(message, props.getComplaintWords())) {
            next = DialogueState.COMPLAINT;
        }
        if (next != old) {
            write(conversationId, next);
            log.info("[AI-CHAT] 对话状态转换 conversationId={} {} → {}", conversationId, old, next);
        }
        return next;
    }

    /** escalateToHuman 工具调用后置为终态（P1-6 同时记录转人工日计数，供评测反哺聚合） */
    public void markEscalated(String conversationId) {
        write(conversationId, DialogueState.ESCALATED);
        try {
            String day = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));
            redisTemplate.opsForValue().increment(keyPrefix + "escalation-day:" + day);
            redisTemplate.expire(keyPrefix + "escalation-day:" + day, Duration.ofDays(7));
        } catch (Exception e) {
            log.warn("转人工日计数失败（不影响主流程）", e);
        }
        log.info("[AI-CHAT] 对话状态转换(工具触发) conversationId={} → ESCALATED", conversationId);
    }

    /** 读当前状态（无记录/未知值 → NORMAL） */
    public DialogueState read(String conversationId) {
        String v = redisTemplate.opsForValue().get(dialStateKey(conversationId));
        if (!StringUtils.hasText(v)) {
            return DialogueState.NORMAL;
        }
        try {
            return DialogueState.valueOf(v);
        } catch (IllegalArgumentException e) {
            return DialogueState.NORMAL;
        }
    }

    /** 最近 7 天转人工调用总数（P1-6 评测反哺数据源） */
    public long escalationCount7Days() {
        long total = 0;
        try {
            for (int i = 0; i < 7; i++) {
                String day = java.time.LocalDate.now().minusDays(i)
                        .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));
                String v = redisTemplate.opsForValue().get(keyPrefix + "escalation-day:" + day);
                if (v != null) {
                    total += Long.parseLong(v);
                }
            }
        } catch (Exception e) {
            log.warn("转人工统计读取失败（降级返回 0）", e);
        }
        return total;
    }

    private void write(String conversationId, DialogueState state) {
        redisTemplate.opsForValue().set(dialStateKey(conversationId), state.name(), ttl());
    }

    private String dialStateKey(String conversationId) {
        return keyPrefix + "dial-state:" + conversationId;
    }

    private Duration ttl() {
        return Duration.ofSeconds(ttlSeconds);
    }

    private boolean containsAny(String message, java.util.List<String> words) {
        if (message == null || words == null || words.isEmpty()) {
            return false;
        }
        for (String w : words) {
            if (w != null && message.contains(w)) {
                return true;
            }
        }
        return false;
    }
}
