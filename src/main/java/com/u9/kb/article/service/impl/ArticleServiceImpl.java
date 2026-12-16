package com.u9.kb.article.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.u9.kb.article.dto.ArticleBatchRequest;
import com.u9.kb.article.dto.ArticleSaveRequest;
import com.u9.kb.article.entity.Article;
import com.u9.kb.article.enums.ArticleStatus;
import com.u9.kb.article.mapper.ArticleMapper;
import com.u9.kb.article.service.ArticleService;
import com.u9.kb.category.entity.Category;
import com.u9.kb.category.service.CategoryService;
import com.u9.kb.common.BizException;
import com.u9.kb.common.ErrorCode;
import com.u9.kb.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ArticleServiceImpl extends ServiceImpl<ArticleMapper, Article> implements ArticleService {

    private final CategoryService categoryService;

    public ArticleServiceImpl(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @Override
    public PageResult<Article> page(long current, long size, String channelKey, Long categoryId,
                                    String status, String keyword) {
        LambdaQueryWrapper<Article> query = buildQuery(channelKey, categoryId, status, keyword);
        long total = count(query);
        query.orderByAsc(Article::getSortNo).orderByAsc(Article::getId);
        long safeSize = Math.min(Math.max(1, size), 1000L);
        long safeCurrent = Math.min(Math.max(1, current), 1_000_000L);
        long offset = (safeCurrent - 1) * safeSize;
        query.last("LIMIT " + offset + ", " + safeSize);
        List<Article> records = list(query);

        PageResult<Article> result = new PageResult<>();
        result.setTotal(total);
        result.setCurrent(current);
        result.setSize(size);
        result.setRecords(records);
        return result;
    }

    @Override
    public Article getDetail(Long id) {
        Article article = getById(id);
        if (article == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "文章不存在");
        }
        return article;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Article saveOrUpdateArticle(ArticleSaveRequest request) {
        if (request.getStatus() != null && !request.getStatus().isBlank()
                && ArticleStatus.isValid(request.getStatus()) == false) {
            throw new BizException(ErrorCode.PARAM_ERROR, "状态值非法");
        }
        Category category = categoryService.getById(request.getCategoryId());
        if (category == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "栏目不存在");
        }

        boolean isEdit = request.getId() != null;
        Article existing = null;
        if (isEdit) {
            existing = getById(request.getId());
            if (existing == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "文章不存在");
            }
        }

        Article entity = new Article();
        entity.setId(request.getId());
        entity.setCategoryId(request.getCategoryId());
        String channelKey = request.getChannelKey() != null && !request.getChannelKey().isBlank()
                ? request.getChannelKey() : category.getChannelKey();
        entity.setChannelKey(channelKey);
        entity.setTitle(request.getTitle());
        entity.setSummary(request.getSummary());
        entity.setContent(request.getContent());
        entity.setKeywords(request.getKeywords());
        entity.setCoverImage(request.getCoverImage());
        entity.setSourceUrl(request.getSourceUrl());
        entity.setSortNo(request.getSortNo() != null ? request.getSortNo()
                : (isEdit ? existing.getSortNo() : 0));
        String status = request.getStatus() != null && !request.getStatus().isBlank()
                ? request.getStatus().toUpperCase()
                : (isEdit ? existing.getStatus() : ArticleStatus.DRAFT.name());
        entity.setStatus(status);
        entity.setViewCount(isEdit ? existing.getViewCount() : 0);
        entity.setPublishedAt(isEdit ? existing.getPublishedAt() : null);
        if (ArticleStatus.PUBLISHED.name().equals(status) && entity.getPublishedAt() == null) {
            entity.setPublishedAt(LocalDateTime.now());
        }

        if (isEdit) {
            updateById(entity);
        } else {
            save(entity);
        }
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, String status) {
        if (ArticleStatus.isValid(status) == false) {
            throw new BizException(ErrorCode.PARAM_ERROR, "状态值非法");
        }
        Article article = getById(id);
        if (article == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "文章不存在");
        }
        article.setStatus(status.toUpperCase());
        if (ArticleStatus.PUBLISHED.name().equalsIgnoreCase(status) && article.getPublishedAt() == null) {
            article.setPublishedAt(LocalDateTime.now());
        }
        updateById(article);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteArticle(Long id) {
        if (getById(id) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "文章不存在");
        }
        removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchUpdateCategory(ArticleBatchRequest request) {
        if (request.getIds() == null || request.getIds().isEmpty()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "未选择文章");
        }
        if (request.getCategoryId() == null) {
            throw new BizException(ErrorCode.PARAM_ERROR, "请选择目标栏目");
        }
        Category category = categoryService.getById(request.getCategoryId());
        if (category == null) {
            throw new BizException(ErrorCode.PARAM_ERROR, "目标栏目不存在");
        }
        String channel = request.getChannelKey() != null && !request.getChannelKey().isBlank()
                ? request.getChannelKey() : category.getChannelKey();
        Article update = new Article();
        update.setCategoryId(request.getCategoryId());
        update.setChannelKey(channel);
        return baseMapper.update(update, Wrappers.<Article>lambdaUpdate()
                .in(Article::getId, request.getIds()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchUpdateStatus(ArticleBatchRequest request) {
        if (request.getIds() == null || request.getIds().isEmpty()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "未选择文章");
        }
        if (!ArticleStatus.isValid(request.getStatus())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "状态值非法");
        }
        String status = request.getStatus().toUpperCase();
        Article update = new Article();
        update.setStatus(status);
        if (ArticleStatus.PUBLISHED.name().equalsIgnoreCase(status)) {
            update.setPublishedAt(LocalDateTime.now());
        }
        return baseMapper.update(update, Wrappers.<Article>lambdaUpdate()
                .in(Article::getId, request.getIds()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchDelete(ArticleBatchRequest request) {
        if (request.getIds() == null || request.getIds().isEmpty()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "未选择文章");
        }
        return baseMapper.deleteBatchIds(request.getIds());
    }

    @Override
    public PageResult<Article> searchPublished(String keyword, String channelKey, List<Long> categoryIds,
                                               long current, long size) {
        LambdaQueryWrapper<Article> query = Wrappers.lambdaQuery(Article.class);
        query.eq(Article::getStatus, ArticleStatus.PUBLISHED.name());
        query.eq(channelKey != null && !channelKey.isBlank(), Article::getChannelKey, channelKey);
        if (categoryIds != null) {
            if (categoryIds.isEmpty()) {
                PageResult<Article> empty = new PageResult<>();
                empty.setTotal(0);
                empty.setCurrent(current);
                empty.setSize(size);
                empty.setRecords(List.of());
                return empty;
            }
            query.in(Article::getCategoryId, categoryIds);
        }
        if (keyword != null && !keyword.isBlank()) {
            query.and(w -> w.like(Article::getTitle, keyword)
                    .or().like(Article::getSummary, keyword)
                    .or().like(Article::getContent, keyword)
                    .or().like(Article::getKeywords, keyword));
        }
        long total = count(query);
        query.orderByAsc(Article::getSortNo).orderByAsc(Article::getId);
        long safeSize = Math.min(Math.max(1, size), 1000L);
        long safeCurrent = Math.min(Math.max(1, current), 1_000_000L);
        long offset = (safeCurrent - 1) * safeSize;
        query.last("LIMIT " + offset + ", " + safeSize);
        List<Article> records = list(query);

        PageResult<Article> result = new PageResult<>();
        result.setTotal(total);
        result.setCurrent(current);
        result.setSize(size);
        result.setRecords(records);
        return result;
    }

    @Override
    public long countReferencing(String url) {
        if (url == null || url.isBlank()) {
            return 0;
        }
        return count(Wrappers.<Article>lambdaQuery()
                .like(Article::getContent, url)
                .or().like(Article::getCoverImage, url));
    }

    private LambdaQueryWrapper<Article> buildQuery(String channelKey, Long categoryId,
                                                   String status, String keyword) {
        LambdaQueryWrapper<Article> query = Wrappers.lambdaQuery(Article.class);
        query.eq(channelKey != null && !channelKey.isBlank(), Article::getChannelKey, channelKey);
        if (categoryId != null) {
            query.in(Article::getCategoryId, categoryService.descendantIds(categoryId));
        }
        query.eq(status != null && !status.isBlank(), Article::getStatus, status);
        if (keyword != null && !keyword.isBlank()) {
            query.and(w -> w.like(Article::getTitle, keyword)
                    .or().like(Article::getSummary, keyword)
                    .or().like(Article::getKeywords, keyword));
        }
        return query;
    }
}
