package com.massage.ai.rag.model;

/** 知识库检索命中片段 */
public record KbHitModel(String source, int seqNo, String text, double distance) {
}
