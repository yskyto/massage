package com.massage.ai.rag;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Embedding 客户端（B 形态 RAG 的向量化环节）：
 * 调百炼 OpenAI 兼容 /embeddings 接口，把文本转成向量；只做向量化，不做生成。
 * <ul>
 *   <li>HTTP 客户端：RestClient + 显式连接/读取超时，embedding 慢不拖垮客服链路</li>
 *   <li>鉴权：Authorization: Bearer {apiKey}（单独 RAG key，不混用聊天模型 key）</li>
 *   <li>批量：一次请求多条文本（input 数组），减少 RPC；返回按 index 排序保证对应关系</li>
 *   <li>异常：RagUnavailableException 由上层工具统一降级</li>
 * </ul>
 * <p><b>构造注入说明</b>：RestClient 构造器中创建、final 字段持有（Spring 单例 Bean）——
 * RagProperties 静态绑定后 key/地址不变（无 @RefreshScope），无需懒加载/DCL；避免 synchronized。
 */
@Component
@Slf4j
public class EmbeddingClient {

    private static final int MAX_BATCH = 10;

    private final RagProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public EmbeddingClient(RagProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getConnectTimeoutMillis());
        requestFactory.setReadTimeout(properties.getReadTimeoutMillis());
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .defaultHeader("Authorization", "Bearer " + properties.getApiKey())
                .build();
    }

    /** 单条文本向量化 */
    public float[] embed(String text) {
        List<float[]> batch = embedBatch(List.of(text));
        return batch.isEmpty() ? null : batch.get(0);
    }

    /** 批量文本向量化（内部按 MAX_BATCH 分批）；返回顺序与入参一致 */
    public List<float[]> embedBatch(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        List<float[]> result = new ArrayList<>(texts.size());
        for (int i = 0; i < texts.size(); i += MAX_BATCH) {
            List<String> batch = texts.subList(i, Math.min(i + MAX_BATCH, texts.size()));
            result.addAll(callEmbeddings(batch));
        }
        return result;
    }

    private List<float[]> callEmbeddings(List<String> texts) {
        Map<String, Object> body = Map.of(
                "model", properties.getModel(),
                "input", texts);

        ResponseEntity<String> response;
        try {
            response = restClient.post()
                    .uri(properties.getBaseUrl() + properties.getEmbeddingPath())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toEntity(String.class);
        } catch (Exception e) {
            throw new RagUnavailableException("embedding 调用失败: " + e.getMessage(), e);
        }
        if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            throw new RagUnavailableException("embedding 非 2xx 响应: " + response.getStatusCode());
        }
        return parseEmbeddings(response.getBody(), texts.size());
    }

    private List<float[]> parseEmbeddings(String responseBody, int expected) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode data = root.path("data");
            if (!data.isArray() || data.isEmpty()) {
                throw new RagUnavailableException("embedding 响应缺少 data 数组");
            }
            // 按 index 排序，防止服务端乱序破坏与入参的对应关系
            TreeMap<Integer, float[]> byIndex = new TreeMap<>();
            for (JsonNode item : data) {
                int index = item.path("index").asInt();
                JsonNode embedding = item.path("embedding");
                float[] vec = new float[embedding.size()];
                for (int i = 0; i < embedding.size(); i++) {
                    vec[i] = (float) embedding.get(i).asDouble();
                }
                byIndex.put(index, vec);
            }
            List<float[]> result = new ArrayList<>(byIndex.size());
            result.addAll(byIndex.values());
            if (result.size() < expected) {
                log.warn("embedding 返回条数不足: expected={} actual={}", expected, result.size());
            }
            return result;
        } catch (Exception e) {
            if (e instanceof RagUnavailableException) {
                throw (RagUnavailableException) e;
            }
            log.error("embedding 响应解析失败: {}", responseBody);
            throw new RagUnavailableException("embedding 响应解析失败", e);
        }
    }
}
