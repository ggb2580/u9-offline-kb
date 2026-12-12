package com.u9.kb.access.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.u9.kb.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("kb_user_module")
public class UserModule extends BaseEntity {

    private Long userId;

    private String moduleCode;

    private String source;
}
