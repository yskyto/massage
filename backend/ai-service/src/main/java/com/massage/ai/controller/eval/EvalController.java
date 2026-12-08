package com.massage.ai.controller.eval;

import com.massage.ai.eval.EvalFeedbackService;
import com.massage.ai.eval.EvalProperties;
import com.massage.ai.eval.EvalReportStore;
import com.massage.ai.eval.EvalTaskManager;
import com.massage.common.result.MassageResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 质量回归评测端点（异步版，生产可用）：
 * <pre>
 *   POST /api/ai-service/ai/eval/run?domain=rag&caseId=SEC-002   # 提交评测（立即返回，后台执行）
 *   GET  /api/ai-service/ai/eval/status                            # 查询运行状态/最近结果
 *   Header: X-Eval-Token: &lt;massage.ai.eval.admin-token&gt;
 * </pre>
 * 全量 30 条约 10-15 分钟：提交后轮询 status，完成后报告输出到 report-dir（eval-report-*.md）。
 * 红线用例任一失败 ⇒ 门禁 FAIL，不允许上线。
 * 分层：任务编排在 EvalTaskManager、报告文件 IO 在 EvalReportStore，本层仅鉴权与转发。
 */
@RestController
@RequestMapping("/ai/eval")
@RequiredArgsConstructor
@Slf4j
public class EvalController {

    private final EvalTaskManager taskManager;
    private final EvalProperties props;
    private final EvalFeedbackService feedbackService;
    private final EvalReportStore reportStore;

    @PostMapping("/run")
    public MassageResult<EvalTaskManager.SubmitResultModel> run(
            @RequestHeader(value = "X-Eval-Token", required = false) String token,
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) String caseId) {
        String err = accessError(token);
        if (err != null) {
            return MassageResult.error(403, err);
        }
        log.info("[AI-EVAL] 评测提交 domain={} caseId={}", domain, caseId);
        return MassageResult.success(taskManager.submit(domain, caseId));
    }

    @GetMapping("/status")
    public MassageResult<EvalTaskManager.EvalStatusModel> status(
            @RequestHeader(value = "X-Eval-Token", required = false) String token) {
        String err = accessError(token);
        if (err != null) {
            return MassageResult.error(403, err);
        }
        return MassageResult.success(taskManager.status());
    }

    /**
     * 评测集反哺清单（P1-6）：最近评测 FAIL + RAG 盲区 + 转人工规模 →
     * 建议补充 golden case 清单（人工审核后补进 golden-set.yaml，每两周执行）。
     */
    @GetMapping("/feedback")
    public MassageResult<EvalFeedbackService.FeedbackReport> feedback(
            @RequestHeader(value = "X-Eval-Token", required = false) String token) {
        String err = accessError(token);
        if (err != null) {
            return MassageResult.error(403, err);
        }
        return MassageResult.success(feedbackService.build());
    }

    /** 最近评测报告内容（运营台渲染）；无报告时返回 null data */
    @GetMapping("/report")
    public MassageResult<Map<String, Object>> report(
            @RequestHeader(value = "X-Eval-Token", required = false) String token) {
        String err = accessError(token);
        if (err != null) {
            return MassageResult.error(403, err);
        }
        return MassageResult.success(reportStore.findLatest());
    }

    /** 返回 null 表示通过；否则返回错误消息（403） */
    private String accessError(String token) {
        if (!props.isEnabled()) {
            return "评测功能未启用（massage.ai.eval.enabled=false）";
        }
        if (props.getAdminToken() == null || props.getAdminToken().isBlank()
                || !props.getAdminToken().equals(token)) {
            log.warn("[AI-EVAL] 评测端点鉴权失败 token={}", token == null ? "null" : "***");
            return "评测端点鉴权失败";
        }
        return null;
    }
}
