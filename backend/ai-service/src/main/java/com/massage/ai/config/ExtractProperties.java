package com.massage.ai.config;

import com.massage.ai.service.extract.ChatStateExtractor;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 异步旁路抽取模型配置（前缀 massage.ai.chat.extract）：
 * 会话状态抽取 / 滚动摘要 / 用户画像共用的抽取模型参数（低成本的 qwen-flash），
 * 消灭代码内硬编码模型名（原 ChatStateExtractor 等直接写 "qwen-flash"）。
 */
@Data
@Component
@ConfigurationProperties(prefix = "massage.ai.chat.extract")
public class ExtractProperties {

    /** 抽取模型（低成本，独立于对话主模型） */
    private String model = "qwen-flash";

    /** 抽取温度（越低越稳定，避免抽取输出抖动） */
    private double temperature = 0.1;

    /** 抽取调用超时（秒） */
    private int timeoutSeconds = 20;
}
