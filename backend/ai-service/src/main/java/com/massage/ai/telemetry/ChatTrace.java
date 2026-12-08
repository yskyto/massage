package com.massage.ai.telemetry;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 单次客服对话的结构化 Trace（评估数据地基）：
 * <ul>
 *   <li>replySource：最终回复来源 PRIMARY（主模型）/ FALLBACK（备用模型）/ RULE（规则兜底）</li>
 *   <li>primary / fallback：各模型调用阶段的模型名、耗时、finishReason、是否触发工具、token 用量、错误</li>
 *   <li>reply：完整回复文本（离线复核幻觉 / 关键事实差错率用，内部审计数据）</li>
 * </ul>
 * <p>由 {@link ChatTraceRecorder} 落库：结构化日志 + Redis 近期队列（TTL 与会话记忆一致）。
 */
@Data
public class ChatTrace implements Serializable {

    private static final DateTimeFormatter TS_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS");

    /** 记录时间（ISO-8601） */
    private final String ts = LocalDateTime.now().format(TS_FORMAT);

    private String conversationId;

    /** 内部审计用（不入前端）；越权分析按此维度聚合 */
    private Long userId;

    /** 用户消息长度（字符） */
    private int msgLen;

    /** 最终回复来源：PRIMARY / FALLBACK / RULE */
    private String replySource;

    /** 最终回复全文（离线评测复核用） */
    private String reply;

    /** 一次对话总耗时（毫秒，含主/备各阶段） */
    private long totalMs;

    /** 主模型调用阶段 */
    private Stage primary;

    /** 备用模型调用阶段（仅发生降级时存在） */
    private Stage fallback;

    /** 单模型调用阶段 */
    @Data
    public static class Stage implements Serializable {
        private String model;
        private boolean ok;
        private long ms;
        /** 模型返回的结束原因（STOP / LENGTH / TOOL_CALLS 等），null 表示未取到 */
        private String finishReason;
        private boolean hasToolCalls;
        private Usage usage;
        /** 异常消息（截断 500 字符） */
        private String error;
        private int replyLen;
    }

    /** token 用量（来源 ChatResponseMetadata.usage，可能为 null） */
    @Data
    public static class Usage implements Serializable {
        private Integer promptTokens;
        private Integer completionTokens;
        private Integer totalTokens;
    }
}
