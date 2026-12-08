package com.massage.ai.context;

import com.massage.ai.config.ChatContextProperties;
import com.massage.ai.state.DialogueState;
import com.massage.ai.state.DialogueStateManager;
import com.massage.ai.tokenizer.ChatTokenCountEstimator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 上下文组装管理器（治理"历史全塞导致超长/准确率低"）：
 * <ol>
 *   <li><b>状态前置</b>：会话状态 JSON（订单/意图/金额等）放 prompt 最前——模型对开头注意力最强，
 *       对抗 lost-in-the-middle（Liu et al. 2023：中间位置上下文召回率显著下降）</li>
 *   <li><b>摘要替换</b>：历史超预算时，最老部分替换为滚动摘要（保留语义、丢弃噪音）</li>
 *   <li><b>token 预算裁剪</b>：从最老逐条裁剪，保证永不超窗口且每 token 都是"相关且精炼"的</li>
 * </ol>
 * 选型：评估过 Spring AI 内置 LastMaxTokenSizeContentPurger——其 purgeExcess 仅按 MediaContent
 * 移除最早消息、不感知摘要/状态注入，故在此统一承载预算/摘要/状态；估算器按 qwen 中英特征实现
 * （JTokkit 按 GPT 词表，对百炼模型偏差更大）。
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ChatContextManager {

    private final ChatContextProperties props;
    private final ChatTokenCountEstimator tokenCounter;
    private final StringRedisTemplate redisTemplate;
    private final DialogueStateManager dialogueStateManager;

    /** 会话记忆 key 前缀（与 ChatSessionGuard/RedisChatMemoryRepository 同一来源） */
    @Value("${massage.ai.chat.memory.key-prefix:ai:chat:}")
    private String keyPrefix;

    /** 会话记忆 TTL（秒，与 ChatSessionGuard 同一来源） */
    @Value("${massage.ai.chat.memory.ttl-seconds:604800}")
    private long ttlSeconds;

    /**
     * 组装模型上下文（不含当前 user 消息，调用方以 .user(message) 追加）：
     * 返回 [可选状态 SystemMessage, 摘要/裁剪后的历史...]
     */
    public List<Message> build(String conversationId, List<Message> history) {
        List<Message> ctx = new ArrayList<>();
        appendDialogueState(ctx, conversationId);
        appendState(ctx, conversationId);
        ctx.addAll(applySummary(conversationId, history));
        return ctx;
    }

    /** P1-4 对话状态机行为约束（NORMAL 不注入，省 token；置于最前保证被遵循） */
    private void appendDialogueState(List<Message> ctx, String conversationId) {
        DialogueState state = dialogueStateManager.read(conversationId);
        String rule = state.promptRule();
        if (rule != null) {
            ctx.add(new SystemMessage(rule));
        }
    }

    /** 状态前置：会话状态 JSON 放最前（若存在且未过期） */
    private void appendState(List<Message> ctx, String conversationId) {
        String state = redisTemplate.opsForValue().get(stateKey(conversationId));
        if (StringUtils.hasText(state)) {
            ctx.add(new SystemMessage(
                    "【用户会话状态】" + state
                    + "（仅作上下文参考；金额、状态、时间一律以工具实时返回的数据为准）"));
        }
    }

    /**
     * 摘要替换 + 预算裁剪：
     * 历史未超预算 → 原样返回；超预算且有滚动摘要 → 最老部分替换为摘要；最后从最老裁剪到预算内。
     */
    private List<Message> applySummary(String conversationId, List<Message> history) {
        List<Message> source = history;
        int totalTokens = sumTokens(history);
        if (props.isSummaryEnabled() && totalTokens > props.getMaxTokens()) {
            String summary = redisTemplate.opsForValue().get(summaryKey(conversationId));
            if (StringUtils.hasText(summary)) {
                List<Message> withSummary = new ArrayList<>();
                withSummary.add(new SystemMessage("【历史会话摘要】" + summary));
                // 摘要后从最新往回补历史，直到剩余预算
                int budgetLeft = props.getMaxTokens() - tokenCounter.estimate(summary);
                for (int i = history.size() - 1; i >= 0 && budgetLeft > 0; i--) {
                    int t = tokenCounter.estimate(history.get(i).getText());
                    withSummary.add(0, history.get(i));
                    budgetLeft -= t;
                }
                source = withSummary;
            }
        }
        return trimToBudget(source);
    }

    /** 从最老逐条裁剪到预算内（保留最近的） */
    private List<Message> trimToBudget(List<Message> messages) {
        int budget = props.getMaxTokens();
        int used = 0;
        List<Message> out = new ArrayList<>(messages.size());
        for (int i = messages.size() - 1; i >= 0; i--) {
            int t = tokenCounter.estimate(messages.get(i).getText());
            if (used + t > budget) {
                break;
            }
            out.add(0, messages.get(i));
            used += t;
        }
        return out;
    }

    private int sumTokens(List<Message> messages) {
        int total = 0;
        for (Message m : messages) {
            total += tokenCounter.estimate(m.getText());
        }
        return total;
    }

    private String stateKey(String conversationId) {
        return keyPrefix + "state:" + conversationId;
    }

    private String summaryKey(String conversationId) {
        return keyPrefix + "summary:" + conversationId;
    }

    /** 状态/摘要 TTL（与会话记忆一致） */
    public Duration ttl() {
        return Duration.ofSeconds(ttlSeconds);
    }

    public ChatContextProperties props() {
        return props;
    }
}
