package com.u9.kb.search.controller;

import com.u9.kb.article.entity.Article;
import com.u9.kb.common.PageResult;
import com.u9.kb.common.Result;
import com.u9.kb.search.service.SearchService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/search")
public class SearchController {

    private final SearchService searchService;

    public SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping
    public Result<PageResult<Article>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String channelKey,
            @RequestParam(required = false) String account,
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size) {
        return Result.ok(searchService.search(keyword, channelKey, account, current, size));
    }
}
