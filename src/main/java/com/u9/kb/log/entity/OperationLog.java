package com.u9.kb.log.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.u9.kb.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("kb_operation_log")
public class OperationLog extends BaseEntity {

    private String operator;

    private String operatorName;

    private String role;

    private String ip;

    private String ipRegion;

    private String method;

    private String path;

    private String module;

    private String action;

    private String target;

    private String detail;

    private Integer status;

    private Boolean success;

    private String errorMsg;

    private Long durationMs;
}
