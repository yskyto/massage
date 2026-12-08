package com.massage.ai.service.chat;

import com.massage.ai.auth.ChatSessionGuard;
import com.massage.ai.config.ChatContextProperties;
import com.massage.ai.service.extract.ChatProfileExtractor;
import com.massage.ai.service.extract.ChatStateExtractor;
import com.massage.ai.service.extract.ChatSummaryExtractor;
import com.massage.ai.service.persistence.ChatPersistenceService;
import com.massage.ai.vo.ChatRequest;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 会话生命周期流（从 ChatService 拆出，单一职责）：
 * <ul>
 *   <li>归属绑定/校验（新建 bind / 续聊 requireOwner，防越权）</li>
 *   <li>历史两级回源（Redis 热缓存 → MySQL 权威归档重建 + 回填）</li>
 *   <li>单轮收尾编排（记忆回写 + 归属续期 + 异步旁路持久化/状态/摘要/画像）——同步与流式共用，消除双份收尾</li>
 * </ul>
 * 窗口大小单一来源 ChatContextProperties.windowSize（与 ChatMemory 截断条数一致，避免魔法值双源）。
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ChatSessionFlow {

    private final ChatSessionGuard chatSessionGuard;
    private final ChatMemory chatMemory;
    private final ChatPersistenceService persistenceService;
    private final ChatStateExtractor stateExtractor;
    private final ChatSummaryExtractor summaryExtractor;
    private final ChatProfileExtractor profileExtractor;
    private final ChatContextProperties contextProps;

    /** 会话归属：新建 bind / 续聊 requireOwner，返回 conversationId */
    public String sessionId(Long userId, ChatRequest req) {
        String conversationId = req.getConversationId();
        boolean isNewConversation = !StringUtils.hasText(conversationId);
        if (isNewConversation) {
            conversationId = UUID.randomUUID().toString().replace("-", "");
            chatSessionGuard.bind(conversationId, userId);
        } else {
            // 会话归属校验：防他人凭 conversationId 续读历史（401 已过期 / 403 非本人）
            conversationId = conversationId.trim();
            chatSessionGuard.requireOwner(conversationId, userId);
        }
        return conversationId;
    }

    /**
     * 会话历史装载（Redis 热缓存 → MySQL 权威回源两级）：
     * 优先读 Redis 窗口；为空时（Redis 过期 / 实例重启 / 首次回源）从 MySQL 归档重建最近窗口
     * 并回填 Redis，实现"Redis 丢了对话上下文不丢"。新会话两处皆空 → 返回空列表。
     */
    public List<Message> loadHistory(String conversationId) {
        List<Message> history = chatMemory.get(conversationId);
        if (!history.isEmpty()) {
            return history;
        }
        try {
            List<Message> recovered = persistenceService.readRecentMessages(conversationId, contextProps.getWindowSize());
            if (!recovered.isEmpty()) {
                log.info("[AI-CHAT] Redis 窗口为空，从 MySQL 权威归档恢复 conversationId={} 消息={}条",
                        conversationId, recovered.size());
                // 回填窗口：MessageWindowChatMemory 会截断到 maxMessages（与 windowSize 对齐）
                chatMemory.add(conversationId, recovered);
                return recovered;
            }
        } catch (Exception e) {
            // 恢复失败降级为空历史（新会话语义），不阻塞对话
            log.warn("MySQL 会话历史恢复失败（降级为空历史）conversationId={}", conversationId, e);
        }
        return history;
    }

    /**
     * 单轮收尾（同步/流式共用）：记忆回写 + 归属续期 + 异步旁路（持久化/状态/摘要/画像）。
     * 旁路全部异步化且失败降级，绝不影响主链路。
     */
    public void finishRound(String conversationId, Long userId, String message, String reply,
                            List<Message> history) {
        List<Message> pair = List.of(new UserMessage(message), new AssistantMessage(reply));
        chatMemory.add(conversationId, pair);
        chatSessionGuard.touch(conversationId);
        // 持久化/状态/摘要/画像：异步旁路，失败不影响主链路
        persistenceService.persist(conversationId, userId, pair);
        stateExtractor.extract(conversationId, message, reply);
        summaryExtractor.summarize(conversationId, history);
        profileExtractor.extract(userId, message, reply);
    }
}
