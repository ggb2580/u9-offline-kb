package com.u9.kb.article.dto;

import lombok.Data;

@Data
public class ArticleImportResult {

    private Long articleId;

    private String title;

    private Long docId;

    private int contentLength;

    private int imageCount;

    private String status;
}
