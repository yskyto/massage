package com.massage.ai.service.chat;

import com.massage.ai.config.ChatReliabilityProperties;
import com.massage.ai.telemetry.ChatTrace;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * 模型兜底链（从 ChatService 拆出，单一职责）：
 * 主模型 → 备用模型 → 规则兜底回复。两段调用均为只读工具链，重放安全。
 * 每段调用写入 ChatTrace.Stage（模型/耗时/token/finish 原因/是否成功），来源标记 PRIMARY/FALLBACK/RULE。
 * <p>纯函数工具（responseText/fromUsage/truncate）静态化，供流式编排与 SSE 事件转换复用。</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ModelFallbackChain {

    /** 规则兜底回复：主备模型均不可用时返回。必须给出可执行替代路径（重试/留言/人工热线），避免用户感觉被敷衍。 */
    public static final String RULE_FALLBACK_REPLY =
            "抱歉，智能客服暂时繁忙（系统正忙）。您可以稍后再试；" +
            "或到“我的-帮助与反馈”留言，我们会尽快处理；紧急事项可直接致电客服热线转人工。";

    private static final int MAX_ERROR_LEN = 500;

    private final ChatClient chatClient;
    private final ChatReliabilityProperties reliability;

    /** 主模型名（配置来源 spring.ai.openai.chat.model；Trace 中优先取响应实际模型名） */
    @Value("${spring.ai.openai.chat.model:qwen-plus}")
    private String primaryModelName;

    /**
     * 同步兜底链（主 → 备 → 规则）：返回最终回复文本，来源写入 trace.replySource。
     *
     * @param toolCtx 工具上下文（由 PromptContextAssembler 组装后传入，保持本类只依赖模型调用）
     */
    public String callWithFallback(String conversationId, List<Message> context, String message,
                                   Map<String, Object> toolCtx, ChatTrace trace) {
        long t0 = System.currentTimeMillis();
        try {
            ChatResponse response = chatClient.prompt()
                    .messages(context)
                    .user(message)
                    .toolContext(toolCtx)
                    .options(primaryOptions())
                    .call()
                    .chatResponse();
            String reply = responseText(response);
            if (StringUtils.hasText(reply)) {
                trace.setPrimary(stage(primaryModelName, t0, response, null, true));
                trace.setReply(reply);
                trace.setReplySource("PRIMARY");
                return reply;
            }
            trace.setPrimary(stage(primaryModelName, t0, response, null, false));
            log.warn("主模型返回空内容，切换备用模型");
        } catch (Exception e) {
            // 含 SDK 重试耗尽后的最终失败；不区分异常类型，统一切备用模型
            trace.setPrimary(stage(primaryModelName, t0, null, e, false));
            log.warn("主模型调用失败，切换备用模型: {}", e.getMessage());
        }

        if (!reliability.getFallback().isEnabled()) {
            return fallbackToRule(trace);
        }
        long t1 = System.currentTimeMillis();
        String fallbackModel = reliability.getFallback().getModel();
        try {
            ChatResponse response = chatClient.prompt()
                    .messages(context)
                    .user(message)
                    .toolContext(toolCtx)
                    .options(fallbackOptions())
                    .call()
                    .chatResponse();
            String reply = responseText(response);
            if (StringUtils.hasText(reply)) {
                trace.setFallback(stage(fallbackModel, t1, response, null, true));
                trace.setReply(reply);
                trace.setReplySource("FALLBACK");
                return reply;
            }
            trace.setFallback(stage(fallbackModel, t1, response, null, false));
            log.warn("备用模型返回空内容，进入规则兜底");
        } catch (Exception e) {
            trace.setFallback(stage(fallbackModel, t1, null, e, false));
            log.error("备用模型调用也失败，进入规则兜底回复", e);
        }
        return fallbackToRule(trace);
    }

    private String fallbackToRule(ChatTrace trace) {
        trace.setReply(RULE_FALLBACK_REPLY);
        trace.setReplySource("RULE");
        return RULE_FALLBACK_REPLY;
    }

    /** 主模型调用参数：模型名沿用默认（spring.ai.openai.chat.model），仅覆盖 SDK 重试与超时 */
    public OpenAiChatOptions.Builder primaryOptions() {
        return OpenAiChatOptions.builder()
                .maxRetries(reliability.getRetry().getMaxAttempts())
                .timeout(Duration.ofMillis(reliability.getRetry().getTimeoutMillis()));
    }

    /** 备用模型调用参数：显式切换模型 + 温度，复用同样的 SDK 重试与超时 */
    public OpenAiChatOptions.Builder fallbackOptions() {
        return OpenAiChatOptions.builder()
                .model(reliability.getFallback().getModel())
                .temperature(reliability.getFallback().getTemperature())
                .maxRetries(reliability.getRetry().getMaxAttempts())
                .timeout(Duration.ofMillis(reliability.getRetry().getTimeoutMillis()));
    }

    /** 主模型标签（Trace/日志用；主模型名由 spring.ai.openai.chat.model 注入，builder 未显式设置 model） */
    public String primaryModelLabel() {
        return primaryModelName;
    }

    /** 流式调用（主/备共用）：组装 prompt → stream → ChatResponse 流，返回给编排层处理事件 */
    public Flux<ChatResponse> stream(List<Message> context, String message, Map<String, Object> toolCtx,
                                     OpenAiChatOptions.Builder options) {
        return chatClient.prompt()
                .messages(context)
                .user(message)
                .toolContext(toolCtx)
                .options(options)
                .stream()
                .chatResponse();
    }

    /** 提取回复文本（结果为空 / 结构异常时返回 null） */
    public static String responseText(ChatResponse response) {
        Generation generation = response.getResult();
        if (generation == null || generation.getOutput() == null) {
            return null;
        }
        return generation.getOutput().getText();
    }

    /** ChatTrace 用量转换（账单/事件共用） */
    public static ChatTrace.Usage fromUsage(org.springframework.ai.chat.metadata.Usage usage) {
        ChatTrace.Usage u = new ChatTrace.Usage();
        u.setPromptTokens(usage.getPromptTokens());
        u.setCompletionTokens(usage.getCompletionTokens());
        u.setTotalTokens(usage.getTotalTokens());
        return u;
    }

    /** 组装单模型调用阶段数据（异常时为 error 记录）；模型名优先取响应实际值 */
    private ChatTrace.Stage stage(String modelLabel, long startMillis, ChatResponse response,
                                  Exception error, boolean ok) {
        ChatTrace.Stage s = new ChatTrace.Stage();
        s.setModel(modelLabel);
        s.setOk(ok);
        s.setMs(System.currentTimeMillis() - startMillis);
        if (response != null) {
            ChatResponseMetadata metadata = response.getMetadata();
            if (metadata != null) {
                if (StringUtils.hasText(metadata.getModel())) {
                    s.setModel(metadata.getModel());
                }
                if (metadata.getUsage() != null) {
                    s.setUsage(fromUsage(metadata.getUsage()));
                }
            }
            Generation generation = response.getResult();
            if (generation != null && generation.getMetadata() != null) {
                s.setFinishReason(generation.getMetadata().getFinishReason());
            }
            s.setHasToolCalls(response.hasToolCalls());
            String text = responseText(response);
            s.setReplyLen(text == null ? 0 : text.length());
        }
        if (error != null) {
            s.setError(truncate(error.getMessage()));
        }
        return s;
    }

    /** 错误信息截断（防长异常刷爆日志/账单） */
    public static String truncate(String msg) {
        if (msg == null) {
            return null;
        }
        return msg.length() > MAX_ERROR_LEN ? msg.substring(0, MAX_ERROR_LEN) : msg;
    }
}
