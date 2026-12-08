package com.massage.ai.state;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 对话状态机配置（application.yml massage.ai.dialogue-state）：
 * 关键词规则确定性判定（不依赖 LLM），命中即转换状态。
 */
@Data
@Component
@ConfigurationProperties(prefix = "massage.ai.dialogue-state")
public class DialogueStateProperties {

    /** 状态机开关 */
    private boolean enabled = true;

    /** 投诉/不满意图关键词（命中 → COMPLAINT）。注意不含"退款"等正常业务词，避免误伤知识问答 */
    private List<String> complaintWords = new ArrayList<>(List.of(
            "投诉", "太差", "差评", "垃圾", "再也不", "退钱", "气死", "态度差",
            "什么玩意", "坑人", "骗子", "后悔", "差劲", "不满意", "很生气", "离谱"));

    /** 转人工意图关键词（命中 → HANDOFF_READY，优先级最高） */
    private List<String> transferWords = new ArrayList<>(List.of(
            "转人工", "人工客服", "找人工", "真人", "人工热线", "投诉电话",
            "找客服", "接人工", "我要人工", "人工处理", "人工介入"));
}
