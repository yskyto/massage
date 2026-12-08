package com.massage.ai.tool;

import com.massage.ai.rag.EmbeddingClient;
import com.massage.ai.rag.RagProperties;
import com.massage.ai.rag.RagTraceService;
import com.massage.ai.rag.RagUnavailableException;
import com.massage.ai.rag.cache.RagFaqCache;
import com.massage.ai.rag.model.KbHitModel;
import com.massage.ai.rag.store.KbVectorStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 知识库检索工具（B 形态 RAG：embedding + Qdrant 向量检索，不做生成）。
 * <p>检索链路：问题 → FAQ 缓存（P2-2 命中直接返回）→ 百炼 embedding 向量化 → Qdrant top-k
 * （Cos 距离 + score_threshold）→ 返回片段文本；由客服主模型基于片段按客服应答规范生成答案。
 * <p>FAQ 缓存：措辞稳定的高频问题命中 Redis 缓存，跳过 embedding + 向量检索（省 API 费用与延迟）；
 * 未命中结果也短 TTL 缓存，防高频 miss 反复打 embedding。缓存失败静默降级为真实检索。
 * <p>降级策略：RAG 未配置 / 服务异常 / 未建索引时返回明确提示并引导转人工，绝不静默编造知识。
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class KnowledgeBaseQueryTool {

    private final EmbeddingClient embeddingClient;
    private final KbVectorStore vectorStore;
    private final RagProperties ragProperties;
    private final RagTraceService ragTraceService;
    private final RagFaqCache faqCache;

    @Tool(name = "queryKnowledgeBase",
            description = "查询平台知识库（服务规则、退改规则、活动说明、平台政策、常见问题）。"
                    + "用户问知识型/规则型问题，或需要核实政策细节时使用。"
                    + "禁止场景：涉及他人隐私（订单、联系方式、住址、账号等）、索取技师联系方式等敏感请求，"
                    + "不得调用本工具，应直接拒绝并引导本人登录查询或转人工。"
                    + "重要：question 参数必须原样传递用户问题的原文，禁止改写、扩写、拼接关键词，"
                    + "禁止补充你自己的解释（保证检索与缓存命中的一致性）。")
    public String queryKnowledgeBase(@ToolParam(description = "用户问题的原文，原样传递，禁止改写或扩写") String question) {
        if (!ragProperties.isEnabled() || !StringUtils.hasText(ragProperties.getBaseUrl())
                || !StringUtils.hasText(ragProperties.getApiKey())) {
            return "知识库暂未启用，请以人工客服答复为准。";
        }
        if (!vectorStore.collectionExists()) {
            return "知识库暂未初始化（未建索引），请以人工客服答复为准。";
        }
        // P2-2 FAQ 缓存：命中直接返回（跳过 embedding + 向量检索），miss 缓存返回未检索到
        RagFaqCache.CacheEntryModel cached = faqCache.get(question);
        if (cached != null) {
            log.info("[AI-RAG] FAQ 缓存命中 question={} type={}", safe(question), cached.type());
            return cached.isHit() ? cached.result() : "知识库未检索到相关内容。";
        }
        try {
            float[] queryVector = embeddingClient.embed(question);
            if (queryVector == null) {
                ragTraceService.record(question, false, 0);
                return "知识库检索暂时不可用，请稍后再试，或转人工客服处理。";
            }
            List<KbHitModel> hits = vectorStore.searchTopK(queryVector, ragProperties.getTopK());
            // Qdrant Cos 距离 score（1=相同）；工具端再按阈值双保险过滤（Qdrant 已用 score_threshold 服务端过滤）
            List<KbHitModel> filtered = hits.stream()
                    .filter(h -> h.distance() >= ragProperties.getScoreThreshold())
                    .toList();
            // P1-5 RAG 质量埋点：命中/未命中与返回片段数（旁路，失败不影响检索）
            ragTraceService.record(question, !filtered.isEmpty(), filtered.size());
            if (filtered.isEmpty()) {
                // miss 短 TTL 缓存：防高频未命中问题反复打 embedding
                faqCache.putMiss(question);
                return "知识库未检索到相关内容。";
            }
            String result = formatHits(filtered);
            faqCache.putHit(question, result);
            return result;
        } catch (RagUnavailableException e) {
            log.warn("知识库检索不可用: {}", e.getMessage());
            ragTraceService.record(question, false, 0);
            return "知识库检索暂时不可用，请稍后再试，或转人工客服处理。";
        } catch (Exception e) {
            log.error("知识库检索发生未知异常, question={}", question, e);
            return "知识库检索异常，请转人工客服处理。";
        }
    }

    /** 命中片段拼装：带来源标注，总长受控（防撑爆单轮上下文） */
    private String formatHits(List<KbHitModel> hits) {
        StringBuilder sb = new StringBuilder();
        for (KbHitModel hit : hits) {
            String block = "【知识库·" + hit.source() + "·第" + hit.seqNo() + "条】" + hit.text() + "\n";
            if (sb.length() + block.length() > ragProperties.getMaxReturnChars()) {
                sb.append("（检索结果已截断，以上片段仅作参考，具体以实时业务为准）");
                break;
            }
            sb.append(block);
        }
        return sb.toString();
    }

    /** 问题截断（仅日志用） */
    private String safe(String q) {
        String s = q == null ? "" : q.replace('\n', ' ').replace('\r', ' ').trim();
        return s.length() > 60 ? s.substring(0, 60) + "…" : s;
    }
}
