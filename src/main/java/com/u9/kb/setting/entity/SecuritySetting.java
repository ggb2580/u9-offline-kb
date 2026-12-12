package com.u9.kb.setting.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.u9.kb.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("kb_security_setting")
public class SecuritySetting extends BaseEntity {

    private String settingKey;

    private String settingValue;

    private String remark;
}
