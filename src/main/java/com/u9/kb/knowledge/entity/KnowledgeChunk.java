package com.u9.kb.knowledge.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.FieldFill;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("kb_knowledge_chunk")
public class KnowledgeChunk {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long docId;

    private Integer chunkIndex;

    private String content;

    private String embedding;

    private Integer charCount;

    private Integer revision;

    private String chunkType;

    private String contextHeader;

    private String parentChunkId;

    private String preChunkId;

    private String nextChunkId;

    private Integer startAt;

    private Integer endAt;

    private String indexStatus;

    private Boolean isEnabled;

    private Integer flags;

    private String contentHash;

    private String sourceLocators;

    private String sourceContent;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}
