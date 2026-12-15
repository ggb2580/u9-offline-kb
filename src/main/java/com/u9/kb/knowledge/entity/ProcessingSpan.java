package com.u9.kb.knowledge.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("kb_processing_span")
public class ProcessingSpan {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long docId;

    private Integer attempt;

    private String stage;

    private String status;

    private String detail;

    private LocalDateTime startedAt;

    private LocalDateTime endedAt;

    private LocalDateTime createdAt;
}
