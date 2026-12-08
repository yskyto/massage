package com.massage.ai.rag.store.qdrant;

import com.massage.ai.rag.RagProperties;
import com.massage.ai.rag.RagUnavailableException;
import com.massage.ai.rag.model.IndexedChunkModel;
import com.massage.ai.rag.model.KbHitModel;
import com.massage.ai.rag.store.KbVectorStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 客服知识库向量存储（Qdrant 实现，store-type=qdrant 时装配）：
 * <ul>
 *   <li>向量与文本 payload：Qdrant collection（默认 ai_kb_vec，Cos 距离），
 *       payload = {source, seq_no, text}，检索一次拿全（with_payload）</li>
 *   <li>point id：MD5("{source}#{seqNo}") 前 8 字节取正（稳定、幂等 upsert 覆盖）</li>
 *   <li>索引幂等：deleteBySource（Qdrant 按 source 过滤删除）+ upsertVectors（全量覆盖），
 *       顺序由 KbIndexService 编排；MySQL chunk 文本双写也在编排层（KbChunkMapper），本类只碰向量库</li>
 *   <li>检索：POST /collections/{name}/points/search，vector + limit(top-k) + score_threshold(0.6)
 *       + with_payload，服务端过滤低分；阈值语义：Cos 距离 score（1=相同 0=正交 -1=相反），
 *       工具端再按阈值双保险</li>
 *   <li>HTTP：REST API（本地 6333），无 Redis/Lettuce 协议层兼容问题；显式超时</li>
 * </ul>
 * <p><b>构造注入说明</b>：RestClient 在构造器中创建并以 final 字段持有（Spring 单例 Bean）——
 * 无状态、创建成本低，无需懒加载/DCL；final 字段构造完成后由 JMM 保证对所有线程可见，不引入 synchronized。
 * <p><b>取舍说明（有意为之，勿随手引 Spring AI Qdrant starter 替换）</b>：
 * 本类用 RestClient 手写 Qdrant REST 调用，而非 spring-ai-qdrant 向量库模块，原因：
 * ① 本项目向量库版本随百炼 embedding 维度/评分口径演进，手写层薄、升级受控；
 * ② 需要按 source 幂等重建 + collection 管理 + 管理台统计，官方 starter 语义（纯文档增删查）覆盖不了；
 * ③ 检索后处理（阈值双保险 + 文本截断）已在工具层完成，不需要框架层 VectorStore 抽象。
 * 若未来引入 Spring AI 向量库统一抽象，需同时迁移 KbIndexService 的幂等删除/双写语义，属于一次性架构决策。
 * <p>生产切 Milvus：实现 {@link KbVectorStore} 接口（MilvusVectorStore），配置 store-type=milvus 即可，上层零改动。</p>
 */
@Component
@Slf4j
@ConditionalOnProperty(prefix = "massage.ai.rag", name = "store-type", havingValue = "qdrant", matchIfMissing = true)
public class QdrantVectorStore implements KbVectorStore {

    private static final String ELEMENT_SEPARATOR = "#";
    private static final int UPSERT_BATCH = 64;

    private final RagProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public QdrantVectorStore(RagProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getConnectTimeoutMillis());
        requestFactory.setReadTimeout(properties.getReadTimeoutMillis());
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    @Override
    public void ensureSchema(int dimension) {
        if (collectionExists()) {
            return;
        }
        Map<String, Object> body = Map.of("vectors", Map.of("size", dimension, "distance", "Cosine"));
        try {
            ResponseEntity<String> resp = restClient.put()
                    .uri(collUri())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toEntity(String.class);
            if (!resp.getStatusCode().is2xxSuccessful()) {
                throw new RagUnavailableException("Qdrant 建 collection 失败: " + resp.getStatusCode());
            }
            log.info("Qdrant collection 已创建: {} dim={}", collectionName(), dimension);
        } catch (RagUnavailableException e) {
            throw e;
        } catch (Exception e) {
            throw new RagUnavailableException("Qdrant 建 collection 异常: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean collectionExists() {
        try {
            ResponseEntity<String> resp = restClient.get().uri(collUri()).retrieve().toEntity(String.class);
            return resp.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public Map<String, Object> collectionStats() {
        try {
            ResponseEntity<String> resp = restClient.get().uri(collUri()).retrieve().toEntity(String.class);
            if (!resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null) {
                return null;
            }
            JsonNode result = objectMapper.readTree(resp.getBody()).path("result");
            if (!result.isObject()) {
                return null;
            }
            Map<String, Object> stats = new HashMap<>();
            stats.put("points", result.path("points_count").asLong(0));
            stats.put("dimension", result.path("config").path("params").path("vectors").path("size").asInt(0));
            return stats;
        } catch (Exception e) {
            log.warn("Qdrant collection 统计失败: {}", e.getMessage());
            return null;
        }
    }

    @Override
    public void deleteBySource(String source) {
        Map<String, Object> body = Map.of("filter",
                Map.of("must", List.of(Map.of("key", "source", "match", Map.of("value", source)))));
        try {
            ResponseEntity<String> resp = restClient.post()
                    .uri(collUri() + "/points/delete?wait=true")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toEntity(String.class);
            if (!resp.getStatusCode().is2xxSuccessful()) {
                log.warn("Qdrant 删除旧数据非 2xx: {} source={}", resp.getStatusCode(), source);
            }
        } catch (Exception e) {
            log.warn("Qdrant 删除旧数据失败: {} source={}", e.getMessage(), source);
        }
    }

    @Override
    public void upsertVectors(List<IndexedChunkModel> chunks) {
        for (int i = 0; i < chunks.size(); i += UPSERT_BATCH) {
            List<IndexedChunkModel> batch = chunks.subList(i, Math.min(i + UPSERT_BATCH, chunks.size()));
            upsertBatch(batch);
        }
    }

    @Override
    public List<KbHitModel> searchTopK(float[] queryVector, int k) {
        Map<String, Object> body = new HashMap<>();
        body.put("vector", vectorToList(queryVector));
        body.put("limit", k);
        body.put("score_threshold", properties.getScoreThreshold());
        body.put("with_payload", true);

        ResponseEntity<String> response;
        try {
            response = restClient.post()
                    .uri(collUri() + "/points/search")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toEntity(String.class);
        } catch (Exception e) {
            log.warn("Qdrant 检索失败（服务未就绪或未建 collection）: {}", e.getMessage());
            return List.of();
        }
        if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            log.warn("Qdrant 检索非 2xx: {}", response.getStatusCode());
            return List.of();
        }
        return parseSearchResult(response.getBody());
    }

    // ---------- 内部 ----------

    private void upsertBatch(List<IndexedChunkModel> batch) {
        List<Map<String, Object>> points = new ArrayList<>(batch.size());
        for (IndexedChunkModel chunk : batch) {
            Map<String, Object> point = new HashMap<>();
            point.put("id", pointId(chunk.source(), chunk.seqNo()));
            point.put("vector", vectorToList(chunk.vector()));
            Map<String, Object> payload = new HashMap<>();
            payload.put("source", chunk.source());
            payload.put("seq_no", chunk.seqNo());
            payload.put("text", chunk.text());
            point.put("payload", payload);
            points.add(point);
        }
        Map<String, Object> body = Map.of("points", points);
        ResponseEntity<String> resp = restClient.put()
                .uri(collUri() + "/points?wait=true")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toEntity(String.class);
        if (!resp.getStatusCode().is2xxSuccessful()) {
            throw new RagUnavailableException("Qdrant upsert 失败: " + resp.getStatusCode());
        }
    }

    /** search 响应解析：result: [{id, score, payload:{source,seq_no,text}}] */
    private List<KbHitModel> parseSearchResult(String body) {
        List<KbHitModel> hits = new ArrayList<>();
        try {
            JsonNode result = objectMapper.readTree(body).path("result");
            if (!result.isArray()) {
                return hits;
            }
            for (JsonNode item : result) {
                JsonNode payload = item.path("payload");
                String source = payload.path("source").asText("");
                int seqNo = payload.path("seq_no").asInt(-1);
                String text = payload.path("text").asText("");
                double score = item.path("score").asDouble(0.0);
                if (!source.isEmpty() && seqNo >= 0 && !text.isEmpty()) {
                    hits.add(new KbHitModel(source, seqNo, text, score));
                }
            }
        } catch (Exception e) {
            log.error("Qdrant 检索响应解析失败: {}", body, e);
        }
        return hits;
    }

    /** 稳定 point id：MD5("{source}#{seqNo}") 前 8 字节 → 正 long（幂等 upsert 覆盖） */
    private long pointId(String source, int seqNo) {
        try {
            MessageDigest md5 = MessageDigest.getInstance("MD5");
            byte[] digest = md5.digest((source + ELEMENT_SEPARATOR + seqNo).getBytes(StandardCharsets.UTF_8));
            return ByteBuffer.wrap(digest, 0, 8).getLong() & Long.MAX_VALUE;
        } catch (Exception e) {
            throw new IllegalStateException("point id 计算失败", e);
        }
    }

    private List<Float> vectorToList(float[] vector) {
        List<Float> list = new ArrayList<>(vector.length);
        for (float v : vector) {
            list.add(v);
        }
        return list;
    }

    private String collectionName() {
        return properties.getQdrantCollection();
    }

    private String collUri() {
        return properties.getQdrantBaseUrl() + "/collections/" + collectionName();
    }
}
