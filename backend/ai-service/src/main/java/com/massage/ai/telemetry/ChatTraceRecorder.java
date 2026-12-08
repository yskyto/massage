package com.massage.ai.telemetry;

import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 客服 Trace 落库（评估数据地基，生产可用）：
 * <ul>
 *   <li>结构化日志：每行一条 JSON（CHAT_TRACE），供 ELK/Loki 等采集做 P95/P99、429率、降级率等聚合</li>
 *   <li>Redis 近期队列：ai:chat:trace:{conversationId}（TTL 与会话记忆一致，最多保留最近 100 条），
 *       供离线逐会话复核（幻觉 / 关键事实 / 转人工恰当性抽检）</li>
 *   <li>埋点失败绝不影响主链路：任何异常仅记日志</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ChatTraceRecorder {

    private static final String TRACE_KEY_PATTERN = "trace:%s";
    private static final long MAX_TRACES_PER_CONVERSATION = 100;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${massage.ai.chat.memory.key-prefix:ai:chat:}")
    private String keyPrefix;

    @Value("${massage.ai.chat.memory.ttl-seconds:604800}")
    private long ttlSeconds;

    public void record(ChatTrace trace) {
        try {
            String json = objectMapper.writeValueAsString(trace);
            // 结构化日志行（JSON），采集端按 conversationId / replySource / 时间聚合
            log.info("CHAT_TRACE {}", json);

            // Redis 近期队列：同一会话内可回溯最近 100 次交互
            String key = keyPrefix + String.format(TRACE_KEY_PATTERN, trace.getConversationId());
            redisTemplate.opsForList().leftPush(key, json);
            redisTemplate.expire(key, Duration.ofSeconds(ttlSeconds));
            redisTemplate.opsForList().trim(key, 0, MAX_TRACES_PER_CONVERSATION - 1);
        } catch (Exception e) {
            log.error("客服 Trace 记录失败（不影响主链路）", e);
        }
    }
}
