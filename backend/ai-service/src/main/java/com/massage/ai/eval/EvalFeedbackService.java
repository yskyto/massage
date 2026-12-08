package com.massage.ai.eval;

import com.massage.ai.eval.AgentEvalService.EvalResult;
import com.massage.ai.rag.RagTraceService;
import com.massage.ai.state.DialogueStateManager;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 评测集反哺（P1-6）：聚合三个来源生成"建议补充 golden case 清单"，
 * 供每两周执行"差评/转人工 → 补 case"闭环（人工审核后补进 golden-set.yaml，防评测过拟合）：
 * <ol>
 *   <li>FAIL_CASE：最近评测失败用例（覆盖缺口/规则漂移的直接证据）</li>
 *   <li>MISS_KNOWLEDGE：RAG 无命中问题（知识库盲区 → 先补文档，再补知识问答用例）</li>
 *   <li>ESCALATION：最近转人工规模（高于基线说明 Agent 处理不了的高频诉求 → 优先补场景用例）</li>
 * </ol>
 * 输出按优先级排序：转人工高频 > RAG 盲区 > 评测 FAIL。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EvalFeedbackService {

    private final EvalTaskManager taskManager;
    private final RagTraceService ragTraceService;
    private final DialogueStateManager dialogueStateManager;

    /** 聚合反哺清单 */
    public FeedbackReport build() {
        List<FeedbackItem> items = new ArrayList<>();

        // 1) 最近评测 FAIL 用例
        var status = taskManager.status();
        if (status.lastReport() != null) {
            for (EvalResult r : status.lastReport().results()) {
                if (!r.pass && !r.skipped) {
                    items.add(new FeedbackItem("FAIL_CASE", r.id, r.scenario,
                            "评测失败：" + r.reason + "（期望工具=" + r.expectedTool + "，实际=" + r.actualTools + "）",
                            "补入 golden-set.yaml：按失败原因修正期望或补充回归用例", 3));
                }
            }
        }

        // 2) RAG 无命中问题（知识库盲区，取 Top 10）
        int missCount = 0;
        for (String q : ragTraceService.stats().getMissQuestions()) {
            if (missCount++ >= 10) {
                break;
            }
            items.add(new FeedbackItem("MISS_KNOWLEDGE", "RAG-" + missCount, q,
                    "知识库未命中该问题 → 先补知识库文档，再补知识问答 golden case（期望调用 queryKnowledgeBase）",
                    "新增知识库条目 + golden case", 2));
        }

        // 3) 最近 7 天转人工规模
        long escalations7d = dialogueStateManager.escalationCount7Days();
        items.add(new FeedbackItem("ESCALATION", "ESC-7D", "最近 7 天转人工 " + escalations7d + " 次",
                "转人工高于基线说明 Agent 无法处理的高频诉求 → 抽取这些会话的对话，提炼为补场景用例",
                "从转人工会话抽取对话 → 补 golden case（重点：退款/投诉/纠纷域）",
                escalations7d >= 10 ? 1 : 4));

        // 优先级排序：1 > 2 > 3（转人工高频优先）
        items.sort((a, b) -> Integer.compare(a.getPriority(), b.getPriority()));
        return new FeedbackReport(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
                items.size(), items);
    }

    /** 反哺清单 VO */
    @Data
    public static class FeedbackReport {
        private final String generatedAt;
        private final int total;
        private final List<FeedbackItem> items;
    }

    @Data
    public static class FeedbackItem {
        private final String type;      // FAIL_CASE / MISS_KNOWLEDGE / ESCALATION
        private final String source;    // 用例 id / 问题 / 统计口径
        private final String sample;    // 样例输入或现象
        private final String gap;       // 缺口说明
        private final String action;    // 建议动作
        private final int priority;     // 1=最高
    }
}
