package com.massage.ai.service.reliability;

import com.massage.ai.config.ChatReliabilityProperties;
import com.massage.common.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * 并发控制守卫（V1 高并发关键防线）：
 * <p>LLM 是秒级慢调用，若不加限制，同步线程池会被慢调用打满，拖垮整个服务乃至下游。
 * 用 Semaphore 限制全局并发 LLM 调用数：超过上限时 {@link #acquire()} 快速失败（429 提示用户稍后再试），
 * 而不是排队耗尽线程——客服场景"排队中"的体验远好于"服务无响应"。
 */
@Component
@Slf4j
public class ChatConcurrencyGuard {

    private final Semaphore semaphore;
    private final int acquireTimeoutMillis;

    public ChatConcurrencyGuard(ChatReliabilityProperties properties) {
        int maxPermits = properties.getConcurrency().getMaxPermits();
        this.semaphore = new Semaphore(maxPermits, true);
        this.acquireTimeoutMillis = properties.getConcurrency().getAcquireTimeoutMillis();
        log.info("客服并发控制初始化: maxPermits={}, acquireTimeout={}ms", maxPermits, acquireTimeoutMillis);
    }

    /** 获取并发许可；等待超时或线程中断 → 429 快速失败 */
    public void acquire() {
        try {
            if (!semaphore.tryAcquire(acquireTimeoutMillis, TimeUnit.MILLISECONDS)) {
                throw new BusinessException(429, "当前咨询量较大，请稍后再试");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(429, "当前咨询量较大，请稍后再试");
        }
    }

    /** 非阻塞获取（低优先级旁路用：状态抽取/摘要压缩）；拿不到直接放弃，不排队不阻塞 */
    public boolean tryAcquireNow() {
        return semaphore.tryAcquire();
    }

    /** 释放并发许可（必须在 finally 中调用） */
    public void release() {
        semaphore.release();
    }
}
