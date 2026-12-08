package com.massage.ai.rag.model;

/** 待入库的知识库片段（向量已生成） */
public record IndexedChunkModel(String source, int seqNo, String text, float[] vector) {
}
