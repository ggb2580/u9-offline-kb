package com.u9.kb.article.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.u9.kb.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("kb_article")
public class Article extends BaseEntity {

    private Long categoryId;

    private String channelKey;

    private String title;

    private String summary;

    private String content;

    private String keywords;

    private String coverImage;

    private String sourceUrl;

    private String status;

    private Integer sortNo;

    private Integer viewCount;

    private LocalDateTime publishedAt;
}
