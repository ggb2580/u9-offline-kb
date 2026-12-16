package com.u9.kb.article.dto;

import lombok.Data;

import java.util.List;

@Data
public class ArticleBatchRequest {

    private List<Long> ids;

    private Long categoryId;

    private String channelKey;

    private String status;
}
