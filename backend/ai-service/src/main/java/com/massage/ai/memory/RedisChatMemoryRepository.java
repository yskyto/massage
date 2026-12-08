package com.massage.ai.memory;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 会话记忆 Redis 持久化仓库（生产级）。
 *
 * <p>存储设计：</p>
 * <ul>
 *   <li>消息 key：{key-prefix}msg:{conversationId} → Redis List<String>，元素为单条消息 JSON</li>
 *   <li>读写语义：{@link ChatMemoryRepository#saveAll} 为<b>全量替换</b>，用 Lua 脚本（DEL+RPUSH+EXPIRE）
 *       保证原子性，杜绝并发下"读改写"丢消息；窗口截断由上层 MessageWindowChatMemory 完成</li>
 *   <li>TTL：每次写入刷新过期时间（ttl-seconds，默认 7 天），会话空闲后自动过期</li>
 *   <li>消息序列化：自持 JSON（role + content），不依赖 Spring AI 内部类结构，跨版本稳定</li>
 * </ul>
 *
 * <p>多实例：消息存于共享 Redis，水平扩容安全；同会话并发写为最后写入生效（客服单会话单用户，
 * 可接受；如需强串行可在网关层按 conversationId 限流或引入 Redis 分布式锁）。</p>
 */
@Component
@RequiredArgsConstructor
public class RedisChatMemoryRepository implements ChatMemoryRepository {

    private static final String MSG_KEY_PATTERN = "msg:%s";
    private static final String SAVE_SCRIPT =
            "redis.call('DEL', KEYS[1])" +
            " for i = 1, #ARGV - 1 do" +
            "   redis.call('RPUSH', KEYS[1], ARGV[i])" +
            " end" +
            " if tonumber(ARGV[#ARGV]) > 0 then" +
            "   redis.call('EXPIRE', KEYS[1], tonumber(ARGV[#ARGV]))" +
            " end" +
            " return #ARGV - 1";

    /** 原子替换脚本句柄（线程安全，进程内复用） */
    private static final DefaultRedisScript<Long> SAVE_SCRIPT_HANDLE =
            new DefaultRedisScript<>(SAVE_SCRIPT, Long.class);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${massage.ai.chat.memory.key-prefix:ai:chat:}")
    private String keyPrefix;

    @Value("${massage.ai.chat.memory.ttl-seconds:604800}")
    private long ttlSeconds;

    @Override
    public List<Message> findByConversationId(String conversationId) {
        List<String> raw = redisTemplate.opsForList().range(msgKey(conversationId), 0, -1);
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<Message> messages = new ArrayList<>(raw.size());
        for (String json : raw) {
            messages.add(ChatMessageCodec.fromJson(objectMapper, json));
        }
        return messages;
    }

    @Override
    public void saveAll(String conversationId, List<Message> messages) {
        if (messages == null || messages.isEmpty()) {
            return;
        }
        List<String> payloads = new ArrayList<>(messages.size() + 1);
        for (Message message : messages) {
            payloads.add(ChatMessageCodec.toJson(objectMapper, message));
        }
        payloads.add(String.valueOf(ttlSeconds));
        redisTemplate.execute(SAVE_SCRIPT_HANDLE, List.of(msgKey(conversationId)), payloads.toArray());
    }

    @Override
    public void deleteByConversationId(String conversationId) {
        redisTemplate.delete(msgKey(conversationId));
    }

    @Override
    public List<String> findConversationIds() {
        String pattern = keyPrefix + "msg:*";
        Set<String> ids = redisTemplate.execute((RedisCallback<Set<String>>) connection -> scanMessageKeys(connection, pattern));
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        String msgKeyPrefix = keyPrefix + "msg:";
        return ids.stream()
                .map(key -> key.substring(msgKeyPrefix.length()))
                .toList();
    }

    private Set<String> scanMessageKeys(RedisConnection connection, String pattern) {
        Set<String> keys = new HashSet<>();
        try (Cursor<byte[]> cursor = connection.keyCommands().scan(
                ScanOptions.scanOptions().match(pattern).count(200).build())) {
            while (cursor.hasNext()) {
                keys.add(new String(cursor.next(), StandardCharsets.UTF_8));
            }
        }
        return keys;
    }

    private String msgKey(String conversationId) {
        return keyPrefix + String.format(MSG_KEY_PATTERN, conversationId);
    }

    /**
     * 消息编解码：仅持久化 USER / ASSISTANT / SYSTEM 三类文本消息；
     * 其余类型（如 TOOL 调用记录）直接失败拒绝静默丢弃，保证记忆回放可重建。
     */
    static final class ChatMessageCodec {

        private ChatMessageCodec() {
        }

        static String toJson(ObjectMapper mapper, Message message) {
            String role = switch (message.getMessageType()) {
                case USER -> "user";
                case ASSISTANT -> "assistant";
                case SYSTEM -> "system";
                default -> throw new IllegalArgumentException("不支持的会话消息类型: " + message.getMessageType());
            };
            ObjectNode node = mapper.createObjectNode();
            node.put("role", role);
            node.put("content", message.getText() == null ? "" : message.getText());
            try {
                return mapper.writeValueAsString(node);
            } catch (JacksonException e) {
                throw new IllegalStateException("会话消息序列化失败", e);
            }
        }

        static Message fromJson(ObjectMapper mapper, String json) {
            try {
                JsonNode node = mapper.readTree(json);
                String role = node.path("role").asText();
                String content = node.path("content").asText("");
                return switch (role) {
                    case "user" -> new UserMessage(content);
                    case "assistant" -> new AssistantMessage(content);
                    case "system" -> new SystemMessage(content);
                    default -> throw new IllegalArgumentException("不支持的会话消息角色: " + role);
                };
            } catch (JacksonException e) {
                throw new IllegalStateException("会话消息反序列化失败", e);
            }
        }
    }
}
