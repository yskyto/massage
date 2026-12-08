package com.massage.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 上下文组装配置（前缀 massage.ai.chat.context）：
 * 控制发给模型的 prompt 预算——问题"历史全塞导致超长/准确率低"的核心治理参数。
 */
@Data
@Component
@ConfigurationProperties(prefix = "massage.ai.chat.context")
public class ChatContextProperties {

    /** 历史消息 token 预算（不含系统提示/工具定义）：超预算从最老消息裁剪 */
    private int maxTokens = 8000;

    /** 摘要压缩上限 token（调用模型压缩时约束输出长度） */
    private int summaryMaxTokens = 500;

    /** 状态抽取开启 */
    private boolean stateExtractionEnabled = true;

    /** 摘要压缩开启 */
    private boolean summaryEnabled = true;

    /** 记忆窗口条数（单一来源：Redis 回源读取条数 = ChatMemory 截断条数，双源改为配置） */
    private int windowSize = 20;

    /** 工具上下文渠道标识（会话参数，避免代码硬编码） */
    private String channel = "web";

    /** 工具上下文时区（会话参数，避免代码硬编码） */
    private String timezone = "Asia/Shanghai";
}
