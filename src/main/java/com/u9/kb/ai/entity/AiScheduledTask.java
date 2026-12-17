package com.u9.kb.ai.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 定时执行的 Agent 任务。
 * 例如：每天自动汇总知识库新增、定时巡检、定时生成周报等。
 */
@Data
@TableName("kb_ai_scheduled_task")
public class AiScheduledTask {

    @TableId(type = IdType.INPUT)
    private String id;

    /** 任务名称 */
    private String name;

    /** 交给 Agent 执行的自然语言指令 */
    private String prompt;

    /** 所属用户 principal，用于权限与记忆隔离 */
    private String principal;

    /** 调度频率：DAILY / WEEKLY / HOURLY / ONCE */
    private String frequency;

    /** 执行时间点（如 HH:mm） */
    private String runTime;

    /** 星期几（WEEKLY 时有效，1-7） */
    private Integer dayOfWeek;

    /** 是否启用 */
    private Integer enabled;

    /** 上次执行时间 */
    private LocalDateTime lastRunAt;

    /** 上次执行状态：SUCCESS / FAILED */
    private String lastStatus;

    /** 上次执行结果摘要 */
    private String lastResult;

    /** 下次计划执行时间 */
    private LocalDateTime nextRunAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
