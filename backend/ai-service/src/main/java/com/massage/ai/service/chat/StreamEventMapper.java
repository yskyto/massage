package com.massage.ai.service.chat;

import com.massage.ai.telemetry.ChatTrace;
import com.massage.ai.vo.ChatStreamEvent;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.concurrent.atomic.AtomicReference;

/**
 * SSE 流事件映射器（从 ChatService 拆出，单一职责）：
 * ChatResponse chunk → delta / error / done 事件；流内共享累加器（回复文本/用量/来源）。
 * 纯转换，无状态；响应文本/用量转换复用 ModelFallbackChain 静态工具。
 */
@Component
public class StreamEventMapper {

    public ChatStreamEvent toDeltaEvent(String conversationId, ChatResponse chunk) {
        String text = ModelFallbackChain.responseText(chunk);
        if (!StringUtils.hasText(text)) {
            return null;
        }
        ChatStreamEvent ev = new ChatStreamEvent();
        ev.setType("delta");
        ev.setContent(text);
        ev.setConversationId(conversationId);
        return ev;
    }

    public ChatStreamEvent errorEvent(String conversationId, String content) {
        ChatStreamEvent ev = new ChatStreamEvent();
        ev.setType("error");
        ev.setContent(content);
        ev.setConversationId(conversationId);
        return ev;
    }

    public ChatStreamEvent doneEvent(String conversationId, StreamAccumulator acc) {
        ChatStreamEvent ev = new ChatStreamEvent();
        ev.setType("done");
        ev.setConversationId(conversationId);
        ev.setReplySource(acc.source.get());
        ChatTrace.Usage usage = acc.usage.get();
        if (usage != null) {
            ev.setPromptTokens(usage.getPromptTokens());
            ev.setCompletionTokens(usage.getCompletionTokens());
            ev.setTotalTokens(usage.getTotalTokens());
        }
        return ev;
    }

    /** 流内共享累加器（每订阅一份；字段供 ChatService 编排同包访问） */
    public static class StreamAccumulator {
        public final StringBuilder reply = new StringBuilder();
        public final AtomicReference<ChatTrace.Usage> usage = new AtomicReference<>();
        public final AtomicReference<String> source = new AtomicReference<>("RULE");
        public final AtomicReference<String> ruleReply = new AtomicReference<>("");
    }
}
