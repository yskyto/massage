package com.massage.ai.service.chat;

import com.massage.ai.config.ChatContextProperties;
import com.massage.ai.context.ChatContextManager;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 模型上下文与工具上下文组装器（从 ChatService 拆出，单一职责）：
 * <ul>
 *   <li>模型上下文：用户画像前置（仅登录，长期背景放最前）+ 对话状态机约束 + 业务状态 + 摘要/裁剪历史</li>
 *   <li>工具上下文：userId（游客哨兵 GUEST）+ conversationId + 渠道/时区（配置化，不硬编码）</li>
 * </ul>
 * 渠道/时区等会话参数来自 ChatContextProperties，新增渠道/改时区只改配置。
 */
@Component
@RequiredArgsConstructor
public class PromptContextAssembler {

    /** 游客工具上下文哨兵：非 Number 值，工具侧据此判定游客并返回登录引导 */
    public static final String GUEST_USER = "GUEST";

    private final ChatProfileManager profileManager;
    private final ChatContextManager contextManager;
    private final ChatContextProperties contextProps;

    /**
     * 模型上下文：用户画像（仅登录，长期背景放最前）
     * → 对话状态机行为约束 + 业务状态 + 摘要/裁剪历史（ChatContextManager）。
     * 画像仅作个性化参考，不替代工具实时数据。
     */
    public List<Message> context(Long userId, String conversationId, List<Message> history) {
        List<Message> ctx = new ArrayList<>(4);
        if (userId != null) {
            String profile = profileManager.readProfileText(userId);
            if (profile != null) {
                ctx.add(new SystemMessage(
                        "【用户画像】" + profile + "（仅作个性化参考，金额/订单/状态一律以工具实时返回为准）"));
            }
        }
        ctx.addAll(contextManager.build(conversationId, history));
        return ctx;
    }

    /**
     * 工具上下文：登录用户携带真实 userId；游客（userId=null）使用 GUEST 哨兵。
     * <p>约束链（Spring AI 行为，均经实测）：</p>
     * <ul>
     *   <li>ToolContext 值不可为 null → 不能放 {"userId": null}</li>
     *   <li>上下文不可为空 map → 空 map 被框架判定为"未提供 ToolContext"，
     *       工具方法声明 ToolContext 参数时抛 "ToolContext is required by the method as an argument"</li>
     * </ul>
     * 故游客必须给非空 map 且值非 null；工具侧以 userId 是否为 Number 区分登录/游客。
     * 工具上下文：userId + conversationId + channel + timezone；
     * conversationId 供 escalateToHuman 置对话状态终态；sessionSummary 暂不注入（体积成本）。
     */
    public Map<String, Object> toolContext(Long userId, String conversationId) {
        Map<String, Object> ctx = new HashMap<>(4);
        ctx.put("userId", userId == null ? GUEST_USER : userId);
        ctx.put("conversationId", conversationId);
        ctx.put("channel", contextProps.getChannel());
        ctx.put("timezone", contextProps.getTimezone());
        return Map.copyOf(ctx);
    }
}
