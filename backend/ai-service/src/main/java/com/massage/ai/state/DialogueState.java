package com.massage.ai.state;

/**
 * 对话状态机状态（P1-4）：
 * <ul>
 *   <li>NORMAL：常规对话，无附加行为约束</li>
 *   <li>COMPLAINT：识别到投诉/不满意图 → 安抚优先、给投诉路径、不推销</li>
 *   <li>HANDOFF_READY：用户明确要求转人工 → 立即给人工入口提示，不再重复询问细节</li>
 *   <li>ESCALATED：已调用 escalateToHuman 工具（铁证）→ 终态，提示等待人工、结束本轮业务</li>
 * </ul>
 * 状态单调递增（不回落），新会话/新对话自然重置；判定规则在 DialogueStateManager，
 * 行为约束文案注入 SystemMessage 由模型遵守。
 */
public enum DialogueState {

    NORMAL(null),
    COMPLAINT("【对话状态】用户处于投诉/不满状态：先共情安抚，优先提供人工客服/投诉热线路径，"
            + "回复保持克制礼貌，不得推销新项目。"),
    HANDOFF_READY("【对话状态】用户已要求转人工：立即提供人工客服入口提示（热线/转接），"
            + "不得再重复询问订单或服务细节。"),
    ESCALATED("【对话状态】已为用户转接人工客服：请告知用户人工客服将尽快接入、请耐心等待，"
            + "本轮不再处理具体业务，不得推销。");

    /** 注入 SystemMessage 的行为约束；NORMAL 为 null（不注入，省 token） */
    private final String promptRule;

    DialogueState(String promptRule) {
        this.promptRule = promptRule;
    }

    public String promptRule() {
        return promptRule;
    }
}
