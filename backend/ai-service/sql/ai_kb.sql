-- =====================================================================
-- 客服知识库（Qdrant 向量库 + MySQL chunk 文本表双写）
-- 设计：向量与 payload（source/seq_no/text）存 Qdrant collection（ai_kb_vec，Cos 距离）；
--       chunk 原文权威存 MySQL 普通表（本脚本，8.0.x 即可建，供审计/回源重建）。
-- 检索链路：embedding → POST /collections/ai_kb_vec/points/search
--           （vector + limit top-k + score_threshold + with_payload）→ 片段文本。
-- 实际运行中 collection 与表结构由 KbIndexService/QdrantVectorStore 自动确保（幂等）。
-- =====================================================================
CREATE DATABASE IF NOT EXISTS massage_ai DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE massage_ai;

CREATE TABLE IF NOT EXISTS ai_kb_chunk (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  source VARCHAR(128) NOT NULL COMMENT '文档来源标识（文件名/分类）',
  seq_no INT NOT NULL COMMENT 'chunk 序号（source 内唯一，配合唯一键幂等重建）',
  chunk_text TEXT NOT NULL COMMENT '片段原文',
  UNIQUE KEY uk_source_seq (source, seq_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='客服知识库chunk文本(向量在Qdrant)';

-- Qdrant 侧（1.x，REST API，默认 6333）：
--   collection: ai_kb_vec（可配 massage.ai.rag.qdrant-collection，命名不含冒号等特殊字符）
--   写入: PUT /collections/ai_kb_vec/points?wait=true
--         {"points":[{"id":<稳定long>,"vector":[1024个float],
--           "payload":{"source":"...","seq_no":n,"text":"..."}}]}
--   检索: POST /collections/ai_kb_vec/points/search
--         {"vector":[1024个float],"limit":3,"score_threshold":0.6,"with_payload":true}
--         （Cos 距离 score：1=相同，0=正交，-1=相反；score_threshold 默认 0.6）
--   幂等重建: POST /collections/ai_kb_vec/points/delete?wait=true
--            {"filter":{"must":[{"key":"source","match":{"value":"<source>"}}]}}
