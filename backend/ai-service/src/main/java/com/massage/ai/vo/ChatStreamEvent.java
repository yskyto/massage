package com.massage.ai.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 客服流式事件（SSE 协议载荷）：
 * <ul>
 *   <li>type=delta：增量文本（前端追加到气泡）</li>
 *   <li>type=done：流结束，携带 conversationId / 最终回复来源 / token 用量</li>
 *   <li>type=error：兜底或错误消息（主备模型均不可用 / 流中途异常）</li>
 * </ul>
 * 传输：controller 用 SseEmitter.event().name(type).data(该对象) 序列化为 JSON。
 */
@Data
public class ChatStreamEvent implements Serializable {

    /** delta / done / error */
    private String type;

    /** delta=增量文本；error=兜底/错误消息；done=空 */
    private String content;

    private String conversationId;

    /** done 时：PRIMARY / FALLBACK / RULE */
    private String replySource;

    private Integer promptTokens;
    private Integer completionTokens;
    private Integer totalTokens;
}
