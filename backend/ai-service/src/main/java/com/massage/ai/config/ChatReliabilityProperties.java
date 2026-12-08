package com.massage.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 客服链路可靠性配置（V1 生产兜底）：
 * <ul>
 *   <li>retry：每调用级重试与超时——对 OpenAI 2.0 新 SDK（openai-java）客户端实际生效；
 *       spring.ai.retry.* 仍保留为框架标准属性（防御纵深，适用于 RestClient 类模型客户端）</li>
 *   <li>fallback：主模型失败后的备用模型降级（qwen-plus → qwen-flash）</li>
 *   <li>concurrency：Semaphore 全局并发控制，防慢调用打满线程池</li>
 * </ul>
 * <p>会话记忆（chat.memory.*）由 ChatSessionGuard/RedisChatMemoryRepository 各自绑定，不在此类重复。
 */
@Component
@ConfigurationProperties(prefix = "massage.ai.chat")
@Data
public class ChatReliabilityProperties {

    /** 调用级重试（对 OpenAI 新 SDK 客户端实际生效；不含首次请求） */
    private Retry retry = new Retry();

    /** 主模型失败后的备用模型降级 */
    private Fallback fallback = new Fallback();

    /** 并发控制（Semaphore） */
    private Concurrency concurrency = new Concurrency();

    @Data
    public static class Retry {

        /** 主/备模型各自的最大重试次数（SDK 指数退避 + 抖动，仅重试 429/5xx/网络错误，4xx 不重试） */
        private int maxAttempts = 2;

        /** 单次模型调用总超时（毫秒） */
        private int timeoutMillis = 30000;
    }

    @Data
    public static class Fallback {

        /** 是否启用主备降级；关闭时主模型失败直接进入规则兜底 */
        private boolean enabled = true;

        /** 备用模型（更快更便宜；客服链路宁慢不能不可用） */
        private String model = "qwen-flash";

        private double temperature = 0.3;
    }

    @Data
    public static class Concurrency {

        /** 全局最大并发 LLM 调用数（慢调用不打满线程池的关键防线） */
        private int maxPermits = 50;

        /** 获取许可等待上限（毫秒）；超时快速失败返回 429 提示 */
        private int acquireTimeoutMillis = 1500;
    }
}
