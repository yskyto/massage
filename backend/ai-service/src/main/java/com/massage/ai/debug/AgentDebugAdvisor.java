package com.massage.ai.debug;

import com.massage.ai.service.chat.ChatService;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import reactor.core.publisher.Flux;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Agent 调试顾问：打印每次 LLM 调用的【完整请求】与【完整响应】结构，用于看清 LLM 数据模型。
 *
 * <ul>
 *   <li>请求：每条消息（system/user/assistant/tool 回填）以 JSON 原样逐行打印，带模型选项；
 *       统一前缀 {@code [AI-LLM-REQ]}</li>
 *   <li>响应：同步接口打印完整 ChatResponse JSON；流式接口在每个【工具调用】chunk 上打印完整
 *       结构（能看到 tool_calls 的 id/name/arguments），文本 chunk 只打摘要；
 *       统一前缀 {@code [AI-LLM-RES]}</li>
 * </ul>
 *
 * <p>配合 {@code [AI-TOOL]}（LoggingToolCallback）与 {@code [AI-CHAT]}（ChatService）
 * 可还原完整调用时序。生产环境通过 logback 将本类级别调至 WARN 一键关闭。
 */
@Slf4j
public class AgentDebugAdvisor implements CallAdvisor, StreamAdvisor {

    private final ObjectMapper mapper;

    public AgentDebugAdvisor(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public String getName() {
        return "agent-debug-advisor";
    }

    @Override
    public int getOrder() {
        return 0;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        log.info("[AI-LLM] ▶ 调用LLM(同步) | {}", summarizeRequest(request));
        logPrompt(request);
        long t0 = System.currentTimeMillis();
        ChatClientResponse response = chain.nextCall(request);
        log.info("[AI-LLM] ◀ LLM返回(同步) | {}", summarizeResponse(response.chatResponse(),
                System.currentTimeMillis() - t0));
        log.info("[AI-LLM-RES] ====== 完整响应结构 ======");
        logFull("[AI-LLM-RES]", response.chatResponse());
        return response;
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        log.info("[AI-LLM] ▶ 调用LLM(流式) | {}", summarizeRequest(request));
        logPrompt(request);
        long t0 = System.currentTimeMillis();
        return chain.nextStream(request)
                .doOnNext(resp -> {
                    ChatResponse cr = resp.chatResponse();
                    long ms = System.currentTimeMillis() - t0;
                    if (cr.hasToolCalls()) {
                        // 工具调用结构是理解 LLM 响应的关键：完整打印（id/name/arguments）
                        log.info("[AI-LLM-RES] ↻ 工具调用chunk | {}", summarizeResponse(cr, ms));
                        logFull("[AI-LLM-RES]", cr);
                    } else {
                        // 空文本 chunk 不打日志：流式下大量空帧属正常噪音
                        // （工具调用轮的增量帧 / 标点切分帧 / finish 仅末帧出现）
                        String text = cr.getResult() == null || cr.getResult().getOutput() == null
                                ? null : cr.getResult().getOutput().getText();
                        if (text != null && !text.isEmpty()) {
                            log.info("[AI-LLM] ↻ 流式chunk | {}", summarizeResponse(cr, ms));
                        }
                    }
                })
                .doOnComplete(() -> log.info("[AI-LLM] ◀ 流式结束 | 总耗时={}ms",
                        System.currentTimeMillis() - t0))
                .doOnError(err -> log.warn("[AI-LLM] ✗ 流式异常 | {}", err.getMessage()));
    }

    // ==================== 请求完整打印 ====================

    /** 逐条打印完整请求消息（每条消息一行 JSON，含 role/内容/工具回填/媒体等全部字段） */
    private void logPrompt(ChatClientRequest request) {
        Object options = request.prompt().getOptions();
        log.info("[AI-LLM-REQ] ====== 请求开始 | 模型选项: {} ======",
                options == null ? "(空)" : options.toString());
        List<Message> messages = request.prompt().getInstructions();
        if (messages == null || messages.isEmpty()) {
            log.info("[AI-LLM-REQ] (无消息)");
            return;
        }
        for (int i = 0; i < messages.size(); i++) {
            Message m = messages.get(i);
            String type = m.getMessageType() == null ? "-" : m.getMessageType().getValue();
            String json = toJson(m);
            log.info("[AI-LLM-REQ] [{}] type={} | {}", i, type, json);
        }
        log.info("[AI-LLM-REQ] ====== 请求结束（共 {} 条） ======", messages.size());
    }

    // ==================== 响应打印 ====================

    /** 摘要行：区分工具调用/文本、模型、耗时、finishReason */
    private String summarizeResponse(ChatResponse response, long ms) {
        if (response == null) {
            return "response=null";
        }
        String model = response.getMetadata() == null ? "-" : response.getMetadata().getModel();
        if (response.hasToolCalls()) {
            return String.format("类型=【工具调用请求】 模型=%s 耗时=%dms", model, ms);
        }
        Generation g = response.getResult();
        String text = g == null || g.getOutput() == null ? null : g.getOutput().getText();
        String finish = g == null || g.getMetadata() == null ? "-" : g.getMetadata().getFinishReason();
        return String.format("类型=【文本回复】 模型=%s 耗时=%dms finish=%s 文本=%s",
                model, ms, finish, text == null ? "(空)" : text);
    }

    /** 完整 JSON 打印（原样结构） */
    private void logFull(String prefix, Object obj) {
        if (obj == null) {
            log.info("{} | null", prefix);
            return;
        }
        log.info("{} | {}", prefix, toJson(obj));
    }

    private String toJson(Object obj) {
        try {
            return mapper.writeValueAsString(obj);
        } catch (JacksonException e) {
            return "(序列化失败: " + e.getMessage() + ") " + obj;
        }
    }

    /** 请求摘要：消息总数、其中工具结果回填数、末条消息类型与长度（区分"第几轮/是否工具回填轮"） */
    private String summarizeRequest(ChatClientRequest request) {
        List<Message> messages = request.prompt().getInstructions();
        if (messages == null || messages.isEmpty()) {
            return "消息数=0";
        }
        long toolFeedbacks = messages.stream().filter(m -> m instanceof ToolResponseMessage).count();
        Message last = messages.get(messages.size() - 1);
        String text = last.getText();
        int len = text == null ? 0 : text.length();
        return String.format("消息数=%d 工具回填=%d 末条类型=%s 末条长度=%d",
                messages.size(), toolFeedbacks,
                last.getMessageType() == null ? "-" : last.getMessageType().getValue(), len);
    }
}
