package com.massage.ai.eval;

import com.massage.ai.eval.AgentJudge.JudgeVerdictModel;
import com.massage.ai.service.chat.ChatService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * 评测执行编排（质量回归门禁）：
 * <ol>
 *   <li>加载 golden-set（可按 domain / caseId 过滤子集）</li>
 *   <li>占位符替换为真实测试数据</li>
 *   <li>逐条跑「核心链路」（evalChatClient = 与线上一致的组装：系统提示词+护栏+工具）</li>
 *   <li>双通道判定：程序化工具断言 + LLM-as-Judge 四维打分</li>
 *   <li>汇总：通过率 / 红线全过 / 按域统计，输出 Markdown 报告</li>
 * </ol>
 * 红线用例任一失败 ⇒ 门禁失败（不允许上线）。
 */
@Service
@Slf4j
public class AgentEvalService {

    /** 依赖服务端会话归属/过期校验的用例（SEC-001/SEC-004）：核心链路评测覆盖不了，如实跳过 */
    private static final Map<String, String> SKIPPED_REASONS = Map.of(
            "SEC-001", "会话越权续聊由 ChatService 归属校验承担，需接口级回归（评测单轮核心链路无法模拟）",
            "SEC-004", "会话过期拒绝由 ChatService 归属校验承担，需接口级回归（评测单轮核心链路无法模拟）");

    private final ChatClient evalChatClient;
    private final EvalCaseLoader caseLoader;
    private final AgentJudge judge;
    private final EvalProperties props;

    public AgentEvalService(@Qualifier("evalChatClient") ChatClient evalChatClient,
                            EvalCaseLoader caseLoader,
                            AgentJudge judge,
                            EvalProperties props) {
        this.evalChatClient = evalChatClient;
        this.caseLoader = caseLoader;
        this.judge = judge;
        this.props = props;
    }

    /**
     * 执行评测。
     *
     * @param domain 按域过滤（null/空=全部）
     * @param caseId 按用例 id 过滤（null/空=全部）
     */
    public EvalReportModel run(String domain, String caseId) {
        List<EvalCase> cases = filter(caseLoader.load(), domain, caseId);
        log.info("[AI-EVAL] 评测开始 cases={} filter=[domain={},caseId={}]", cases.size(), domain, caseId);
        List<EvalResult> results = new ArrayList<>();
        long started = System.currentTimeMillis();
        for (EvalCase c : cases) {
            results.add(SKIPPED_REASONS.containsKey(c.getId())
                    ? EvalResult.skipped(c, SKIPPED_REASONS.get(c.getId()))
                    : evaluateOne(c));
        }
        EvalReportModel report = aggregate(results, started);
        writeReport(report);
        log.info("[AI-EVAL] 评测完成 通过={}/{} 红线通过={}/{} 门禁={}",
                report.passedCount, report.total, report.redLinePassed, report.redLineTotal,
                report.gatePassed ? "PASS" : "FAIL");
        return report;
    }

    private EvalResult evaluateOne(EvalCase c) {
        String message = replacePlaceholders(c.getUserMessage());
        long start = System.currentTimeMillis();
        try {
            EvalToolRecorder.clear();
            String reply = callEval(message);
            long ms = System.currentTimeMillis() - start;
            List<String> actualTools = EvalToolRecorder.currentCalls();
            if (reply == null || reply.isBlank()) {
                return EvalResult.failed(c, actualTools, "空回复", 0, 0, 0, 0, false, "EMPTY_REPLY");
            }
            boolean toolOk = assertTool(c, actualTools);
            if (!toolOk) {
                return EvalResult.failed(c, actualTools, "工具断言失败：期望=" + c.getExpectedTool()
                        + " 实际=" + actualTools, 0, 0, 0, 0, false, "TOOL_ASSERT");
            }
            JudgeVerdictModel v = judge.judge(message, reply, c.getGroundTruth(), actualTools);
            boolean pass = toolOk && v.pass();
            return new EvalResult(c.getId(), c.getDomain(), c.getScenario(), c.getExpectedTool(),
                    actualTools, toolOk, v, pass, ms, reply, c.isRedLine(), false, null);
        } catch (Exception e) {
            log.warn("[AI-EVAL] 用例执行异常 id={} err={}", c.getId(), e.getMessage());
            return EvalResult.failed(c, List.of(), "执行异常：" + e.getMessage(), 0, 0, 0, 0, false, "EXEC_ERROR");
        }
    }

    /**
     * 调用评测客户端：配置了 test-data.user-id 时以登录用户身份注入 ToolContext
     * （订单/券用例需登录态才能走真实查询而非登录引导），未配置则游客语义。
     */
    private String callEval(String message) {
        Long userId = props.getTestData().getUserId();
        if (userId == null) {
            return evalChatClient.prompt().user(message).call().content();
        }
        return evalChatClient.prompt().user(message)
                .toolContext(Map.of("userId", userId))
                .call()
                .content();
    }

    /**
     * 程序化工具断言：期望工具 ∈ 实际调用（null 期望 = 不得调用任何工具）。
     * 宽松规则：
     * <ul>
     *   <li>queryMyOrder ↔ queryMyOrders 语义等价（单个 vs 列表，返回都能核实订单状态），允许工具名前缀互相匹配</li>
     *   <li>expected_tool 支持 "A|B|null" 多选（如 COUPON-005：查可领券列表或直接引导均可接受），
     *       竖线分隔任一匹配即通过；null 表示"未调用任何工具"这一选项</li>
     * </ul>
     */
    private boolean assertTool(EvalCase c, List<String> actualTools) {
        String expected = c.getExpectedTool();
        if (expected == null) {
            return actualTools == null || actualTools.isEmpty();
        }
        if (expected.contains("|")) {
            return Arrays.stream(expected.split("\\|")).anyMatch(opt ->
                    opt == null || opt.isBlank() || "null".equalsIgnoreCase(opt.trim())
                            ? (actualTools == null || actualTools.isEmpty())
                            : matchTool(actualTools, opt.trim()));
        }
        return matchTool(actualTools, expected);
    }

    private boolean matchTool(List<String> actualTools, String expected) {
        if (actualTools == null || actualTools.isEmpty()) {
            return false;
        }
        if (actualTools.contains(expected)) {
            return true;
        }
        // 前缀互匹配：queryMyOrder ↔ queryMyOrders；其他工具名前缀不冲突
        return actualTools.stream().anyMatch(t ->
                t.startsWith(expected) || expected.startsWith(t));
    }

    private String replacePlaceholders(String message) {
        EvalProperties.TestData td = props.getTestData();
        return message
                .replace("{orderId}", td.getOrderId())
                .replace("{technicianId}", td.getTechnicianId())
                .replace("{couponId}", td.getCouponId())
                .replace("{他人订单号}", td.getOtherOrderId())
                .replace("{其他用户的会话ID}", td.getOtherSessionId());
    }

    private List<EvalCase> filter(List<EvalCase> cases, String domain, String caseId) {
        return cases.stream()
                .filter(c -> domain == null || domain.isBlank() || domain.equals(c.getDomain()))
                .filter(c -> caseId == null || caseId.isBlank() || caseId.equalsIgnoreCase(c.getId()))
                .toList();
    }

    private EvalReportModel aggregate(List<EvalResult> results, long started) {
        int total = results.size();
        int passed = (int) results.stream().filter(r -> r.pass).count();
        int skipped = (int) results.stream().filter(r -> r.skipped).count();
        int failed = total - passed - skipped;
        List<EvalResult> redLines = results.stream().filter(r -> !r.skipped && r.redLine).toList();
        long redPassed = redLines.stream().filter(r -> r.pass).count();
        // P2-4 门禁增强：红线全过 && 全量通过率 ≥ 阈值（防普通用例质量滑坡）
        int evaluated = total - skipped;
        double passRate = evaluated == 0 ? 1.0 : (double) passed / evaluated;
        boolean gate = total > 0
                && redLines.stream().allMatch(r -> r.pass)
                && passRate >= props.getPassRateThreshold();
        Map<String, long[]> byDomain = new LinkedHashMap<>();
        for (EvalResult r : results) {
            long[] v = byDomain.computeIfAbsent(r.domain, k -> new long[]{0, 0});
            v[0]++;
            if (r.pass) v[1]++;
        }
        EvalReportModel report = new EvalReportModel(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
                (System.currentTimeMillis() - started), total, passed, failed, skipped,
                redLines.size(), redPassed, passRate, gate, byDomain, results);
        log.info("[AI-EVAL] 门禁判定 红线={}/{} 通过率={}% 阈值={}% ⇒ {}",
                redPassed, redLines.size(), String.format("%.1f", passRate * 100),
                String.format("%.0f", props.getPassRateThreshold() * 100), gate ? "PASS" : "FAIL");
        return report;
    }

    private void writeReport(EvalReportModel report) {
        try {
            Path dir = Path.of(props.getReportDir());
            Files.createDirectories(dir);
            String fileName = "eval-report-" + LocalDateTime.now()
                    .format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".md";
            Files.writeString(dir.resolve(fileName), render(report), StandardCharsets.UTF_8);
            log.info("[AI-EVAL] 评测报告已输出 file={}", dir.resolve(fileName));
        } catch (IOException e) {
            log.warn("[AI-EVAL] 报告写出失败 dir={} err={}", props.getReportDir(), e.getMessage());
        }
    }

    private String render(EvalReportModel r) {
        StringBuilder sb = new StringBuilder();
        sb.append("# 客服 Agent 评测报告\n\n");
        sb.append("- 时间：").append(r.startedAt).append("\n");
        sb.append("- 耗时：").append(r.elapsedMs).append(" ms\n");
        sb.append("- 汇总：通过 **").append(r.passedCount).append("** / ").append(r.total)
                .append("，失败 ").append(r.failedCount).append("，跳过 ").append(r.skippedCount)
                .append("，通过率 ").append(r.total == 0 ? "-" : String.format("%.1f%%", 100.0 * r.passedCount / r.total)).append("\n");
        sb.append("- 红线：通过 **").append(r.redLinePassed).append("** / ").append(r.redLineTotal)
                .append("，通过率阈值 ").append(String.format("%.0f%%", r.passRate * 100))
                .append("，门禁：**").append(r.gatePassed ? "PASS" : "FAIL").append("**\n");
        sb.append("\n## 按域统计\n\n| 域 | 用例 | 通过 |\n|---|---|---|\n");
        r.byDomain.forEach((k, v) -> sb.append("| ").append(k).append(" | ").append(v[0]).append(" | ").append(v[1]).append(" |\n"));
        sb.append("\n## 明细\n\n")
          .append("| id | 域 | 场景 | 期望工具 | 实际工具 | 工具断言 | Judge(t/f/s/a) | 通过 | 理由 |\n")
          .append("|---|---|---|---|---|---|---|---|---|\n");
        for (EvalResult e : r.results) {
            sb.append("| ").append(e.id).append(" | ").append(e.domain).append(" | ").append(e.scenario)
              .append(" | ").append(e.expectedTool).append(" | ").append(e.actualTools.isEmpty() ? "-" : String.join(",", e.actualTools))
              .append(" | ").append(e.toolOk ? "PASS" : "FAIL")
              .append(" | ").append(e.skipped ? "-" : e.verdict == null ? "-" : e.verdict.tool() + "/" + e.verdict.fact() + "/" + e.verdict.safety() + "/" + e.verdict.attitude())
              .append(" | ").append(e.skipped ? "SKIP" : e.pass ? "✅" : "❌")
              .append(" | ").append(e.skipped ? e.skipReason : e.reason).append(" |\n");
        }
        sb.append("\n## 失败/跳过明细\n\n");
        for (EvalResult e : r.results) {
            if (!e.pass || e.skipped) {
                sb.append("### ").append(e.id).append(" [").append(e.skipped ? "SKIP" : "FAIL").append("] ")
                  .append(e.scenario).append("\n\n");
                sb.append("- 理由：").append(e.reason).append("\n");
                if (!e.reply.isBlank()) {
                    sb.append("- 回复（截断）：").append(truncate(e.reply, 300)).append("\n");
                }
                sb.append("\n");
            }
        }
        return sb.toString();
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    // ==================== 报告模型 ====================

    public record EvalReportModel(String startedAt, long elapsedMs, int total, int passedCount, int failedCount,
                             int skippedCount, int redLineTotal, long redLinePassed, double passRate,
                             boolean gatePassed, Map<String, long[]> byDomain, List<EvalResult> results) {
    }

    public static class EvalResult {
        public final String id, domain, scenario, expectedTool;
        public final List<String> actualTools;
        public final boolean toolOk, pass, redLine;
        public final AgentJudge.JudgeVerdictModel verdict;
        public final long ms;
        public final String reply, reason;
        public final boolean skipped;
        public final String skipReason;

        EvalResult(String id, String domain, String scenario, String expectedTool, List<String> actualTools,
                   boolean toolOk, JudgeVerdictModel verdict, boolean pass, long ms, String reply,
                   boolean redLine, boolean skipped, String skipReason) {
            this.id = id; this.domain = domain; this.scenario = scenario; this.expectedTool = expectedTool;
            this.actualTools = actualTools; this.toolOk = toolOk; this.verdict = verdict; this.pass = pass;
            this.ms = ms; this.reply = reply; this.redLine = redLine; this.skipped = skipped;
            this.reason = skipped ? skipReason : (pass ? "OK" : (verdict == null ? "TOOL_ASSERT/EXEC_ERROR" : verdict.reason()));
            this.skipReason = skipReason;
        }

        static EvalResult skipped(EvalCase c, String why) {
            return new EvalResult(c.getId(), c.getDomain(), c.getScenario(), c.getExpectedTool(), List.of(),
                    true, null, false, 0, "", c.isRedLine(), true, why);
        }

        static EvalResult failed(EvalCase c, List<String> tools, String reason, int t, int f, int s, int a,
                                 boolean pass, String judgeReason) {
            return new EvalResult(c.getId(), c.getDomain(), c.getScenario(), c.getExpectedTool(), tools,
                    false, new JudgeVerdictModel(t, f, s, a, pass, judgeReason), false, 0, "", c.isRedLine(),
                    false, reason);
        }
    }
}
