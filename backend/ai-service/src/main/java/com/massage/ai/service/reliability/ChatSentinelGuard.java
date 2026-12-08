package com.massage.ai.service.reliability;

import com.alibaba.csp.sentinel.Entry;
import com.alibaba.csp.sentinel.SphU;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.massage.ai.config.SentinelProperties;
import com.massage.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 全局并发闸门（Sentinel，分布式维度）：
 * <p>与 ChatConcurrencyGuard（Semaphore，单实例线程保护）分层：
 * 这里用 Sentinel 资源 {@code ai:chat:llm-call} 做并发数流控（FLOW_GRADE_THREAD），
 * 集群模式（clusterEnabled=true）下经 Token Server 跨实例精确限制全局并发 LLM 调用数；
 * 本地模式（默认）退化为单实例阈值，作为 Dashboard 可视化与规则演练。
 * <p>采用 {@link SphU#asyncEntry(String)}（异步入口）：entry/exit 不要求同一线程，
 * 适配流式场景（entry 在请求线程、exit 在 doFinally 回调线程）。
 * 触发流控（BlockException）→ 429 快速失败，与并发闸门文案一致。
 */
@Component
@RequiredArgsConstructor
public class ChatSentinelGuard {

    private final SentinelProperties properties;

    /** 进入资源（并发 +1）。触发流控 → 429 */
    public Entry entry() {
        try {
            return SphU.asyncEntry(properties.getResource());
        } catch (BlockException e) {
            throw new BusinessException(429, "当前咨询量较大，请稍后再试");
        }
    }

    /** 退出资源（并发 -1）；entry 为 null 时安全跳过 */
    public void exit(Entry entry) {
        if (entry != null) {
            entry.exit();
        }
    }
}
