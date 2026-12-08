package com.massage.ai.rag;

import com.massage.ai.rag.cache.RagFaqCache;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
/**
 * RAG 质量监控（P1-5）：知识库检索旁路埋点 + 统计聚合。
 * <ul>
 *   <li>按天计数：query 总数 / hit 命中数（Redis Hash，TTL 7 天自然过期）</li>
 *   <li>最近明细：最近 500 条检索记录（问题原文/命中/命中数，TTL 7 天）</li>
 *   <li>无命中问题集：去重收集，供定位知识库盲区（周报素材）</li>
 * </ul>
 * 数据源：KnowledgeBaseQueryTool 每次检索调用 record()；stats() 供运维端点聚合。
 * 埋点失败不影响检索主链路（try/catch 静默降级）。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RagTraceService {

    private static final String DAY_PREFIX = "ai:chat:rag:day:";
    private static final String RECENT_KEY = "ai:chat:rag:recent";
    private static final String MISS_KEY = "ai:chat:rag:miss";
    private static final String RECENT_FIELD_TEMPLATE = "%s|%s|%s|%s";

    private static final Duration TTL = Duration.ofDays(7);
    private static final long RECENT_LIMIT = 500;
    private static final long MISS_LIMIT = 200;

    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    private final StringRedisTemplate redisTemplate;
    private final RagFaqCache faqCache;

    /** 检索埋点：hit=true 命中（返回了片段） */
    public void record(String question, boolean hit, int hitCount) {
        try {
            String day = LocalDate.now().format(DAY_FMT);
            String dayKey = DAY_PREFIX + day;
            redisTemplate.opsForHash().increment(dayKey, "query", 1);
            if (hit) {
                redisTemplate.opsForHash().increment(dayKey, "hit", 1);
            }
            redisTemplate.expire(dayKey, TTL);

            String record = String.format(RECENT_FIELD_TEMPLATE,
                    System.currentTimeMillis(), hit, hitCount, safe(question));
            redisTemplate.opsForList().leftPush(RECENT_KEY, record);
            redisTemplate.opsForList().trim(RECENT_KEY, 0, RECENT_LIMIT - 1);
            redisTemplate.expire(RECENT_KEY, TTL);

            if (!hit) {
                redisTemplate.opsForSet().add(MISS_KEY, safe(question));
                if (redisTemplate.opsForSet().size(MISS_KEY) > MISS_LIMIT) {
                    redisTemplate.opsForSet().pop(MISS_KEY);
                }
                redisTemplate.expire(MISS_KEY, TTL);
            }
        } catch (Exception e) {
            log.warn("RAG 质量埋点失败（不影响检索主链路）", e);
        }
    }

    /** 聚合近 7 天命中率 + 最近明细 + 无命中问题 + FAQ 缓存计数（运维端点/周报素材） */
    public RagStats stats() {
        RagStats stats = new RagStats();
        List<DayStat> days = new ArrayList<>(7);
        long totalQuery = 0;
        long totalHit = 0;
        for (int i = 6; i >= 0; i--) {
            String day = LocalDate.now().minusDays(i).format(DAY_FMT);
            String dayKey = DAY_PREFIX + day;
            long query = count(dayKey, "query");
            long hit = count(dayKey, "hit");
            totalQuery += query;
            totalHit += hit;
            DayStat ds = new DayStat();
            ds.setDay(day);
            ds.setQuery(query);
            ds.setHit(hit);
            ds.setHitRate(query == 0 ? null : (double) hit / query);
            days.add(ds);
        }
        stats.setDays(days);
        stats.setTotalQuery(totalQuery);
        stats.setTotalHit(totalHit);
        stats.setTotalHitRate(totalQuery == 0 ? null : (double) totalHit / totalQuery);
        // P2-2 FAQ 缓存计数（运维可见缓存收益：命中数 / 未命中数 / 当前缓存规模）
        stats.setFaqCacheHits(faqCache.hitCount());
        stats.setFaqCacheMisses(faqCache.missCount());
        stats.setFaqCacheSize(faqCache.cacheSize());

        List<RecentRecord> recent = new ArrayList<>();
        List<String> list = redisTemplate.opsForList().range(RECENT_KEY, 0, 49);
        if (list != null) {
            for (String line : list) {
                String[] p = line.split("\\|", 4);
                if (p.length < 4) {
                    continue;
                }
                RecentRecord r = new RecentRecord();
                r.setTime(LocalDateTime.ofInstant(
                        java.time.Instant.ofEpochMilli(Long.parseLong(p[0])),
                        java.time.ZoneId.systemDefault()).format(TIME_FMT));
                r.setHit(Boolean.parseBoolean(p[1]));
                r.setHitCount(Integer.parseInt(p[2]));
                r.setQuestion(p[3]);
                recent.add(r);
            }
        }
        stats.setRecent(recent);
        stats.setMissQuestions(new ArrayList<>(redisTemplate.opsForSet().members(MISS_KEY) == null
                ? List.of() : redisTemplate.opsForSet().members(MISS_KEY)));
        return stats;
    }

    private long count(String dayKey, String field) {
        String v = (String) redisTemplate.opsForHash().get(dayKey, field);
        return v == null ? 0 : Long.parseLong(v);
    }

    /** 问题原文清洗：去换行/截断，防日志/存储污染 */
    private String safe(String q) {
        String s = q == null ? "" : q.replace('\n', ' ').replace('\r', ' ').trim();
        return s.length() > 100 ? s.substring(0, 100) + "…" : s;
    }

    // ==================== 统计结果 VO ====================

    @Data
    public static class RagStats {
        private List<DayStat> days;
        private long totalQuery;
        private long totalHit;
        private Double totalHitRate;
        private List<RecentRecord> recent;
        private List<String> missQuestions;
        /** P2-2 FAQ 缓存计数 */
        private long faqCacheHits;
        private long faqCacheMisses;
        private long faqCacheSize;
    }

    @Data
    public static class DayStat {
        private String day;
        private long query;
        private long hit;
        private Double hitRate;
    }

    @Data
    public static class RecentRecord {
        private String time;
        private boolean hit;
        private int hitCount;
        private String question;
    }
}
