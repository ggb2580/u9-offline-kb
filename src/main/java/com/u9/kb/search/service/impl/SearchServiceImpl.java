package com.u9.kb.search.service.impl;

import com.u9.kb.access.service.AccessService;
import com.u9.kb.article.entity.Article;
import com.u9.kb.article.service.ArticleService;
import com.u9.kb.category.entity.Category;
import com.u9.kb.common.PageResult;
import com.u9.kb.search.service.SearchService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class SearchServiceImpl implements SearchService {

    private final ArticleService articleService;
    private final AccessService accessService;

    public SearchServiceImpl(ArticleService articleService, AccessService accessService) {
        this.articleService = articleService;
        this.accessService = accessService;
    }

    @Override
    public PageResult<Article> search(String keyword, String channelKey, String account,
                                      long current, long size) {
        List<Long> categoryIds = null;
        if (account != null && !account.isBlank()) {
            List<Category> visible = accessService.visibleCategories(account, channelKey);
            categoryIds = new ArrayList<>();
            collectIds(visible, categoryIds);
        }
        return articleService.searchPublished(keyword, channelKey, categoryIds, current, size);
    }

    private void collectIds(List<Category> nodes, List<Long> ids) {
        if (nodes == null) {
            return;
        }
        for (Category node : nodes) {
            ids.add(node.getId());
            collectIds(node.getChildren(), ids);
        }
    }
}
