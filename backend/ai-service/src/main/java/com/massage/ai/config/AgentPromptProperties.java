package com.massage.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Agent 提示词配置（前缀 massage.ai.prompt）：
 * system-prompt 为客服角色规则（业务可改，无需发版）；safe-words 为安全护栏敏感词。
 * 统一收口配置类注入，替代散落的 @Value 长文本。
 */
@Data
@Component
@ConfigurationProperties(prefix = "massage.ai.prompt")
public class AgentPromptProperties {

    /** 客服系统提示词（规则硬约束，见 application.yml） */
    private String systemPrompt = "";

    /** 安全护栏敏感词（逗号分隔）；空则不拦截 */
    private String safeWords = "";
}
