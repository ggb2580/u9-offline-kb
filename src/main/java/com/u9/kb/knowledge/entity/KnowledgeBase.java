package com.u9.kb.knowledge.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("kb_knowledge_base")
public class KnowledgeBase {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private Integer chunkSize;

    private Integer chunkOverlap;

    private Boolean enableParentChild;

    private Integer parentChunkSize;

    private Integer childChunkSize;

    private String strategy;

    private Boolean vectorEnabled;

    private Boolean keywordEnabled;

    private Boolean summaryEnabled;

    private Boolean questionEnabled;

    private Integer questionCount;

    private Boolean rerankEnabled;

    private String description;

    private String tenantId;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}
