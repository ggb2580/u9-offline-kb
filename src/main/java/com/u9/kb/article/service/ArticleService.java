package com.u9.kb.article.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.u9.kb.article.dto.ArticleBatchRequest;
import com.u9.kb.article.dto.ArticleSaveRequest;
import com.u9.kb.article.entity.Article;
import com.u9.kb.common.PageResult;

import java.util.List;

public interface ArticleService extends IService<Article> {

    PageResult<Article> page(long current, long size, String channelKey, Long categoryId,
                            String status, String keyword);

    Article getDetail(Long id);

    Article saveOrUpdateArticle(ArticleSaveRequest request);

    void changeStatus(Long id, String status);

    void deleteArticle(Long id);

    int batchUpdateCategory(ArticleBatchRequest request);

    int batchUpdateStatus(ArticleBatchRequest request);

    int batchDelete(ArticleBatchRequest request);

    PageResult<Article> searchPublished(String keyword, String channelKey, List<Long> categoryIds,
                                        long current, long size);

    long countReferencing(String url);
}
