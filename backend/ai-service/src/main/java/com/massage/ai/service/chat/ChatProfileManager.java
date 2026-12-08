package com.massage.ai.service.chat;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.ai.config.ChatProfileProperties;
import com.massage.ai.entity.ChatProfileEntity;
import com.massage.ai.mapper.ChatProfileMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 用户画像读取（P1-2）：查询 ai_user_profile 返回画像文本（截断至注入预算）。
 * 画像注入会话上下文最前（长期背景，模型注意力最强处），仅登录用户；无画像返回 null（不注入）。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ChatProfileManager {

    private final ChatProfileProperties props;
    private final ChatProfileMapper profileMapper;

    /** 读取用户画像文本（无画像/关闭/游客 → null）；带注入预算截断 */
    public String readProfileText(Long userId) {
        if (!props.isEnabled() || userId == null) {
            return null;
        }
        try {
            ChatProfileEntity entity = profileMapper.selectOne(new LambdaQueryWrapper<ChatProfileEntity>()
                    .eq(ChatProfileEntity::getUserId, userId));
            if (entity == null || !StringUtils.hasText(entity.getProfileJson())) {
                return null;
            }
            String text = entity.getProfileJson();
            if (text.length() > props.getInjectMaxChars()) {
                text = text.substring(0, props.getInjectMaxChars()) + "…";
            }
            return text;
        } catch (Exception e) {
            // 读取失败降级：不注入画像，不影响主链路
            log.warn("用户画像读取失败（降级：不注入）userId={}", userId, e);
            return null;
        }
    }
}
