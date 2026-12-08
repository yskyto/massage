package com.massage.ai.rag;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * RAG 知识库配置（B 形态：embedding 向量化 + 向量存储检索，不用 LLM 生成接口）。
 * <p>key / 地址经环境变量或配置中心注入，禁止写死进代码：base-url / api-key / model。
 * <p>embedding 走百炼 OpenAI 兼容端点：{base-url}{embedding-path}（默认 /embeddings），
 * model 为向量化模型（如 qwen3.7-text-embedding-flash），不参与文本生成。
 */
@Component
@ConfigurationProperties(prefix = "massage.ai.rag")
@Data
public class RagProperties {

    /** 总开关；关闭时知识库工具返回"暂不可用"提示（不抛错、不影响其他工具） */
    private boolean enabled = true;

    /**
     * 向量存储实现（可插拔）：qdrant（默认，本地）| milvus（生产，需新增实现类 MilvusVectorStore）。
     * 上层（索引编排/检索工具/管理台统计）只依赖 {@link KbVectorStore} 接口，切换实现不改业务代码。
     */
    private String storeType = "qdrant";

    /** OpenAI 兼容根地址（含 /v1，如 dashscope compatible-mode 或自定义 maas 端点） */
    private String baseUrl = "";

    /** RAG 专用密钥（Bearer 鉴权；与聊天模型 key 独立，可为只读子账号） */
    private String apiKey = "";

    /** embedding 模型名（向量化模型，百炼控制台实际名称以返回为准） */
    private String model = "qwen3.7-text-embedding-flash";

    /** embedding 端点路径（拼接在 baseUrl 后） */
    private String embeddingPath = "/embeddings";

    /** Qdrant 向量库地址（专用向量库；REST API，默认 6333） */
    private String qdrantBaseUrl = "http://127.0.0.1:6333";

    /** Qdrant collection 名（命名约束：不含冒号等特殊字符） */
    private String qdrantCollection = "ai_kb_vec";

    /** 检索 top-k 条片段 */
    private int topK = 3;

    /**
     * 相似度阈值（Qdrant Cosine 距离的 score：1=完全相同，0=正交，-1=相反；默认 0.6 即只保留 score≥0.6 的命中）。
     * 实现上作为 Qdrant search 的 score_threshold（服务端过滤）+ 工具端双保险。
     */
    private double scoreThreshold = 0.6;

    /** 离线索引 chunk 窗口（字符） */
    private int chunkSize = 400;

    /** chunk 重叠（字符），保相邻片段语义连续 */
    private int chunkOverlap = 80;

    /** 工具返回文本总长上限（字符），防检索结果撑爆单轮模型上下文 */
    private int maxReturnChars = 2000;

    /** 连接超时（毫秒） */
    private int connectTimeoutMillis = 3000;

    /** 读取超时（毫秒）：embedding 批量可能较慢，宽松一些 */
    private int readTimeoutMillis = 30000;

    // ============ P2-2 FAQ 缓存（高频问题跳过 embedding + 向量检索） ============

    /** FAQ 缓存开关 */
    private boolean faqCacheEnabled = true;

    /** 命中结果缓存 TTL（秒）：政策/规则类变化少，默认 1 小时，改配置即可 */
    private long faqCacheTtlSeconds = 3600;

    /** 未命中缓存 TTL（秒）：防高频 miss 问题反复打 embedding；短 TTL 避免知识库刚索引后 miss 缓存卡住新命中 */
    private long faqCacheMissTtlSeconds = 60;
}
