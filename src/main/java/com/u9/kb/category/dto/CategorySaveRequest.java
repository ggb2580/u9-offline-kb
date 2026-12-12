package com.u9.kb.category.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Setter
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

    private String u9ModuleCode;

    private Boolean enabled;

    private String remark;

}
