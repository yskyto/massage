package com.massage.ai.debug;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.io.IOException;

/**
 * 工具韧性包装器（P1-1 失败反思重试 + P1-3 结果校验）：
 * <ol>
 *   <li><b>可重试失败自动重试一次</b>：网络/超时类异常（IOException、feign.RetryableException、timeout/connection）
 *       重试 1 次；服务未注册（Load balancer 503）、4xx 等不可重试，不浪费调用</li>
 *   <li><b>失败不抛异常，返回结构化错误标记</b>：工具异常会中断整个调用链、模型拿不到结果；
 *       改为返回以【系统异常】开头的标记文本，由 LLM 按 system prompt 第 7 条如实组织回复，
 *       且系统提示词约束其不编造数据</li>
 *   <li><b>结果护栏</b>：超长结果截断并加标记（防撑爆上下文）；null 结果转明确标记</li>
 * </ol>
 * 包装位置：delegate → LoggingToolCallback → RobustToolCallback → (EvalToolRecorder)，
 * 重试时 LoggingToolCallback 会记录两次真实调用，便于观测重试过程。
 */
@Slf4j
public class RobustToolCallback implements ToolCallback {

    /** 工具返回文本长度护栏（字符）：超过截断并加标记，防止单工具结果撑爆上下文 */
    private static final int MAX_RESULT_CHARS = 4000;

    private final ToolCallback delegate;

    public RobustToolCallback(ToolCallback delegate) {
        this.delegate = delegate;
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return delegate.getToolDefinition();
    }

    @Override
    public String call(String toolInput) {
        return doCall(toolInput, null);
    }

    @Override
    public String call(String toolInput, ToolContext toolContext) {
        return doCall(toolInput, toolContext);
    }

    private String doCall(String toolInput, ToolContext toolContext) {
        String name = delegate.getToolDefinition().name();
        try {
            return validate(name, invoke(toolInput, toolContext));
        } catch (RuntimeException e) {
            if (retryable(e)) {
                log.warn("[AI-TOOL] 工具可重试失败 {} 原因={}，重试 1 次", name, brief(e));
                try {
                    return validate(name, invoke(toolInput, toolContext));
                } catch (RuntimeException e2) {
                    return errorMark(name, e2);
                }
            }
            return errorMark(name, e);
        }
    }
    private String invoke(String toolInput, ToolContext toolContext) {
        return toolContext == null ? delegate.call(toolInput) : delegate.call(toolInput, toolContext);
    }

    /** 结果护栏：null → 明确标记；超长 → 截断 + 标记 */
    private String validate(String name, String result) {
        if (result == null) {
            return errorMark(name, new IllegalStateException("工具返回 null"));
        }
        if (result.length() > MAX_RESULT_CHARS) {
            log.warn("[AI-TOOL] 工具结果超长截断 {} 长度={} 上限={}", name, result.length(), MAX_RESULT_CHARS);
            return result.substring(0, MAX_RESULT_CHARS) + "\n【结果过长，已截断】";
        }
        return result;
    }

    /** 结构化错误标记（以【系统异常】开头，system prompt 第 7 条约定语义） */
    private String errorMark(String name, RuntimeException e) {
        log.warn("[AI-TOOL] 工具最终失败 {} 原因={}，返回错误标记", name, brief(e));
        return "【系统异常】" + name + "服务暂时不可用（" + brief(e) + "）。"
                + "请如实告知用户当前无法查询，建议稍后重试或致电客服热线；严禁编造任何订单/价格/状态数据。";
    }

    /** 是否可重试：网络/超时类可重试；服务未注册、4xx 等明确不可重试 */
    private boolean retryable(Throwable e) {
        if (e instanceof java.net.SocketTimeoutException || e instanceof java.net.ConnectException) {
            return true;
        }
        Throwable cause = e;
        while (cause != null) {
            if (cause instanceof IOException || "feign.RetryableException".equals(cause.getClass().getName())) {
                return true;
            }
            cause = cause.getCause();
        }
        String msg = String.valueOf(e.getMessage()).toLowerCase();
        if (msg.contains("load balancer") || msg.contains("no instances") || msg.contains("404")
                || msg.contains("400") || msg.contains("401")) {
            return false;
        }
        return msg.contains("timeout") || msg.contains("timed out") || msg.contains("connection")
                || msg.contains("read timed out");
    }

    private String brief(Throwable e) {
        String msg = e.getMessage();
        return msg == null ? e.getClass().getSimpleName()
                : msg.length() <= 120 ? msg : msg.substring(0, 120) + "…";
    }
}
