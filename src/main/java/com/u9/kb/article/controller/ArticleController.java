package com.u9.kb.article.controller;

import com.u9.kb.article.dto.ArticleBatchRequest;
import com.u9.kb.article.dto.ArticleImportResult;
import com.u9.kb.article.dto.ArticleSaveRequest;
import com.u9.kb.article.entity.Article;
import com.u9.kb.article.service.ArticleImportService;
import com.u9.kb.article.service.ArticleService;
import com.u9.kb.common.PageResult;
import com.u9.kb.common.Result;
import jakarta.validation.Valid;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/articles")
public class ArticleController {

    private final ArticleService articleService;
    private final ArticleImportService articleImportService;

    public ArticleController(ArticleService articleService, ArticleImportService articleImportService) {
        this.articleService = articleService;
        this.articleImportService = articleImportService;
    }

    @GetMapping
    public Result<PageResult<Article>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String channelKey,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        return Result.ok(articleService.page(current, size, channelKey, categoryId, status, keyword));
    }

    @GetMapping("/{id}")
    public Result<Article> get(@PathVariable Long id) {
        return Result.ok(articleService.getDetail(id));
    }

    @PostMapping
    public Result<Article> create(@Valid @RequestBody ArticleSaveRequest request) {
        return Result.ok(articleService.saveOrUpdateArticle(request));
    }

    @PutMapping
    public Result<Article> update(@Valid @RequestBody ArticleSaveRequest request) {
        return Result.ok(articleService.saveOrUpdateArticle(request));
    }

    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        articleService.changeStatus(id, body.get("status"));
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        articleService.deleteArticle(id);
        return Result.ok();
    }

    @PutMapping("/batch/category/update")
    public Result<Integer> batchUpdateCategory(@RequestBody ArticleBatchRequest request) {
        return Result.ok(articleService.batchUpdateCategory(request));
    }

    @PutMapping("/batch/status/update")
    public Result<Integer> batchUpdateStatus(@RequestBody ArticleBatchRequest request) {
        return Result.ok(articleService.batchUpdateStatus(request));
    }

    @DeleteMapping("/batch/delete/all")
    public Result<Integer> batchDelete(@RequestBody ArticleBatchRequest request) {
        return Result.ok(articleService.batchDelete(request));
    }

    @PostMapping("/import")
    public Result<ArticleImportResult> importFile(
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String channelKey,
            @RequestParam(required = false) String title,
            @RequestParam(required = false, defaultValue = "DRAFT") String status,
            @RequestParam(required = false, defaultValue = "true") boolean toKnowledge,
            @RequestParam(required = false, defaultValue = "false") boolean createCategory,
            @RequestParam(required = false) String categoryName) {
        return Result.ok(articleImportService.importFile(file, categoryId, channelKey, title,
                status, toKnowledge, createCategory, categoryName));
    }
}
