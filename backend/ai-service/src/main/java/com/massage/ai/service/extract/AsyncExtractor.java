package com.massage.ai.service.extract;

import com.massage.ai.config.ExtractProperties;
import com.massage.ai.service.reliability.ChatConcurrencyGuard;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.util.StringUtils;

/**
 * 异步旁路抽取器抽象基类（统一"低优先级并发闸门 + 独立客户端调用 + 失败降级"骨架）：
 * 会话状态抽取 / 滚动摘要 / 用户画像三个抽取器共享同一模式：
 * <ol>
 *   <li>tryAcquireNow 低优先级（高峰不抢主链路并发许可）</li>
 *   <li>独立抽取客户端（无工具，防误调业务工具把错误标记当抽取结果）</li>
 *   <li>成功存 Redis（带会话 TTL）/ 失败仅记日志（旁路降级，不影响主链路）</li>
 * </ol>
 * 子类只实现：prompt 常量、存储 key 与解析、任务名；并发/客户端/存储骨架统一在此。
 */
@Slf4j
public abstract class AsyncExtractor {

    private final ChatConcurrencyGuard concurrencyGuard;
    /** Redis 访问（子类如节流锁可直接使用；统一 key 前缀/TTL 由本类维护） */
    protected final StringRedisTemplate redisTemplate;
    private final ExtractProperties extractProps;

    @Value("${massage.ai.chat.memory.key-prefix:ai:chat:}")
    private String keyPrefix;

    @Value("${massage.ai.chat.memory.ttl-seconds:604800}")
    private long ttlSeconds;

    protected AsyncExtractor(ChatConcurrencyGuard concurrencyGuard, StringRedisTemplate redisTemplate,
                             ExtractProperties extractProps) {
        this.concurrencyGuard = concurrencyGuard;
        this.redisTemplate = redisTemplate;
        this.extractProps = extractProps;
    }

    /** 低优先级并发许可：拿到返回 true；拿不到直接放弃本次抽取（高峰不抢主链路） */
    protected boolean tryAcquire() {
        boolean acquired = concurrencyGuard.tryAcquireNow();
        if (!acquired) {
            log.debug("{} 并发受限，本次跳过", taskName());
        }
        return acquired;
    }

    protected void release() {
        concurrencyGuard.release();
    }

    /** 调用抽取客户端（子类提供 prompt）；异常已捕获降级返回 null */
    protected String callExtract(ChatClient chatClient, String systemPrompt, String userInput,
                                 OpenAiChatOptions.Builder options) {
        try {
            return chatClient.prompt()
                    .system(systemPrompt)
                    .user(userInput)
                    .options(options)
                    .call()
                    .content();
        } catch (Exception e) {
            log.warn("{} 调用失败（降级）err={}", taskName(), e.getMessage());
            return null;
        }
    }

    /** 抽取模型调用参数模板：模型名/超时来自 ExtractProperties（消灭硬编码 qwen-flash） */
    protected OpenAiChatOptions.Builder extractOptions(double temperature, int timeoutSeconds) {
        return OpenAiChatOptions.builder()
                .model(extractProps.getModel())
                .temperature(temperature)
                .maxRetries(1)
                .timeout(Duration.ofSeconds(timeoutSeconds));
    }

    protected double extractPropsTemperature() {
        return extractProps.getTemperature();
    }

    protected int extractPropsTimeout() {
        return extractProps.getTimeoutSeconds();
    }

    /** 存 Redis 字符串（带会话 TTL） */
    protected void store(String key, String value) {
        redisTemplate.opsForValue().set(key, value, Duration.ofSeconds(ttlSeconds));
    }

    /** Redis key 组装（统一前缀 + 子类标识 + 实体） */
    protected String key(String segment, String entity) {
        return keyPrefix + segment + ":" + entity;
    }

    /** 任务名（日志用，子类覆盖） */
    protected abstract String taskName();
}
