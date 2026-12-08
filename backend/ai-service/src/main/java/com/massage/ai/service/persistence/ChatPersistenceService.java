package com.massage.ai.service.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.ai.config.ChatPersistenceProperties;
import com.massage.ai.entity.ChatMessageEntity;
import com.massage.ai.entity.ChatSessionEntity;
import com.massage.ai.mapper.ChatMessageMapper;
import com.massage.ai.mapper.ChatSessionMapper;
import com.massage.ai.tokenizer.ChatTokenCountEstimator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 会话持久化（权威存储 MySQL，异步旁路 + 读回源）：
 * <ul>
 *   <li>幂等键：conversation_id + seq_no（唯一索引），并发/重试不产生重复消息</li>
 *   <li>会话 upsert：先查后插/改（message_count 累计，作为后续 seq_no 起点）</li>
 *   <li>读路径（P2-2 补全）：Redis 热缓存过期/重建后，从本表恢复最近窗口（readRecentMessages）
 *       与分页查询历史（pageMessages），MySQL 由"只写归档"升级为"权威回源 + 可查询"</li>
 *   <li>失败仅记日志 + 走 Trace 离线补；绝不影响对话主链路</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ChatPersistenceService {

    private final ChatPersistenceProperties properties;
    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final ChatTokenCountEstimator tokenCounter;

    /** 是否启用持久化（未建库/未配置时调用方应跳过） */
    public boolean isEnabled() {
        return properties.isEnabled();
    }

    /**
     * 异步落库：本次对话新增消息（通常为 user + assistant 两条）。
     *
     * @param conversationId 会话ID
     * @param userId         用户ID
     * @param messages       本次新增消息（按对话顺序）
     */
    @Async("chatPersistenceExecutor")
    public void persist(String conversationId, Long userId, List<Message> messages) {
        if (!isEnabled() || messages == null || messages.isEmpty()) {
            return;
        }
        try {
            // seq 起点 = 本次落库前已写入的消息数（必须先读再 upsert，否则累加后起点会跳过本次区间）
            int startSeq = currentMessageCount(conversationId);
            upsertSession(conversationId, userId, messages.size());
            for (int i = 0; i < messages.size(); i++) {
                Message msg = messages.get(i);
                ChatMessageEntity entity = new ChatMessageEntity();
                entity.setConversationId(conversationId);
                entity.setSeqNo(startSeq + i + 1);
                entity.setRole(roleOf(msg));
                entity.setContent(msg.getText() == null ? "" : msg.getText());
                entity.setTokenCount(tokenCounter.estimate(msg.getText()));
                entity.setCreatedAt(LocalDateTime.now());
                try {
                    messageMapper.insert(entity);
                } catch (DuplicateKeyException e) {
                    // 幂等键冲突：并发落库/重试已写入，忽略
                    log.debug("会话消息重复写入已忽略 conversationId={} seq={}", conversationId, entity.getSeqNo());
                }
            }
            log.debug("客服会话异步落库完成 conversationId={} 新增消息={}条", conversationId, messages.size());
        } catch (Exception e) {
            log.error("客服会话落库失败 conversationId={}（后续可离线补）", conversationId, e);
        }
    }

    private void upsertSession(String conversationId, Long userId, int addedCount) {
        ChatSessionEntity session = sessionMapper.selectOne(new LambdaQueryWrapper<ChatSessionEntity>()
                .eq(ChatSessionEntity::getConversationId, conversationId));
        if (session == null) {
            ChatSessionEntity entity = new ChatSessionEntity();
            entity.setConversationId(conversationId);
            entity.setUserId(userId);
            entity.setStatus(0);
            entity.setMessageCount(addedCount);
            entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            try {
                sessionMapper.insert(entity);
            } catch (DuplicateKeyException e) {
                // 并发首写：另一路已建会话，仅累加计数
                incrementMessageCount(conversationId, addedCount);
            }
        } else {
            session.setMessageCount(session.getMessageCount() + addedCount);
            session.setUpdatedAt(LocalDateTime.now());
            sessionMapper.updateById(session);
        }
    }

    private int currentMessageCount(String conversationId) {
        ChatSessionEntity session = sessionMapper.selectOne(new LambdaQueryWrapper<ChatSessionEntity>()
                .eq(ChatSessionEntity::getConversationId, conversationId));
        return session == null || session.getMessageCount() == null ? 0 : session.getMessageCount();
    }

    private void incrementMessageCount(String conversationId, int delta) {
        ChatSessionEntity session = sessionMapper.selectOne(new LambdaQueryWrapper<ChatSessionEntity>()
                .eq(ChatSessionEntity::getConversationId, conversationId));
        if (session != null) {
            session.setMessageCount(session.getMessageCount() + delta);
            session.setUpdatedAt(LocalDateTime.now());
            sessionMapper.updateById(session);
        }
    }

    private String roleOf(Message msg) {
        return switch (msg.getMessageType()) {
            case USER -> "user";
            case ASSISTANT -> "assistant";
            case SYSTEM -> "system";
            default -> "assistant";
        };
    }

    // ==================== 读路径（P2-2 补全：恢复 + 查询） ====================

    /**
     * 恢复最近 N 条消息（正序），供 Redis 热缓存过期/重建后回填窗口。
     * 只回放 user / assistant（system 提示词不落库、不恢复——它是运行时装配，不是对话历史）。
     *
     * @param limit 最多条数（与 MessageWindowChatMemory 窗口大小对齐）
     */
    public List<Message> readRecentMessages(String conversationId, int limit) {
        if (!isEnabled() || conversationId == null || limit <= 0) {
            return List.of();
        }
        List<ChatMessageEntity> rows = messageMapper.selectList(new LambdaQueryWrapper<ChatMessageEntity>()
                .eq(ChatMessageEntity::getConversationId, conversationId)
                .orderByDesc(ChatMessageEntity::getSeqNo)
                .last("LIMIT " + Math.min(limit, 200)));
        Collections.reverse(rows);
        List<Message> messages = new ArrayList<>(rows.size());
        for (ChatMessageEntity row : rows) {
            Message msg = toMessage(row);
            if (msg != null) {
                messages.add(msg);
            }
        }
        return messages;
    }

    /** 分页查询会话消息（正序，按 seq_no），返回 (total, 消息行)；查询端点/运营审计用 */
    public PageResult pageMessages(String conversationId, int page, int size) {
        if (!isEnabled() || conversationId == null) {
            return new PageResult(0, List.of());
        }
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        long total = messageMapper.selectCount(new LambdaQueryWrapper<ChatMessageEntity>()
                .eq(ChatMessageEntity::getConversationId, conversationId));
        int offset = (safePage - 1) * safeSize;
        List<ChatMessageEntity> rows = messageMapper.selectList(new LambdaQueryWrapper<ChatMessageEntity>()
                .eq(ChatMessageEntity::getConversationId, conversationId)
                .orderByAsc(ChatMessageEntity::getSeqNo)
                .last("LIMIT " + offset + "," + safeSize));
        return new PageResult(total, rows);
    }

    /** 会话元信息（按业务主键 conversationId） */
    public ChatSessionEntity findSession(String conversationId) {
        if (conversationId == null) {
            return null;
        }
        return sessionMapper.selectOne(new LambdaQueryWrapper<ChatSessionEntity>()
                .eq(ChatSessionEntity::getConversationId, conversationId));
    }

    /** 消息行 → Spring AI Message；未知角色返回 null（跳过） */
    private Message toMessage(ChatMessageEntity row) {
        if (row.getContent() == null) {
            row.setContent("");
        }
        return switch (row.getRole() == null ? "" : row.getRole()) {
            case "user" -> new UserMessage(row.getContent());
            case "assistant" -> new AssistantMessage(row.getContent());
            default -> null;
        };
    }

    /** 分页结果 VO */
    @lombok.Data
    public static class PageResult {
        private final long total;
        private final List<ChatMessageEntity> messages;

        public PageResult(long total, List<ChatMessageEntity> messages) {
            this.total = total;
            this.messages = messages;
        }
    }
}
