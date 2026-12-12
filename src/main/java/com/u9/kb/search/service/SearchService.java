package com.u9.kb.search.service;

import com.u9.kb.article.entity.Article;
import com.u9.kb.common.PageResult;

import java.util.List;

public interface SearchService {

    PageResult<Article> search(String keyword, String channelKey, String account,
                               long current, long size);
}
