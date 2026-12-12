package com.u9.kb.article.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ArticleSaveRequest {

    private Long id;

    @NotNull(message = "栏目不能为空")
    private Long categoryId;

    @NotBlank(message = "频道不能为空")
    private String channelKey;

    @NotBlank(message = "标题不能为空")
    private String title;

    private String summary;

    private String content;

    private String keywords;

    private String coverImage;

    private String sourceUrl;

    private String status;

    private Integer sortNo;
}
