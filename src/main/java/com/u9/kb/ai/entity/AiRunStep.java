package com.u9.kb.ai.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("kb_ai_run_step")
public class AiRunStep {

    @TableId(type = com.baomidou.mybatisplus.annotation.IdType.AUTO)
    private Long id;

    private String runId;

    private Integer stepIndex;

    private String stepType;

    private String name;

    private String argsJson;

    private String resultJson;

    private Boolean ok;

    private String error;

    private java.time.LocalDateTime createdAt;
}
