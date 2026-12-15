package com.u9.kb.knowledge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.u9.kb.knowledge.entity.KnowledgeChunk;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

public interface KnowledgeChunkMapper extends BaseMapper<KnowledgeChunk> {

    @Select("<script>" +
            "SELECT * FROM kb_knowledge_chunk WHERE deleted = 0 AND doc_id IN " +
            "<foreach collection='docIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>" +
            " ORDER BY doc_id, chunk_index" +
            "</script>")
    List<KnowledgeChunk> selectByDocIds(@Param("docIds") List<Long> docIds);

    @Select("<script>" +
            "SELECT * FROM kb_knowledge_chunk WHERE deleted = 0 AND id IN " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>" +
            "</script>")
    List<KnowledgeChunk> selectByIds(@Param("ids") List<Long> ids);

    @Select("<script>" +
            "SELECT * FROM kb_knowledge_chunk WHERE deleted = 0 AND parent_chunk_id IN " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>" +
            "</script>")
    List<KnowledgeChunk> selectByParentIds(@Param("ids") List<Long> ids);

    @Update("UPDATE kb_knowledge_chunk SET index_status = #{status} WHERE id = #{id}")
    int updateIndexStatus(@Param("id") Long id, @Param("status") String status);

    @Select("SELECT COUNT(*) AS cnt FROM kb_knowledge_chunk WHERE doc_id = #{docId} AND deleted = 0")
    Map<String, Object> countByDoc(@Param("docId") Long docId);
}
