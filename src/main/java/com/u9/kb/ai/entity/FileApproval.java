package com.u9.kb.ai.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 高风险文件操作的人工审批单。
 * 当 Agent 尝试删除/覆盖等危险操作时，由 AguiService 创建该记录并暂停执行，
 * 待用户在前台确认（APPROVED）或拒绝（REJECTED）后再继续。
 */
@Data
@TableName("kb_file_approval")
public class FileApproval {

    @TableId(type = com.baomidou.mybatisplus.annotation.IdType.INPUT)
    private String id;

    private String runId;

    private String toolCallId;

    private String toolName;

    private String op;

    private String path;

    private String argsJson;

    private String operator;

    private String status;

    private String rejectReason;

    private String approvedBy;

    private LocalDateTime approvedAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
