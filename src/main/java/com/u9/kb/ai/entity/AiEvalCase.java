package com.u9.kb.ai.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Agent 评测用例：问题、期望关键词/资料、可选期望工具。
 */
@Data
@TableName("kb_ai_eval_case")
public class AiEvalCase {

    @TableId(type = IdType.INPUT)
    private String id;

    private String name;

    private String question;

    /** 期望回答应包含的关键词（逗号分隔） */
    private String expectedKeywords;

    /** 期望回答不应包含的关键词（逗号分隔） */
    private String forbiddenKeywords;

    /** 期望命中的工具名（可选） */
    private String expectedTool;

    private String category;

    private Integer enabled;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
