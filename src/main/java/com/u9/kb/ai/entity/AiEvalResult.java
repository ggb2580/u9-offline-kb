package com.u9.kb.ai.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Agent 评测运行结果（单个用例在单次评测批次中的结果）。
 */
@Data
@TableName("kb_ai_eval_result")
public class AiEvalResult {

    @TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    private String batchId;

    private String caseId;

    private String caseName;

    private String question;

    /** 实际回答 */
    private String answer;

    /** 是否通过 */
    private Boolean passed;

    /** 命中的关键词 */
    private String hitKeywords;

    /** 未命中的关键词 */
    private String missKeywords;

    /** 实际调用的工具（逗号分隔） */
    private String toolsUsed;

    /** 是否命中了期望工具 */
    private Boolean toolMatched;

    private Long elapsedMs;

    private String error;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
