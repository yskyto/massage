package com.massage.ai.service.extract;

import com.massage.ai.config.ChatContextProperties;
import com.massage.ai.config.ExtractProperties;
import com.massage.ai.service.reliability.ChatConcurrencyGuard;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 会话状态抽取（异步旁路，问题 3"长上下文准确率低"的结构化解法）：
 * 对话结束后用抽取模型（qwen-flash，低成本，参数见 massage.ai.chat.extract）抽取会话状态 JSON
 * （意图/订单/技师/券/金额/是否退款中），存 Redis（prefix+state:{conv}），
 * 下次对话由 ChatContextManager 前置注入 prompt 开头。
 * <ul>
 *   <li>低优先级：tryAcquireNow 拿不到并发许可直接放弃（高峰不抢主链路）</li>
 *   <li>失败降级：抽取失败/超时仅记日志，不注入状态，不影响主链路</li>
 *   <li>硬事实兜底：注入时声明"以工具实时返回为准"，状态仅作上下文参考</li>
 * </ul>
 * 并发闸门 / 客户端调用 / Redis 存储骨架继承 AsyncExtractor（与其他抽取器共用一套模式）。
 */
@Service
@Slf4j
public class ChatStateExtractor extends AsyncExtractor {

    private static final String STATE_PROMPT =
            "你是客服会话状态抽取器。从用户与客服的对话中抽取结构化状态，只输出一个 JSON 对象，不要输出任何其他文字：\n"
            + "{\"intent\":\"用户当前意图\",\"orderNo\":\"涉及订单号或null\",\"serviceItem\":\"涉及服务项目或null\","
            + "\"technician\":\"涉及技师或null\",\"coupon\":\"涉及优惠券信息或null\",\"refunding\":true或false,"
            + "\"amount\":\"涉及金额数字或null\",\"topic\":\"一句话概括本段对话主题\"}\n"
            + "对话中不存在的实体填 null / false。禁止编造对话中不存在的任何信息。";

    /** 抽取专用客户端（无工具注册，防误调业务工具把错误标记当状态存储） */
    private final ChatClient chatClient;
    private final ChatContextProperties ctxProps;

    public ChatStateExtractor(ChatConcurrencyGuard concurrencyGuard, StringRedisTemplate redisTemplate,
                              ExtractProperties extractProps,
                              @Qualifier("extractChatClient") ChatClient chatClient,
                              ChatContextProperties ctxProps) {
        super(concurrencyGuard, redisTemplate, extractProps);
        this.chatClient = chatClient;
        this.ctxProps = ctxProps;
    }

    /** 异步抽取并存储会话状态（对话结束后调用；低优先级，失败静默降级） */
    @Async("chatPersistenceExecutor")
    public void extract(String conversationId, String userMessage, String assistantReply) {
        if (!ctxProps.isStateExtractionEnabled()) {
            return;
        }
        if (!tryAcquire()) {
            return;
        }
        try {
            String state = callExtract(chatClient, STATE_PROMPT,
                    "用户：" + userMessage + "\n客服：" + (assistantReply == null ? "" : assistantReply),
                    extractOptions(super.extractPropsTemperature(), super.extractPropsTimeout()));
            if (StringUtils.hasText(state)) {
                store(key("state", conversationId), state.trim());
                log.debug("会话状态抽取完成 conversationId={}", conversationId);
            }
        } finally {
            release();
        }
    }

    @Override
    protected String taskName() {
        return "会话状态抽取";
    }
}
