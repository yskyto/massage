package com.massage.ai.controller.chat;

import com.massage.ai.auth.AiSessionResolver;
import com.massage.ai.entity.ChatMessageEntity;
import com.massage.ai.entity.ChatSessionEntity;
import com.massage.ai.auth.ChatSessionGuard;
import com.massage.ai.service.persistence.ChatPersistenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 会话历史查询（P2-2 补全，MySQL 读路径闭合）：
 * <ul>
 *   <li>GET /ai/session/history?conversationId=&amp;page=1&amp;size=20</li>
 *   <li>鉴权：登录用户（网关 JWT → user-service 校验），且会话归属本人（复用 ChatSessionGuard，
 *       游客会话登录后自动升级接管）；游客访问 401，非本人 403</li>
 *   <li>返回：会话元信息 + 消息分页（seq/role/content/createdAt，正序）</li>
 * </ul>
 */
@RestController
@RequestMapping("/ai/session")
@RequiredArgsConstructor
public class SessionHistoryController {

    private final AiSessionResolver sessionResolver;
    private final ChatSessionGuard chatSessionGuard;
    private final ChatPersistenceService persistenceService;

    @GetMapping("/history")
    public Map<String, Object> history(@RequestParam String conversationId,
                                       @RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "20") int size,
                                       @RequestHeader(value = "Authorization", required = false) String auth) {
        // 历史查询属于"我的会话"能力：必须登录（游客无法证明归属）
        Long userId = sessionResolver.requireUserId(auth);
        // 归属校验：会话不存在/过期 401，非本人 403（含游客会话升级接管逻辑）
        chatSessionGuard.requireOwner(conversationId.trim(), userId);

        ChatSessionEntity session = persistenceService.findSession(conversationId.trim());
        ChatPersistenceService.PageResult pageResult =
                persistenceService.pageMessages(conversationId.trim(), page, size);

        Map<String, Object> data = new HashMap<>();
        Map<String, Object> sessionInfo = new HashMap<>();
        if (session != null) {
            sessionInfo.put("conversationId", session.getConversationId());
            sessionInfo.put("userId", session.getUserId());
            sessionInfo.put("status", session.getStatus());
            sessionInfo.put("messageCount", session.getMessageCount());
            sessionInfo.put("createdAt", session.getCreatedAt());
            sessionInfo.put("updatedAt", session.getUpdatedAt());
        } else {
            // 归属在 Redis 但 MySQL 尚无归档（极短窗口内）：仍可返回空历史
            sessionInfo.put("conversationId", conversationId.trim());
            sessionInfo.put("messageCount", 0);
        }
        data.put("session", sessionInfo);
        data.put("page", Math.max(page, 1));
        data.put("size", Math.min(Math.max(size, 1), 100));
        data.put("total", pageResult.getTotal());
        data.put("hasMore", pageResult.getTotal() > (long) Math.max(page, 1) * Math.min(Math.max(size, 1), 100));
        List<Map<String, Object>> messages = new ArrayList<>();
        for (ChatMessageEntity m : pageResult.getMessages()) {
            Map<String, Object> item = new HashMap<>();
            item.put("seqNo", m.getSeqNo());
            item.put("role", m.getRole());
            item.put("content", m.getContent());
            item.put("tokenCount", m.getTokenCount());
            item.put("createdAt", m.getCreatedAt());
            messages.add(item);
        }
        data.put("messages", messages);

        Map<String, Object> resp = new HashMap<>();
        resp.put("code", 0);
        resp.put("message", "success");
        resp.put("success", true);
        resp.put("data", data);
        return resp;
    }
}
