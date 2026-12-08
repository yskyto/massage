package com.massage.ai.tool;

import com.massage.ai.state.DialogueStateManager;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

/**
 * 转人工工具：退款 / 取消 / 投诉 / 纠纷等敏感诉求一律经此转人工，
 * 模型不得直接执行任何写操作（合规红线）。
 * 工具被调用 = 转人工铁证 → 对话状态机置 ESCALATED 终态（后续行为约束"等待人工、不再处理业务"）。
 * conversationId 经 ToolContext 注入（不暴露给模型，避免编造会话 id）。
 */
@Component
@RequiredArgsConstructor
public class HumanHandoffTool {

    private final DialogueStateManager dialogueStateManager;

    @Tool(name = "escalateToHuman",
            description = "将用户转接人工客服。用户要求退款、取消订单、投诉、纠纷处理、开发票或其他需要人工介入的问题时，必须调用本工具。")
    public String escalateToHuman(ToolContext toolContext) {
        Object conversationId = toolContext == null ? null : toolContext.getContext().get("conversationId");
        if (conversationId != null) {
            dialogueStateManager.markEscalated(String.valueOf(conversationId));
        }
        return "已为您转接人工客服，请保持在线，人工客服将尽快接入处理您的诉求（预计 1-3 分钟）。您也可以在「我的-订单-退款/投诉」入口自助提交申请。";
    }
}
