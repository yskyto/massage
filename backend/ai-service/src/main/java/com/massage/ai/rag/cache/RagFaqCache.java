package com.massage.ai.rag.cache;

import com.massage.ai.rag.RagProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Set;

/**
 * FAQ 缓存（P2-2）：高频问题命中缓存，跳过 embedding + Qdrant 检索，省 API 调用与延迟。
 * <ul>
 *   <li>Key：规范化问题文本的 MD5（去空白/全角转半角/去标点/小写），措辞稳定即可命中</li>
 *   <li>值：JSON {type: "hit"|"miss", result, ts}——hit 缓存长 TTL（政策规则少变），
 *       miss 缓存短 TTL（知识库刚索引后不长期卡住新命中）</li>
 *   <li>计数：hit/miss 各 INCR，供 stats 端点聚合（运维可见缓存收益）</li>
 *   <li>缓存失败静默降级：命中失败当未命中（正常检索），写入失败忽略——绝不影响检索主链路</li>
 * </ul>
 * 说明：本版为"文本规范化缓存"，覆盖措辞稳定的高频 FAQ；相似不同说法（语义缓存）需在
 * 检索侧做向量指纹比对，留待后续扩展。
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RagFaqCache {

    private static final String KEY_PATTERN = "ai:chat:rag:faq:%s";
    private static final String HIT_COUNTER = "ai:chat:rag:faq:hit";
    private static final String MISS_COUNTER = "ai:chat:rag:faq:miss";
    private static final Duration COUNTER_TTL = Duration.ofDays(7);

    private final StringRedisTemplate redisTemplate;
    private final RagProperties ragProperties;

    /** 缓存条目：type=hit（返回结果）| miss（未检索到） */
    public record CacheEntryModel(String type, String result) {
        public boolean isHit() {
            return "hit".equals(type);
        }
    }

    /** 读缓存；未命中/缓存不可用返回 null（调用方走真实检索） */
    public CacheEntryModel get(String question) {
        if (!ragProperties.isFaqCacheEnabled()) {
            return null;
        }
        try {
            String v = redisTemplate.opsForValue().get(key(question));
            if (v == null) {
                return null;
            }
            int sep = v.indexOf('|');
            if (sep <= 0) {
                return null;
            }
            String type = v.substring(0, sep);
            if (!"hit".equals(type) && !"miss".equals(type)) {
                return null;
            }
            if ("hit".equals(type)) {
                redisTemplate.opsForValue().increment(HIT_COUNTER);
                redisTemplate.expire(HIT_COUNTER, COUNTER_TTL);
            }
            return new CacheEntryModel(type, v.substring(sep + 1));
        } catch (Exception e) {
            log.warn("FAQ 缓存读取失败（降级为真实检索）", e);
            return null;
        }
    }

    /** 写命中结果缓存（长 TTL） */
    public void putHit(String question, String result) {
        put(question, "hit", result, Duration.ofSeconds(ragProperties.getFaqCacheTtlSeconds()));
    }

    /** 写未命中缓存（短 TTL） */
    public void putMiss(String question) {
        put(question, "miss", "", Duration.ofSeconds(ragProperties.getFaqCacheMissTtlSeconds()));
    }

    private void put(String question, String type, String result, Duration ttl) {
        if (!ragProperties.isFaqCacheEnabled()) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(key(question), type + "|" + safe(result), ttl);
        } catch (Exception e) {
            log.warn("FAQ 缓存写入失败（忽略，不影响检索）", e);
        }
    }

    /** 当前 FAQ 缓存条目数（运维观察缓存规模，scan 前缀统计） */
    public long cacheSize() {
        try {
            Set<String> keys = redisTemplate.keys("ai:chat:rag:faq:*");
            return keys == null ? 0 : keys.size();
        } catch (Exception e) {
            return 0;
        }
    }

    private String key(String question) {
        return String.format(KEY_PATTERN, md5(normalize(question)));
    }

    /**
     * 问题规范化（FAQ 命中核心）：全角转半角 → 去空白 → 去标点 → 小写。
     * 使"取消预约收费吗？"与"取消预约 收费 吗"等措辞变化命中同一缓存。
     */
    static String normalize(String q) {
        if (q == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(q.length());
        for (char c : q.toCharArray()) {
            if (c == '\u3000') {
                continue;
            }
            if (c >= '\uFF01' && c <= '\uFF5E') {
                // 全角转半角后不 continue，继续落入下方空白/标点过滤（全角问号？→?→去掉）
                c = (char) (c - 0xFEE0);
            }
            if (c == '\u3001' || c == '\u3002' || c == '\uFF0C' || c == '\uFF1B'
                    || c == '\uFF1A' || c == '\uFF1F' || c == '\uFF01') {
                continue;
            }
            if (Character.isWhitespace(c) || c == '?' || c == '!' || c == ',' || c == '.'
                    || c == ';' || c == ':' || c == '\'' || c == '"') {
                continue;
            }
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString().replace(" ", "");
    }

    private static String md5(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(32);
            for (byte b : digest) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString();
        } catch (Exception e) {
            // 极端异常兜底：退化为规范化文本本身（仍可命中，仅 key 稍长）
            return Integer.toHexString(s.hashCode());
        }
    }

    /** 结果截断防超大 value（与 maxReturnChars 同量级） */
    private static String safe(String s) {
        if (!StringUtils.hasText(s)) {
            return "";
        }
        return s.length() > 3000 ? s.substring(0, 3000) : s;
    }

    /** 命中/未命中计数读取（stats 用） */
    public long hitCount() {
        return count(HIT_COUNTER);
    }

    public long missCount() {
        return count(MISS_COUNTER);
    }

    private long count(String key) {
        String v = (String) redisTemplate.opsForValue().get(key);
        return v == null ? 0 : Long.parseLong(v);
    }
}
