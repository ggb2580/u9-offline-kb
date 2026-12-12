package com.u9.kb.category.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.u9.kb.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("kb_category")
public class Category extends BaseEntity {

    private Long parentId;

    private String channelKey;

    private String name;

    private String code;

    private Integer sortNo;

    private String u9ModuleCode;

    private Boolean enabled;

    private String remark;

    @TableField(exist = false)
    private java.util.List<Category> children = new java.util.ArrayList<>();
}
