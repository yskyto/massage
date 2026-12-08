package com.massage.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.massage.ai.entity.KbChunkEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 客服知识库 chunk 文本 Mapper（ai_kb_chunk）：
 * <ul>
 *   <li>通用 CRUD 继承 BaseMapper（QdrantVectorStore 的按来源删除/写入走 MyBatis-Plus 统一入口）</li>
 *   <li>聚合统计/明细分页/MySQL 版本为只读 @Select（列名与原 JdbcTemplate 返回一致，管理台字段不变）</li>
 * </ul>
 * 治理说明：ai_kb_chunk 的 SQL 统一收口到本 Mapper，QdrantVectorStore / KbSourceService 不再持有 JdbcTemplate。
 */
@Mapper
public interface KbChunkMapper extends BaseMapper<KbChunkEntity> {

    /** 按 source 聚合：{source, chunks, max_seq, sample_text}，max_seq 倒序 */
    @Select("SELECT source, COUNT(*) AS chunks, MAX(seq_no) AS max_seq, "
            + "SUBSTRING(MAX(chunk_text), 1, 120) AS sample_text "
            + "FROM ai_kb_chunk GROUP BY source ORDER BY max_seq DESC, source")
    List<Map<String, Object>> aggregateBySource();

    /** 某来源 chunk 总数 */
    @Select("SELECT COUNT(*) FROM ai_kb_chunk WHERE source = #{source}")
    long countBySource(String source);

    /** 某来源 chunk 明细分页：{seq_no, chunk_text}，seq_no 正序 */
    @Select("SELECT seq_no, chunk_text FROM ai_kb_chunk "
            + "WHERE source = #{source} ORDER BY seq_no LIMIT #{limit} OFFSET #{offset}")
    List<Map<String, Object>> pageBySource(String source, int offset, int limit);

    /** 宿主 MySQL 版本（索引结果展示用） */
    @Select("SELECT VERSION()")
    String mysqlVersion();
}
