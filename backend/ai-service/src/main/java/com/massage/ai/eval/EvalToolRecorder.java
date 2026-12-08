package com.massage.ai.eval;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.util.ArrayList;
import java.util.List;

/**
 * 评测工具调用记录器：包装线上同款工具回调，线程级记录「本次用例」实际调用了哪些工具，
 * 供程序化断言（expected_tool 匹配）使用，不改变工具行为。
 * <p>
 * 线程级设计：ChatClient.call() 同步执行于调用线程，单用例执行期间（含多轮工具循环）
 * 所有 Recorder 实例往同一线程记录追加自己的工具名；用例执行前 clear()、执行后取 currentCalls()。
 */
public class EvalToolRecorder implements ToolCallback {

    private static final ThreadLocal<List<String>> CURRENT = ThreadLocal.withInitial(ArrayList::new);

    private final ToolCallback delegate;

    public EvalToolRecorder(ToolCallback delegate) {
        this.delegate = delegate;
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return delegate.getToolDefinition();
    }

    @Override
    public String call(String toolInput) {
        CURRENT.get().add(delegate.getToolDefinition().name());
        return delegate.call(toolInput);
    }

    @Override
    public String call(String toolInput, ToolContext toolContext) {
        CURRENT.get().add(delegate.getToolDefinition().name());
        return delegate.call(toolInput, toolContext);
    }

    /** 当前线程本用例的工具调用链（按调用顺序） */
    public static List<String> currentCalls() {
        return CURRENT.get();
    }

    /** 用例执行前清空当前线程记录 */
    public static void clear() {
        CURRENT.get().clear();
    }
}
