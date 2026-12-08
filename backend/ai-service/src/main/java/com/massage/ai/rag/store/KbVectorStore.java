package com.massage.ai.rag.store;

import com.massage.ai.rag.model.IndexedChunkModel;
import com.massage.ai.rag.model.KbHitModel;

import java.util.List;
import java.util.Map;

/**
 * 知识库向量存储接口（存储适配器）：业务语义最小集，不暴露任何向量库专有概念。
 * <p><b>为什么自建接口而不是直接依赖 Qdrant/Milvus 实现</b>：本地用 Qdrant（REST）、生产计划切 Milvus（gRPC），
 * 两者协议完全不同（检索过滤/相似度度量/建 collection 参数）。上层（索引编排、检索工具、管理台统计）
 * 只依赖本接口，切换向量库 = 新增一个实现类 + 改配置 {@code massage.ai.rag.store-type}，业务代码零改动。
 * <p><b>可移植性约定</b>：
 * <ul>
 *   <li>searchTopK 返回"命中 + 相似度分数"，<b>阈值过滤由调用方做</b>（工具层已双保险），
 *       因为 Qdrant 有服务端 score_threshold、Milvus 没有等价的"相似度阈值"参数；</li>
 *   <li>按 source 幂等重建拆成 deleteBySource + upsertVectors 两个原语，顺序由编排层（KbIndexService）控制；</li>
 *   <li>collection 统计返回 Map（管理台展示用），实现内部自行解析。</li>
 * </ul>
 * 实现：QdrantVectorStore（store-type=qdrant，默认）；Milvus 实现接入时按同一接口新增即可。
 */
public interface KbVectorStore {

    /** 确保 collection 存在（维度以真实 embedding 探测值为准）；已存在则跳过 */
    void ensureSchema(int dimension);

    /** collection 是否已存在（检索工具未初始化时的明确提示依赖此判断） */
    boolean collectionExists();

    /** collection 统计（管理台展示）：{points, dimension}；不可达返回 null（MySQL 文本仍可展示） */
    Map<String, Object> collectionStats();

    /** 删除某 source 的全部向量（幂等重建第一步） */
    void deleteBySource(String source);

    /** 批量写入向量（chunk 自带 source/seq/text，point id 由实现保证稳定幂等） */
    void upsertVectors(List<IndexedChunkModel> chunks);

    /** top-k 相似度检索：返回命中 + 相似度分数（score 语义由实现注释说明）；阈值过滤由调用方负责 */
    List<KbHitModel> searchTopK(float[] queryVector, int k);
}
