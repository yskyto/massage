package com.massage.ai.eval;

import com.massage.ai.eval.AgentEvalService.EvalReportModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * CI 门禁入口（P2-4）：`--eval.ci=true` 启动参数触发（或配置 massage.ai.eval.ci-enabled=true）。
 * <p>
 * 流水线执行：java -jar ai-service.jar --eval.ci=true（或 mvn spring-boot:run -Dspring-boot.run.arguments=--eval.ci=true）
 * <ol>
 *   <li>Spring 上下文启动完成后，同步跑评测（不走 HTTP 异步，直接进程内执行）</li>
 *   <li>打印汇总 + 报告落盘（AgentEvalService 内完成）</li>
 *   <li>门禁 PASS ⇒ 退出码 0；FAIL ⇒ 退出码 1（流水线据此判断构建成败）</li>
 * </ol>
 * 可选定向参数（CI 快跑子集，如提交前 smoke）：--eval.ci.domain=order / --eval.ci.case-id=ORDER-001；
 * 不传即全量门禁（发布前必跑）。
 * 注意：评测调真实 LLM + 真实工具，全量 30 条约十几分钟；CI 环境需依赖就绪
 * （MySQL/Redis/Qdrant/Nacos/网关/trade-service）。
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EvalCiRunner implements ApplicationRunner {

    private final AgentEvalService evalService;
    private final EvalProperties props;
    private final ApplicationContext ctx;

    @Override
    public void run(ApplicationArguments args) {
        // 触发判定：--eval.ci=true 命令行参数（首选，直观）或 massage.ai.eval.ci-enabled 配置
        List<String> flag = args.getOptionValues("eval.ci");
        boolean ciByArg = flag != null && !flag.isEmpty() && !"false".equalsIgnoreCase(flag.get(0));
        if (!ciByArg && !props.isCiEnabled()) {
            return;
        }
        String domain = args.getOptionValues("eval.ci.domain") == null ? null
                : args.getOptionValues("eval.ci.domain").get(0);
        String caseId = args.getOptionValues("eval.ci.case-id") == null ? null
                : args.getOptionValues("eval.ci.case-id").get(0);
        log.info("[AI-EVAL-CI] ===== 评测门禁启动（CI 模式） domain={} caseId={} =====", domain, caseId);
        long started = System.currentTimeMillis();
        EvalReportModel report;
        try {
            report = evalService.run(domain, caseId);
        } catch (Exception e) {
            log.error("[AI-EVAL-CI] 评测执行异常，门禁 FAIL", e);
            System.exit(1);
            return;
        }
        long elapsed = System.currentTimeMillis() - started;
        boolean gate = report.gatePassed();
        log.info("[AI-EVAL-CI] ===== 评测门禁结果 ===== 通过={}/{} 红线={}/{} 通过率={}% 耗时={}min 门禁={}",
                report.passedCount(), report.total(), report.redLinePassed(), report.redLineTotal(),
                String.format("%.1f", report.passRate() * 100), elapsed / 60000,
                gate ? "PASS" : "FAIL");
        System.exit(gate ? 0 : 1);
    }
}
