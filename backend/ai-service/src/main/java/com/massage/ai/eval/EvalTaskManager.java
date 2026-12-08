package com.massage.ai.eval;

import com.massage.ai.eval.AgentEvalService.EvalReportModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 评测任务管理器（异步化）：
 * <p>
 * 全量评测（30 条）耗时十几分钟（每条含 1 次评测调用 + 1 次 Judge 调用），
 * 同步 HTTP 必然超时（前端/网关/代理超时上限通常几十秒~几分钟）→ 改为后台执行：
 * <ul>
 *   <li>POST /ai/eval/run：提交任务后立即返回（202 语义），不阻塞 HTTP</li>
 *   <li>同一时刻只允许一个评测任务（运行中再次提交被拒绝，避免资源竞争）</li>
 *   <li>完成后报告落盘（report-dir/eval-report-*.md），并记录最近一次结果供状态查询</li>
 * </ul>
 */
@Component
@Slf4j
public class EvalTaskManager {

    private final AgentEvalService evalService;
    private final ThreadPoolTaskExecutor executor;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile EvalReportModel lastReport;
    private volatile LocalDateTime lastStartedAt;
    private volatile LocalDateTime lastFinishedAt;
    private volatile String lastError;

    public EvalTaskManager(AgentEvalService evalService) {
        this.evalService = evalService;
        this.executor = new ThreadPoolTaskExecutor();
        // 单线程串行执行：评测涉及真实 LLM 调用与 Qdrant 检索，不允许并发抢占
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(1);
        executor.setThreadNamePrefix("ai-eval-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.initialize();
    }

    /**
     * 提交评测任务。
     *
     * @return (submitted, message)：submitted=false 表示已有任务在运行
     */
    public SubmitResultModel submit(String domain, String caseId) {
        if (!running.compareAndSet(false, true)) {
            return new SubmitResultModel(false, "评测正在运行中（单任务串行），请等待完成后重试");
        }
        lastStartedAt = LocalDateTime.now();
        lastError = null;
        executor.execute(() -> {
            try {
                log.info("[AI-EVAL] 后台任务开始 domain={} caseId={}", domain, caseId);
                EvalReportModel report = evalService.run(domain, caseId);
                lastReport = report;
                log.info("[AI-EVAL] 后台任务完成 通过={}/{} 门禁={}", report.passedCount(), report.total(),
                        report.gatePassed() ? "PASS" : "FAIL");
            } catch (Exception e) {
                lastError = e.getMessage();
                log.error("[AI-EVAL] 后台任务异常", e);
            } finally {
                running.set(false);
                lastFinishedAt = LocalDateTime.now();
            }
        });
        return new SubmitResultModel(true, "评测已提交后台执行，可查询 /ai/eval/status 获取进度与最近结果");
    }

    public EvalStatusModel status() {
        return new EvalStatusModel(running.get(), lastStartedAt, lastFinishedAt, lastError, lastReport);
    }

    /** 提交结果 */
    public record SubmitResultModel(boolean submitted, String message) {
    }

    /** 状态快照 */
    public record EvalStatusModel(boolean running, LocalDateTime startedAt, LocalDateTime finishedAt,
                             String error, EvalReportModel lastReport) {
    }
}
