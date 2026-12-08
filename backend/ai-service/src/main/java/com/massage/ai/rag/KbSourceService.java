package com.massage.ai.rag;

import com.massage.ai.mapper.KbChunkMapper;
import com.massage.ai.rag.store.KbVectorStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识库查询服务（管理台）：MySQL ai_kb_chunk 文本权威聚合（SQL 统一收口 KbChunkMapper）
 * + Qdrant collection 统计。Controller 仅鉴权与转发（分层修复）。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class KbSourceService {

    private final KbChunkMapper kbChunkMapper;
    private final KbVectorStore vectorStore;

    /**
     * 已索引文档清单：按 source 聚合 + Qdrant collection 统计（不可达时降级，仅返回 MySQL 侧数据）。
     * 返回 {sources:[{source,chunks,max_seq,sample_text}], totalChunks, collection:{exists,stats}}
     */
    public Map<String, Object> list() {
        List<Map<String, Object>> sources = kbChunkMapper.aggregateBySource();
        long totalChunks = 0;
        for (Map<String, Object> s : sources) {
            totalChunks += ((Number) s.get("chunks")).longValue();
        }
        Map<String, Object> collection = new HashMap<>();
        collection.put("exists", vectorStore.collectionExists());
        collection.put("stats", vectorStore.collectionStats());
        return Map.of("sources", sources, "totalChunks", totalChunks, "collection", collection);
    }

    /** 某来源的全部 chunk 明细：{source, total, items:[{seq_no, chunk_text}]} */
    public Map<String, Object> chunks(String source, int offset, int limit) {
        long total = kbChunkMapper.countBySource(source);
        List<Map<String, Object>> items = kbChunkMapper.pageBySource(source, Math.min(limit, 500), offset);
        Map<String, Object> result = new HashMap<>();
        result.put("source", source);
        result.put("total", total);
        result.put("items", items);
        return result;
    }
}
