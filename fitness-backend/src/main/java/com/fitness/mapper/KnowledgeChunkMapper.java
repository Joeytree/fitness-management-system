package com.fitness.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fitness.agent.knowledge.ChunkHit;
import com.fitness.entity.KnowledgeChunk;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface KnowledgeChunkMapper extends BaseMapper<KnowledgeChunk> {

    /** ngram 全文检索（自然语言模式），按相关度倒序 */
    @Select("""
            SELECT id, source_type AS sourceType, source_id AS sourceId, chunk_no AS chunkNo,
                   title, content, keywords, char_len AS charLen,
                   MATCH(title, content, keywords) AGAINST(#{q} IN NATURAL LANGUAGE MODE) AS score
            FROM knowledge_chunk
            WHERE status = 1
              AND MATCH(title, content, keywords) AGAINST(#{q} IN NATURAL LANGUAGE MODE)
            ORDER BY score DESC
            LIMIT #{limit}
            """)
    List<ChunkHit> searchFulltext(@Param("q") String q, @Param("limit") int limit);

    /** 短词/符号等全文索引覆盖不到时的兜底 */
    @Select("""
            SELECT id, source_type AS sourceType, source_id AS sourceId, chunk_no AS chunkNo,
                   title, content, keywords, char_len AS charLen, 0 AS score
            FROM knowledge_chunk
            WHERE status = 1
              AND (title LIKE CONCAT('%', #{q}, '%') OR content LIKE CONCAT('%', #{q}, '%')
                   OR keywords LIKE CONCAT('%', #{q}, '%'))
            ORDER BY id
            LIMIT #{limit}
            """)
    List<ChunkHit> searchLike(@Param("q") String q, @Param("limit") int limit);
}
