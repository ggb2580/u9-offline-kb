package com.u9.kb.category.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;

@Getter
public class CategorySaveRequest {

    private Long id;

    @NotNull(message = "频道不能为空")
    private String channelKey;

    private Long parentId;

    @NotBlank(message = "栏目名称不能为空")
    private String name;

    private String code;

    private Integer sortNo;

    private Boolean enabled;

    private String remark;

    public void setId(Long id) {
        this.id = id;
    }

    public void setChannelKey(String channelKey) {
        this.channelKey = channelKey;
    }

    public void setParentId(Long parentId) {
        this.parentId = parentId;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public void setSortNo(Integer sortNo) {
        this.sortNo = sortNo;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
