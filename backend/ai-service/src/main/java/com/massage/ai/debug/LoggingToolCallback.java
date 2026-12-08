package com.massage.ai.debug;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

/**
 * 工具调用打点包装器：包装 Spring AI 自动扫描生成的 ToolCallback，
 * 在每次工具执行前后打印「工具名 / 入参 / 耗时 / 结果摘要」。
 *
 * <p>统一前缀 {@code [AI-TOOL]}，与 LLM 打点（AgentDebugAdvisor 的 {@code [AI-LLM]}）配合，
 * 可看到"模型请求工具 → 工具实际执行 → 结果回填"的完整闭环。
 *
 * <p>生产环境同样通过 logback 级别一键关闭。
 */
@Slf4j
public class LoggingToolCallback implements ToolCallback {

    private static final int MAX_ARG = 200;
    private static final int MAX_RESULT = 200;

    private final ToolCallback delegate;

    public LoggingToolCallback(ToolCallback delegate) {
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
        String name = getToolDefinition().name();
        Object user = toolContext == null ? null : toolContext.getContext().get("userId");
        log.info("[AI-TOOL] ▶ 执行工具 {} | 入参={} | 用户={}",
                name, truncate(toolInput, MAX_ARG),
                user instanceof Number ? user : (user == null ? "-" : "游客(" + user + ")"));
        long t0 = System.currentTimeMillis();
        String result;
        try {
            result = toolContext == null ? delegate.call(toolInput) : delegate.call(toolInput, toolContext);
        } catch (RuntimeException e) {
            log.warn("[AI-TOOL] ✗ 工具异常 {} | 耗时={}ms | 异常={}", name,
                    System.currentTimeMillis() - t0, e.getMessage());
            throw e;
        }
        log.info("[AI-TOOL] ◀ 工具完成 {} | 耗时={}ms | 结果长度={} | 结果={}",
                name, System.currentTimeMillis() - t0,
                result == null ? 0 : result.length(), truncate(result, MAX_RESULT));
        return result;
    }

    private String truncate(String s, int max) {
        return s;
    }
}
