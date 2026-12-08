package com.massage.ai.config;

import com.massage.ai.debug.AgentDebugAdvisor;
import com.massage.ai.debug.LoggingToolCallback;
import com.massage.ai.debug.RobustToolCallback;
import com.massage.ai.eval.EvalToolRecorder;
import com.massage.ai.memory.RedisChatMemoryRepository;
import com.massage.ai.tool.CouponQueryTool;
import com.massage.ai.tool.HumanHandoffTool;
import com.massage.ai.tool.KnowledgeBaseQueryTool;
import com.massage.ai.tool.OrderQueryTool;
import com.massage.ai.tool.ServiceItemQueryTool;
import tools.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SafeGuardAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import java.util.Arrays;
import java.util.List;

/**
 * 客服 Agent 装配：
 * <ul>
 *   <li>ChatMemory：窗口截断（MessageWindowChatMemory，最近 20 轮）+ Redis 持久化仓库（TTL/多实例安全）</li>
 *   <li>ChatClient：默认系统提示词 + 安全护栏 + 调试打点 + 默认工具集（@Tool 方法自动注册），线程安全、构建一次复用</li>
 *   <li>evalChatClient：质量回归专用客户端，与线上同款组装（同系统提示词/护栏/工具），仅工具额外包一层
 *       调用记录器，供评测程序化断言</li>
 *   <li>安全护栏（SafeGuardAdvisor）：用户输入命中敏感词（行业红线/注入诱导/社工套取）时，
 *       直接返回 failureResponse 且不调用模型，order 置最高保证最先执行</li>
 * </ul>
 */
@Configuration
public class AiChatConfig {

    /** 护栏命中时返回的固定拒答文案（业务可调） */
    private static final String SAFE_GUARD_FAILURE =
            "抱歉，您的问题涉及智能客服无法处理的范围，我无法继续回答。" +
            "如需预约、订单、优惠券、服务项目等常规服务请直接告诉我；紧急事项可致电客服热线。感谢理解。";

    @Bean
    public ChatMemory chatMemory(RedisChatMemoryRepository redisChatMemoryRepository,
                                 ChatContextProperties contextProps) {
        // 窗口策略在上层，存储下沉 Redis；窗口大小单一来源 context.window-size（与回源读取条数一致）
        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(redisChatMemoryRepository)
                .maxMessages(contextProps.getWindowSize())
                .build();
    }

    /** 线上客服客户端：日志包装工具 */
    @Bean
    public ChatClient chatClient(ChatClient.Builder builder,
                                 OrderQueryTool orderQueryTool,
                                 ServiceItemQueryTool serviceItemQueryTool,
                                 CouponQueryTool couponQueryTool,
                                 HumanHandoffTool humanHandoffTool,
                                 KnowledgeBaseQueryTool knowledgeBaseQueryTool,
                                 ObjectMapper objectMapper,
                                 AgentPromptProperties promptProps) {
        return assemble(builder, wrapTools(orderQueryTool, serviceItemQueryTool, couponQueryTool,
                        humanHandoffTool, knowledgeBaseQueryTool, false),
                promptProps, objectMapper);
    }

    /** 质量回归客户端：日志 + 调用记录包装（工具行为与线上完全一致） */
    @Bean
    public ChatClient evalChatClient(ChatClient.Builder builder,
                                     OrderQueryTool orderQueryTool,
                                     ServiceItemQueryTool serviceItemQueryTool,
                                     CouponQueryTool couponQueryTool,
                                     HumanHandoffTool humanHandoffTool,
                                     KnowledgeBaseQueryTool knowledgeBaseQueryTool,
                                     ObjectMapper objectMapper,
                                     AgentPromptProperties promptProps) {
        return assemble(builder, wrapTools(orderQueryTool, serviceItemQueryTool, couponQueryTool,
                        humanHandoffTool, knowledgeBaseQueryTool, true),
                promptProps, objectMapper);
    }

    /**
     * 异步抽取专用客户端：纯模型调用，不注册任何工具 / 护栏 / 调试打点。
     * 状态抽取 / 摘要压缩 / 用户画像抽取等旁路任务复用带工具的 chatClient 时，
     * 模型一旦误调工具（尤其需要 ToolContext 的 queryMyOrders/escalateToHuman）
     * 会抛 "ToolContext is required" 并把错误标记当抽取结果存储——必须与业务客户端隔离。
     */
    @Bean
    public ChatClient extractChatClient(ChatClient.Builder builder) {
        return builder.build();
    }

    /**
     * 统一组装：系统提示词 + 安全护栏（最先） + 调试打点 + 工具集。
     * 线上与评测客户端共用，保证回归结果即线上行为。
     */
    private ChatClient assemble(ChatClient.Builder builder, ToolCallback[] tools,
                                AgentPromptProperties promptProps, ObjectMapper objectMapper) {
        SafeGuardAdvisor safeGuardAdvisor = SafeGuardAdvisor.builder()
                .sensitiveWords(splitWords(promptProps.getSafeWords()))
                .failureResponse(SAFE_GUARD_FAILURE)
                .order(Ordered.HIGHEST_PRECEDENCE)
                .build();
        return builder
                .defaultSystem(promptProps.getSystemPrompt())
                // 护栏最先 → 调试打点（完整打印每次 LLM 请求/响应结构）
                .defaultAdvisors(safeGuardAdvisor, new AgentDebugAdvisor(objectMapper))
                // 工具注册（非废弃 API）：defaultToolCallbacks 自 2.0.0 起 @Deprecated(forRemoval)，
                // 官方替代 defaultTools(Object...)，内部同样接收 ToolCallback
                .defaultTools(tools)
                .build();
    }

    /** 工具统一包装：日志观察器（线上/评测都有）→ 韧性包装（重试/错误标记/结果护栏）→ 评测额外加调用记录器 */
    private ToolCallback[] wrapTools(OrderQueryTool o, ServiceItemQueryTool s, CouponQueryTool c,
                                     HumanHandoffTool h, KnowledgeBaseQueryTool k, boolean record) {
        return Arrays.stream(ToolCallbacks.from(o, s, c, h, k))
                .map(LoggingToolCallback::new)
                .map(RobustToolCallback::new)
                .map(t -> record ? new EvalToolRecorder(t) : t)
                .toArray(ToolCallback[]::new);
    }

    /** 逗号分隔的敏感词配置 → 列表；空配置返回空列表（不拦截） */
    private List<String> splitWords(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(w -> !w.isEmpty())
                .toList();
    }
}
