package com.u9.kb.knowledge.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.u9.kb.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("kb_knowledge_doc")
public class KnowledgeDoc extends BaseEntity {

    private String title;

    private String fileName;

    private String fileType;

    private String filePath;

    private String rawFilePath;

    private String sessionId;

    private String sourceType;

    private String summary;

    private String tags;

    private String status;

    private Integer chunkCount;

    private Long charCount;

    private String errorMsg;

    private Long kbId;

    private String parseStatus;

    private String enableStatus;

    private String summaryStatus;

    private Integer pendingSubtasks;

    private String fileHash;

    private Long fileSize;

    private java.time.LocalDateTime processedAt;

    private String customMetadata;

    private String tenantId;
}
