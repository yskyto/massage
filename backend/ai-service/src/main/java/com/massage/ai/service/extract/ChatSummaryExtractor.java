package com.massage.ai.service.extract;

import com.massage.ai.config.ChatContextProperties;
import com.massage.ai.config.ExtractProperties;
import com.massage.ai.service.reliability.ChatConcurrencyGuard;
import com.massage.ai.tokenizer.ChatTokenCountEstimator;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 会话滚动摘要（异步旁路，问题 2"历史太长"的语义压缩解法）：
 * 历史超过预算时，将最老部分交由抽取模型（qwen-flash，低成本，参数见 massage.ai.chat.extract）
 * 压缩为一段摘要，存 Redis（prefix+summary:{conv}），下次对话由 ChatContextManager 替换最老原文。
 * <ul>
 *   <li>触发条件：历史估算 token 超过预算的一半才生成（小会话不白花钱）</li>
 *   <li>低优先级：tryAcquireNow 拿不到许可放弃；失败仅记日志，降级为纯预算裁剪</li>
 *   <li>硬事实兜底：金额/时间/状态等硬事实不依赖摘要，由状态抽取兜住</li>
 * </ul>
 * 并发闸门 / 客户端调用 / Redis 存储骨架继承 AsyncExtractor（与其他抽取器共用一套模式）。
 */
@Service
@Slf4j
public class ChatSummaryExtractor extends AsyncExtractor {

    private final ChatClient chatClient;
    private final ChatContextProperties ctxProps;
    private final ChatTokenCountEstimator tokenCounter;

    public ChatSummaryExtractor(ChatConcurrencyGuard concurrencyGuard, StringRedisTemplate redisTemplate,
                                ExtractProperties extractProps,
                                @Qualifier("extractChatClient") ChatClient chatClient,
                                ChatContextProperties ctxProps, ChatTokenCountEstimator tokenCounter) {
        super(concurrencyGuard, redisTemplate, extractProps);
        this.chatClient = chatClient;
        this.ctxProps = ctxProps;
        this.tokenCounter = tokenCounter;
    }

    /** 异步生成滚动摘要（历史超预算一半才触发） */
    @Async("chatPersistenceExecutor")
    public void summarize(String conversationId, List<Message> history) {
        if (!ctxProps.isSummaryEnabled() || history == null || history.isEmpty()) {
            return;
        }
        int total = 0;
        for (Message m : history) {
            total += tokenCounter.estimate(m.getText());
        }
        if (total <= ctxProps.getMaxTokens() / 2) {
            return; // 小会话不需要摘要
        }
        if (!tryAcquire()) {
            return;
        }
        try {
            StringBuilder sb = new StringBuilder();
            for (Message m : history) {
                sb.append(m.getText()).append("\n");
            }
            String summary = callExtract(chatClient, summaryPrompt(), "对话内容：\n" + sb,
                    extractOptions(extractPropsTemperature(), extractPropsTimeout()));
            if (StringUtils.hasText(summary)) {
                store(key("summary", conversationId), summary.trim());
                log.debug("会话摘要生成完成 conversationId={} 原始={}token 摘要={}token",
                        conversationId, total, tokenCounter.estimate(summary));
            }
        } finally {
            release();
        }
    }

    /** 摘要长度上限随配置（summary-max-tokens），消灭写死的 "500" 魔法值 */
    private String summaryPrompt() {
        return "你是客服对话摘要器。将以下客服对话压缩为一段摘要，保留：用户的核心诉求、已确认的事实"
                + "（订单号/服务项目/技师/金额/时间）、已办事项、待办事项、未解决的问题。"
                + "直接输出摘要文本（中文，≤" + ctxProps.getSummaryMaxTokens() + "字），不要输出任何其他文字。";
    }

    @Override
    protected String taskName() {
        return "会话摘要生成";
    }
}
