package com.u9.kb.access.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.u9.kb.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("kb_user")
public class KbUser extends BaseEntity {

    private String account;

    private String name;

    private Boolean enabled;

    private String tenantId;
}
