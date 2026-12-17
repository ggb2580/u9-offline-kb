package com.u9.kb.ai.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("kb_ai_run")
public class AiRun {

    @TableId(type = com.baomidou.mybatisplus.annotation.IdType.ASSIGN_UUID)
    private String id;

    @TableField(fill = FieldFill.INSERT)
    private String sessionId;

    @TableField(fill = FieldFill.INSERT)
    private String visitorId;

    @TableField(fill = FieldFill.INSERT)
    private String username;

    @TableField(fill = FieldFill.INSERT)
    private String role;

    @TableField(fill = FieldFill.INSERT)
    private String model;

    @TableField(fill = FieldFill.INSERT)
    private String status;

    @TableField(fill = FieldFill.INSERT)
    private Integer promptTokens;

    @TableField(fill = FieldFill.INSERT)
    private Integer completionTokens;

    @TableField(fill = FieldFill.INSERT)
    private Integer totalTokens;

    @TableField(fill = FieldFill.INSERT)
    private BigDecimal cost;

    @TableField(fill = FieldFill.INSERT)
    private Long elapsedMs;

    @TableField(fill = FieldFill.INSERT)
    private Boolean success;

    private String error;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
