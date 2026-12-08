package com.massage.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 客服知识库 chunk 文本实体（ai_kb_chunk）：
 * chunk 原文权威存储（审计/回源重建），向量在 Qdrant（ai_kb_vec），两者以 source+seq_no 对齐。
 * 唯一键 (source, seq_no) 保证按来源幂等重建。
 */
@Data
@TableName("ai_kb_chunk")
public class KbChunkEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 文档来源标识（文件名/分类） */
    private String source;

    /** chunk 序号（source 内唯一） */
    private Integer seqNo;

    /** 片段原文 */
    private String chunkText;
}
