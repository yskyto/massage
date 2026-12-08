package com.massage.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 用户画像配置（application.yml massage.ai.chat.profile）：
 * 抽取节流 + 注入预算，避免高频抽取烧钱、避免画像挤占上下文。
 */
@Data
@Component
@ConfigurationProperties(prefix = "massage.ai.chat.profile")
public class ChatProfileProperties {

    /** 是否启用画像抽取与注入（需已建 ai_user_profile 表） */
    private boolean enabled = true;

    /** 抽取节流：同一用户两次抽取的最小间隔（毫秒）；对话再频繁也只按此频率重抽 */
    private long extractIntervalMs = 300_000;

    /** 抽取超时（秒） */
    private int extractTimeoutSeconds = 15;

    /** 注入画像的最大字符数（超出截断；画像仅作个性化参考，预算要小） */
    private int injectMaxChars = 300;
}
