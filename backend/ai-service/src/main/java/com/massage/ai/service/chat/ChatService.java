package com.massage.ai.service.chat;

import com.alibaba.csp.sentinel.Entry;
import com.massage.ai.config.ChatReliabilityProperties;
import com.massage.ai.service.chat.StreamEventMapper.StreamAccumulator;
import com.massage.ai.service.cost.CostBillService;
import com.massage.ai.service.reliability.ChatConcurrencyGuard;
import com.massage.ai.service.reliability.ChatSentinelGuard;
import com.massage.ai.state.DialogueStateManager;
import com.massage.ai.telemetry.ChatTrace;
import com.massage.ai.telemetry.ChatTraceRecorder;
import com.massage.ai.vo.ChatReplyVO;
import com.massage.ai.vo.ChatRequest;
import com.massage.ai.vo.ChatStreamEvent;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 客服会话服务（编排层，V1 生产版 + 评估埋点 + SSE 流式）：
 * <ol>
 *   <li>会话：conversationId 为空则新建（登记归属），否则续接历史（归属校验 + 记忆回放）——ChatSessionFlow</li>
 *   <li>并发控制：Semaphore 限制全局并发 LLM 调用，超限 429 快速失败（ChatConcurrencyGuard）；
 *       流式会话许可覆盖整个流生命周期（doFinally 释放）</li>
 *   <li>兜底链：主模型 → 备用模型 → 规则兜底回复——ModelFallbackChain（同步）/ 流式 onErrorResume 切备用</li>
 *   <li>上下文/工具上下文组装：PromptContextAssembler（画像前置 + 状态/摘要 + 渠道时区配置化）</li>
 *   <li>SSE 事件协议：StreamEventMapper（delta/error/done + 流内累加器）</li>
 * </ol>
 * 本类只做"编排"：会话流、上下文、兜底链、事件映射均为独立组件，各自可单测。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ChatService {

    private final ChatSessionFlow sessionFlow;
    private final PromptContextAssembler contextAssembler;
    private final ModelFallbackChain fallbackChain;
    private final StreamEventMapper streamEventMapper;
    private final ChatConcurrencyGuard concurrencyGuard;
    private final ChatSentinelGuard sentinelGuard;
    private final ChatReliabilityProperties reliability;
    private final ChatTraceRecorder traceRecorder;
    private final CostBillService costBillService;
    private final DialogueStateManager dialogueStateManager;

    // ==================== 同步接口（兼容保留，新前端走 streamChat） ====================

    public ChatReplyVO chat(Long userId, ChatRequest req) {
        String conversationId = sessionFlow.sessionId(userId, req);
        List<Message> history = sessionFlow.loadHistory(conversationId);
        log.info("[AI-CHAT] 会话进入(同步) conversationId={} userId={} 消息={}", conversationId, userId, req.getMessage());
        // 对话状态机：消息到达即判定推进，本次回复携带对应行为约束
        dialogueStateManager.transition(conversationId, req.getMessage());

        ChatTrace trace = new ChatTrace();
        trace.setConversationId(conversationId);
        trace.setUserId(userId);
        trace.setMsgLen(req.getMessage().length());

        long start = System.currentTimeMillis();
        // 闸门顺序：全局并发（Sentinel）→ 单机线程保护（Semaphore）；任一失败 429，先取先放
        Entry sentinelEntry = sentinelGuard.entry();
        try {
            concurrencyGuard.acquire();
        } catch (RuntimeException e) {
            sentinelGuard.exit(sentinelEntry);
            throw e;
        }
        try {
            Map<String, Object> toolCtx = contextAssembler.toolContext(userId, conversationId);
            List<Message> context = contextAssembler.context(userId, conversationId, history);
            String reply = fallbackChain.callWithFallback(conversationId, context, req.getMessage(), toolCtx, trace);
            trace.setReply(reply);
        } finally {
            concurrencyGuard.release();
            sentinelGuard.exit(sentinelEntry);
        }
        trace.setTotalMs(System.currentTimeMillis() - start);

        sessionFlow.finishRound(conversationId, userId, req.getMessage(), trace.getReply(), history);
        traceRecorder.record(trace);
        costBillService.record(trace);
        return new ChatReplyVO(conversationId, trace.getReply());
    }

    // ==================== SSE 流式接口 ====================

    /**
     * 流式对话（SSE）：返回事件流（delta / done / error）。
     * 会话归属校验与并发闸门在订阅前同步完成——401/403/429 走普通 HTTP 错误响应（JSON），
     * 而非半开的 SSE 流；模型级失败在流内处理（切换备用 / 规则兜底事件）。
     */
    public Flux<ChatStreamEvent> streamChat(Long userId, ChatRequest req) {
        String conversationId = sessionFlow.sessionId(userId, req);
        List<Message> history = sessionFlow.loadHistory(conversationId);
        log.info("[AI-CHAT] 会话进入(流式) conversationId={} userId={} 消息={}", conversationId, userId, req.getMessage());
        // 对话状态机：消息到达即判定推进，本次回复携带对应行为约束
        dialogueStateManager.transition(conversationId, req.getMessage());
        return buildStream(conversationId, userId, history, req.getMessage());
    }

    private Flux<ChatStreamEvent> buildStream(String conversationId, Long userId,
                                              List<Message> history, String message) {
        // 闸门顺序：全局并发（Sentinel）→ 单机线程保护（Semaphore）；订阅前同步完成，失败走 HTTP 错误响应
        Entry sentinelEntry = sentinelGuard.entry();
        try {
            concurrencyGuard.acquire();
        } catch (RuntimeException e) {
            sentinelGuard.exit(sentinelEntry);
            throw e;
        }

        ChatTrace trace = new ChatTrace();
        trace.setConversationId(conversationId);
        trace.setUserId(userId);
        trace.setMsgLen(message.length());

        ChatTrace.Stage primaryStage = new ChatTrace.Stage();
        primaryStage.setModel(fallbackChain.primaryModelLabel());
        ChatTrace.Stage fallbackStage = new ChatTrace.Stage();
        fallbackStage.setModel(reliability.getFallback().getModel());
        trace.setPrimary(primaryStage);
        trace.setFallback(fallbackStage);

        StreamAccumulator acc = new StreamAccumulator();
        long start = System.currentTimeMillis();
        Map<String, Object> toolCtx = contextAssembler.toolContext(userId, conversationId);
        List<Message> context = contextAssembler.context(userId, conversationId, history);

        return primaryStream(context, message, toolCtx)
                .doOnNext(chunk -> accumulate(chunk, acc, primaryStage, "PRIMARY"))
                .doOnComplete(() -> finishStage(primaryStage, start, true))
                .onErrorResume(err -> {
                    finishStage(primaryStage, start, false);
                    primaryStage.setError(ModelFallbackChain.truncate(err.getMessage()));
                    log.warn("主模型流式失败，切换备用模型: {}", err.getMessage());
                    if (!reliability.getFallback().isEnabled()) {
                        return Flux.empty();
                    }
                    long t1 = System.currentTimeMillis();
                    return fallbackStream(context, message, toolCtx)
                            .doOnNext(chunk -> accumulate(chunk, acc, fallbackStage, "FALLBACK"))
                            .doOnComplete(() -> finishStage(fallbackStage, t1, true))
                            .onErrorResume(err2 -> {
                                finishStage(fallbackStage, t1, false);
                                fallbackStage.setError(ModelFallbackChain.truncate(err2.getMessage()));
                                log.error("备用模型流式也失败，进入规则兜底", err2);
                                return Flux.empty();
                            });
                })
                // 过滤无文本 chunk（工具调用帧/空片段），再 map 成 delta 事件——
                // Reactor map 不允许返回 null，必须在 map 前过滤，否则抛 "The mapper returned a null value"
                .filter(chunk -> StringUtils.hasText(ModelFallbackChain.responseText(chunk)))
                .map(chunk -> streamEventMapper.toDeltaEvent(conversationId, chunk))
                .filter(Objects::nonNull)
                // 主备模型均失败/无内容（以上两条路径都会归零为空流）→ 补规则兜底事件
                .concatWith(Mono.defer(() -> {
                    if (!StringUtils.hasText(acc.reply.toString())) {
                        acc.ruleReply.set(ModelFallbackChain.RULE_FALLBACK_REPLY);
                        return Mono.just(streamEventMapper.errorEvent(conversationId, ModelFallbackChain.RULE_FALLBACK_REPLY));
                    }
                    return Mono.empty();
                }))
                .concatWith(Mono.fromSupplier(() -> streamEventMapper.doneEvent(conversationId, acc)))
                .doFinally(signal -> {
                    // 流终止（完成/异常/客户端断开）统一收尾：汇总 Trace、回写记忆、续期、释放并发许可
                    trace.setTotalMs(System.currentTimeMillis() - start);
                    trace.setReply(acc.reply.toString());
                    if (!StringUtils.hasText(trace.getReply())) {
                        trace.setReply(acc.ruleReply.get());
                        trace.setReplySource("RULE");
                    } else {
                        trace.setReplySource(acc.source.get());
                    }
                    trace.setPrimary(primaryStage);
                    trace.setFallback(fallbackStage);
                    traceRecorder.record(trace);
                    costBillService.record(trace);
                    if (StringUtils.hasText(trace.getReply())) {
                        sessionFlow.finishRound(conversationId, userId, message, trace.getReply(), history);
                    }
                    concurrencyGuard.release();
                    sentinelGuard.exit(sentinelEntry);
                    log.info("客服流式会话结束 conversationId={} replySource={} ms={}",
                            conversationId, trace.getReplySource(), trace.getTotalMs());
                });
    }

    private Flux<ChatResponse> primaryStream(List<Message> context, String message, Map<String, Object> toolCtx) {
        return fallbackChain.stream(context, message, toolCtx, fallbackChain.primaryOptions());
    }

    private Flux<ChatResponse> fallbackStream(List<Message> context, String message, Map<String, Object> toolCtx) {
        return fallbackChain.stream(context, message, toolCtx, fallbackChain.fallbackOptions());
    }

    /** 聚合单 chunk：增量文本入 reply 缓存、usage 取最新、工具触发标记、回复来源标记 */
    private void accumulate(ChatResponse chunk, StreamAccumulator acc,
                            ChatTrace.Stage stage, String source) {
        String text = ModelFallbackChain.responseText(chunk);
        if (StringUtils.hasText(text)) {
            acc.reply.append(text);
            acc.source.set(source);
            stage.setReplyLen(stage.getReplyLen() + text.length());
        }
        ChatResponseMetadata metadata = chunk.getMetadata();
        if (metadata != null && metadata.getUsage() != null) {
            ChatTrace.Usage usage = ModelFallbackChain.fromUsage(metadata.getUsage());
            // done 事件用 acc 共享（最后成功阶段）；账单用 stage 独立（主/备各自计费不串）
            acc.usage.set(usage);
            stage.setUsage(usage);
        }
        if (chunk.hasToolCalls()) {
            stage.setHasToolCalls(true);
            log.info("[AI-TOOL] ↻ 流式轮次模型请求工具调用（工具执行见 [AI-TOOL] 打点）");
        }
    }

    private void finishStage(ChatTrace.Stage stage, long startMillis, boolean ok) {
        stage.setOk(ok);
        stage.setMs(System.currentTimeMillis() - startMillis);
    }
}
