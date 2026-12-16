package com.u9.kb.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("kb_ai_usage")
public class AiUsage {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String requestId;

    private String sessionId;

    private String source;

    private String model;

    private Integer promptTokens;

    private Integer completionTokens;

    private Integer totalTokens;

    private Long elapsedMs;

    private Boolean success;

    private BigDecimal cost;

    private String error;

    private LocalDateTime createdAt;
}
