package com.massage.ai.controller.chat;

import com.massage.ai.auth.AiSessionResolver;
import com.massage.ai.service.chat.ChatService;
import com.massage.ai.vo.ChatReplyVO;
import com.massage.ai.vo.ChatRequest;
import com.massage.ai.vo.ChatStreamEvent;
import com.massage.common.result.MassageResult;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;

/**
 * C 端客服对话入口（网关 /api/ai-service/ai/chat）。
 * 游客模式：对话接口匿名可访问（网关已放行白名单），未登录 userId=null 照常对话；
 * 携带 token 时此处第二层会话校验（无效 401）；涉及个人数据的工具在工具层引导登录。
 * <ul>
 *   <li>POST /ai/chat：同步接口（兼容保留；测试/内部调用）</li>
 *   <li>POST /ai/chat/stream：SSE 流式接口（新前端主入口，协议见 README）</li>
 * </ul>
 */
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
@Slf4j
public class AiChatController {

    /** SSE 流超时（毫秒）：LLM 慢 + 工具调用链，放宽到 120s；到时自动收尾（释放并发许可） */
    private static final long SSE_TIMEOUT_MS = 120_000;

    private final ChatService chatService;
    private final AiSessionResolver sessionResolver;

    /** 客服对话（conversationId 为空新建会话；续聊携带上次返回的 conversationId；游客 userId=null） */
    @PostMapping("/chat")
    public MassageResult<ChatReplyVO> chat(@Valid @RequestBody ChatRequest req,
                                           @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.optionalUserId(auth);
        return MassageResult.success(chatService.chat(userId, req));
    }

    /**
     * SSE 流式客服对话：事件协议
     * <pre>
     * event: delta  data: {"type":"delta","content":"增量文本","conversationId":"..."}
     * event: done   data: {"type":"done","conversationId":"...","replySource":"PRIMARY","totalTokens":..}
     * event: error  data: {"type":"error","content":"兜底/错误消息","conversationId":"..."}
     * </pre>
     * 401/403/429 等前置错误在建立流之前以普通 JSON 返回（非 SSE），前端按 HTTP 状态处理。
     */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@Valid @RequestBody ChatRequest req,
                                 @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.optionalUserId(auth);

        // 流式管线在订阅前完成会话校验/并发闸门（429 直接抛给全局异常处理器 → JSON）
        Flux<ChatStreamEvent> flux = chatService.streamChat(userId, req);

        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        Disposable subscription = flux.subscribe(
                ev -> safeSend(emitter, ev),
                err -> {
                    // service 侧已消化模型级异常；此处仅兜意外终端错误
                    log.warn("客服流式订阅异常终止: {}", err.getMessage());
                    try {
                        emitter.send(SseEmitter.event().name("error").data(errEvent(err.getMessage())));
                    } catch (Exception ignore) {
                        // 客户端已断开等
                    }
                    safeComplete(emitter);
                },
                emitter::complete
        );

        emitter.onCompletion(() -> subscription.dispose());
        emitter.onTimeout(() -> {
            log.warn("客服 SSE 超时，强制收尾");
            safeComplete(emitter);
        });
        emitter.onError(e -> {
            log.warn("客服 SSE 连接错误: {}", e.getMessage());
            safeComplete(emitter);
        });
        return emitter;
    }

    private void safeSend(SseEmitter emitter, ChatStreamEvent ev) {
        try {
            emitter.send(SseEmitter.event()
                    .name(ev.getType())
                    .data(ev, MediaType.APPLICATION_JSON));
        } catch (Exception e) {
            // 客户端断开/已 complete：flux 侧由 doFinally 负责收尾（释放许可 + 落 Trace）
            log.debug("SSE 发送中断（客户端可能已断开）: {}", e.getMessage());
        }
    }

    private void safeComplete(SseEmitter emitter) {
        try {
            emitter.complete();
        } catch (Exception ignore) {
            // 重复 complete 或已关闭
        }
    }

    private ChatStreamEvent errEvent(String message) {
        ChatStreamEvent ev = new ChatStreamEvent();
        ev.setType("error");
        ev.setContent(message == null ? "系统繁忙，请稍后再试" : message);
        return ev;
    }
}
