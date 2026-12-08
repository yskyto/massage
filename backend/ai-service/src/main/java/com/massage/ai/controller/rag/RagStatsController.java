package com.massage.ai.controller.rag;

import com.massage.ai.rag.RagTraceService;
import com.massage.ai.rag.RagTraceService.RagStats;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * RAG 质量监控端点（P1-5）：近 7 天命中率 / 最近检索明细 / 无命中问题（知识库盲区）。
 * 运维端点，需登录（不在网关白名单）；周报素材来源。
 */
@RestController
@RequestMapping("/ai/rag")
@RequiredArgsConstructor
public class RagStatsController {

    private final RagTraceService ragTraceService;

    @GetMapping("/stats")
    public RagStats stats() {
        return ragTraceService.stats();
    }
}
