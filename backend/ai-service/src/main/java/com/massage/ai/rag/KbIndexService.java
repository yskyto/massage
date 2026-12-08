package com.massage.ai.rag;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.massage.ai.controller.rag.KbIndexController;
import com.massage.ai.entity.KbChunkEntity;
import com.massage.ai.mapper.KbChunkMapper;
import com.massage.ai.rag.model.IndexedChunkModel;
import com.massage.ai.rag.store.KbVectorStore;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 客服知识库索引服务（离线侧，编排层）：
 * <ol>
 *   <li>维度探测：embed 一条样例 → 拿模型真实向量维度 → 动态建 collection（不写死维度）</li>
 *   <li>切 chunk：段落优先，超长按固定窗口 + 重叠切分（粗切，上线可换语义切分）</li>
 *   <li>批量 embedding（≤10/批）→ 事务内重建该 source：
 *       向量库删旧（{@link KbVectorStore#deleteBySource}）→ MySQL chunk 文本删旧写新（KbChunkMapper，权威/审计）
 *       → 向量库全量 upsert（{@link KbVectorStore#upsertVectors}）</li>
 * </ol>
 * <p>MySQL 双写收口于本类：任何向量库实现（Qdrant/Milvus）都只负责向量侧，双写逻辑不重复。
 * 触发方式：运营端点 POST /ai/kb/index（生产应由后台/定时任务触发，见 KbIndexController）。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class KbIndexService {

    private final EmbeddingClient embeddingClient;
    private final KbVectorStore vectorStore;
    private final RagProperties properties;
    private final KbChunkMapper kbChunkMapper;

    /** 索引内置最小示例知识库（链路验证用，上线替换为真实运营文档） */
    public IndexResultModel indexSample() {
        String text;
        try {
            text = new String(new ClassPathResource("knowledge/sample_kb.txt")
                    .getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RagUnavailableException("示例知识库读取失败", e);
        }
        return indexDocument("示例知识库(链路验证用)", text);
    }

    /** 索引一份文档（生产接入：传入 source 与全文） */
    @Transactional
    public IndexResultModel indexDocument(String source, String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("知识库文档内容为空: " + source);
        }
        // 1. 维度探测 → 建 collection
        float[] probe = embeddingClient.embed("维度探测样例文本");
        if (probe == null || probe.length == 0) {
            throw new RagUnavailableException("embedding 维度探测失败（检查 RAG key/地址/模型名）");
        }
        vectorStore.ensureSchema(probe.length);
        // 2. 切 chunk
        List<String> chunks = chunk(text, properties.getChunkSize(), properties.getChunkOverlap());
        if (chunks.isEmpty()) {
            throw new IllegalArgumentException("知识库文档切分后为空: " + source);
        }
        // 3. 批量 embedding + 组装
        List<IndexedChunkModel> indexed = new ArrayList<>(chunks.size());
        for (int i = 0; i < chunks.size(); i += 10) {
            List<String> batch = chunks.subList(i, Math.min(i + 10, chunks.size()));
            List<float[]> vectors = embeddingClient.embedBatch(batch);
            for (int j = 0; j < batch.size(); j++) {
                indexed.add(new IndexedChunkModel(source, i + j, batch.get(j), vectors.get(j)));
            }
        }
        // 4. 幂等重建：向量库删旧 → MySQL 文本删旧写新（权威/审计）→ 向量库全量 upsert
        vectorStore.deleteBySource(source);
        kbChunkMapper.delete(Wrappers.<KbChunkEntity>lambdaQuery()
                .eq(KbChunkEntity::getSource, source));
        for (IndexedChunkModel chunk : indexed) {
            KbChunkEntity entity = new KbChunkEntity();
            entity.setSource(source);
            entity.setSeqNo(chunk.seqNo());
            entity.setChunkText(chunk.text());
            kbChunkMapper.insert(entity);
        }
        vectorStore.upsertVectors(indexed);
        log.info("客服知识库索引完成: source={} chunks={} dim={}", source, indexed.size(),
                probe.length);
        return new IndexResultModel(source, indexed.size(), probe.length, kbChunkMapper.mysqlVersion());
    }

    /**
     * 粗切：按段落（空行分隔）分段，段超窗口再按固定窗口+重叠切。
     * 中文按字符切（不破坏词义的最小代价）；生产建议换标题层级语义切分。
     */
    static List<String> chunk(String text, int size, int overlap) {
        List<String> out = new ArrayList<>();
        String[] paragraphs = text.split("\\n\\s*\\n");
        for (String paragraph : paragraphs) {
            String p = paragraph.trim();
            if (p.isEmpty()) {
                continue;
            }
            if (p.length() <= size) {
                out.add(p);
                continue;
            }
            int start = 0;
            while (start < p.length()) {
                int end = Math.min(start + size, p.length());
                out.add(p.substring(start, end));
                if (end >= p.length()) {
                    break;
                }
                start = Math.max(end - overlap, start + 1);
            }
        }
        return out;
    }

    public record IndexResultModel(String source, int chunks, int dimension, String mysqlVersion) {
    }
}
