package com.massage.ai.service.cost;

import com.massage.ai.config.CostProperties;
import com.massage.ai.telemetry.ChatTrace;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * token 成本账单（P2-3）：
 * <ul>
 *   <li>每轮对话完成后（含主/备模型各自用量）按天聚合到 Redis Hash：
 *       key = ai:chat:cost:day:{yyyyMMdd}，字段 = 模型名 → "prompt|completion|cost(厘)"；
 *       另记请求数（req）与回复来源计数（src:PRIMARY/FALLBACK/RULE）</li>
 *   <li>明细：ai:chat:cost:recent 保留最近 200 条（TTL 7 天），字段 = 时间|会话|模型|来源|p|c|成本厘</li>
 *   <li>成本 = Σ(单价 × token / 1e6)，内部用"厘"（0.001 元）整数累加避免浮点误差，输出转元保留 3 位</li>
 *   <li>埋点失败绝不影响主链路（同 ChatTraceRecorder 约定）</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CostBillService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String DAY_KEY = "ai:chat:cost:day:%s";
    private static final String RECENT_KEY = "ai:chat:cost:recent";
    private static final long MAX_RECENT = 200;
    private static final long TTL_DAYS_SECONDS = 7L * 24 * 3600;

    private final StringRedisTemplate redisTemplate;
    private final CostProperties costProperties;

    @Value("${massage.ai.chat.memory.key-prefix:ai:chat:}")
    private String keyPrefix;

    /** 记录一轮对话的 token 成本（主/备模型分别计费） */
    public void record(ChatTrace trace) {
        try {
            String day = LocalDate.now().format(DAY);
            String dayKey = keyPrefix + String.format(DAY_KEY, day);
            List<String> recent = new ArrayList<>();

            recordStage(dayKey, recent, trace, trace.getPrimary(), trace.getReplySource());
            if (trace.getFallback() != null) {
                recordStage(dayKey, recent, trace, trace.getFallback(), trace.getReplySource());
            }

            // 请求计数 + 来源分布
            redisTemplate.opsForHash().increment(dayKey, "req", 1);
            redisTemplate.opsForHash().increment(dayKey, "src:" + safe(trace.getReplySource()), 1);
            redisTemplate.expire(dayKey, Duration.ofSeconds(costProperties.getRetainDays() * 24L * 3600));

            if (!recent.isEmpty()) {
                redisTemplate.opsForList().leftPushAll(RECENT_KEY, recent);
                redisTemplate.opsForList().trim(RECENT_KEY, 0, MAX_RECENT - 1);
                redisTemplate.expire(RECENT_KEY, Duration.ofSeconds(TTL_DAYS_SECONDS));
            }
        } catch (Exception e) {
            log.error("成本账单记录失败（不影响主链路）conversationId={}", trace.getConversationId(), e);
        }
    }

    private void recordStage(String dayKey, List<String> recent, ChatTrace trace,
                             ChatTrace.Stage stage, String source) {
        if (stage == null || stage.getUsage() == null) {
            return;
        }
        String model = safe(stage.getModel());
        int prompt = nvl(stage.getUsage().getPromptTokens());
        int completion = nvl(stage.getUsage().getCompletionTokens());
        long costLi = estimateCostLi(model, prompt, completion);

        String field = model;
        redisTemplate.opsForHash().increment(dayKey, field + ":prompt", prompt);
        redisTemplate.opsForHash().increment(dayKey, field + ":completion", completion);
        redisTemplate.opsForHash().increment(dayKey, field + ":cost", costLi);

        recent.add(MINUTE.format(java.time.LocalDateTime.now())
                + "|" + shortConv(trace.getConversationId())
                + "|" + model + "|" + safe(source)
                + "|" + prompt + "|" + completion + "|" + costLi);
    }

    /** 估算成本（厘，0.001 元）：输入/输出分开计价，四舍五入到厘 */
    private long estimateCostLi(String model, int prompt, int completion) {
        CostProperties.ModelPrice price = costProperties.priceOf(model);
        double li = price.getInput() * prompt / 1e6 * 1000
                + price.getOutput() * completion / 1e6 * 1000;
        return Math.round(li);
    }

    /** 近 N 天聚合摘要（按天），供运营看板 */
    public List<DaySummary> summary(int days) {
        List<DaySummary> list = new ArrayList<>();
        for (int i = days - 1; i >= 0; i--) {
            String day = LocalDate.now().minusDays(i).format(DAY);
            String dayKey = keyPrefix + String.format(DAY_KEY, day);
            Map<Object, Object> entries = redisTemplate.opsForHash().entries(dayKey);
            DaySummary s = new DaySummary();
            s.setDay(day);
            long req = 0, prompt = 0, completion = 0, costLi = 0;
            for (Map.Entry<Object, Object> e : entries.entrySet()) {
                String field = e.getKey().toString();
                long v = Long.parseLong(e.getValue().toString());
                if ("req".equals(field)) {
                    req = v;
                } else if (field.startsWith("src:")) {
                    s.getSource().put(field.substring(4), v);
                } else if (field.endsWith(":prompt")) {
                    prompt += v;
                } else if (field.endsWith(":completion")) {
                    completion += v;
                } else if (field.endsWith(":cost")) {
                    costLi += v;
                }
            }
            s.setRequests(req);
            s.setPromptTokens(prompt);
            s.setCompletionTokens(completion);
            s.setTotalTokens(prompt + completion);
            s.setCostLi(costLi);
            s.setEstimatedCostYuan(costLi / 1000.0);
            list.add(s);
        }
        return list;
    }

    /** 最近明细（解析出的可读结构） */
    public List<RecentBill> recent(int limit) {
        List<String> raw = redisTemplate.opsForList().range(RECENT_KEY, 0, Math.max(limit - 1, 0));
        List<RecentBill> list = new ArrayList<>();
        if (raw == null) {
            return list;
        }
        for (String line : raw) {
            String[] p = line.split("\\|");
            if (p.length < 7) {
                continue;
            }
            RecentBill b = new RecentBill();
            b.setTime(p[0]);
            b.setConversationId(p[1]);
            b.setModel(p[2]);
            b.setSource(p[3]);
            b.setPromptTokens(Integer.parseInt(p[4]));
            b.setCompletionTokens(Integer.parseInt(p[5]));
            b.setCostLi(Long.parseLong(p[6]));
            b.setCostYuan(b.getCostLi() / 1000.0);
            list.add(b);
        }
        return list;
    }

    private static int nvl(Integer v) {
        return v == null ? 0 : v;
    }

    private static String safe(String s) {
        return s == null ? "unknown" : s;
    }

    private static String shortConv(String id) {
        return id == null ? "-" : (id.length() > 12 ? id.substring(0, 12) : id);
    }

    /** 按天摘要（VO） */
    @lombok.Data
    public static class DaySummary {
        private String day;
        private long requests;
        private long promptTokens;
        private long completionTokens;
        private long totalTokens;
        /** 成本（厘，0.001 元） */
        private long costLi;
        private double estimatedCostYuan;
        private Map<String, Long> source = new java.util.HashMap<>();
    }

    /** 最近明细行（VO） */
    @lombok.Data
    public static class RecentBill {
        private String time;
        private String conversationId;
        private String model;
        private String source;
        private int promptTokens;
        private int completionTokens;
        /** 成本（厘，0.001 元） */
        private long costLi;
        private double costYuan;
    }
}
