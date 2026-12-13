package com.u9.kb.category.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.u9.kb.article.entity.Article;
import com.u9.kb.article.mapper.ArticleMapper;
import com.u9.kb.category.dto.CategorySaveRequest;
import com.u9.kb.category.entity.Category;
import com.u9.kb.category.mapper.CategoryMapper;
import com.u9.kb.category.service.CategoryService;
import com.u9.kb.common.BizException;
import com.u9.kb.common.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class CategoryServiceImpl extends ServiceImpl<CategoryMapper, Category> implements CategoryService {

    private final ArticleMapper articleMapper;

    public CategoryServiceImpl(ArticleMapper articleMapper) {
        this.articleMapper = articleMapper;
    }

    @Override
    public List<Category> tree(String channelKey, boolean onlyEnabled) {
        LambdaQueryWrapper<Category> query = Wrappers.lambdaQuery(Category.class);
        query.eq(channelKey != null && !channelKey.isBlank(), Category::getChannelKey, channelKey);
        query.eq(onlyEnabled, Category::getEnabled, true);
        query.orderByAsc(Category::getSortNo).orderByAsc(Category::getId);
        List<Category> flat = list(query);

        Map<Long, Category> index = new HashMap<>();
        for (Category c : flat) {
            index.put(c.getId(), c);
        }
        List<Category> roots = new ArrayList<>();
        for (Category c : flat) {
            long pid = c.getParentId() == null ? 0L : c.getParentId();
            Category parent = index.get(pid);
            if (pid == 0L || parent == null) {
                roots.add(c);
            } else {
                parent.getChildren().add(c);
            }
        }
        roots.sort(Comparator.comparing(Category::getSortNo, Comparator.nullsLast(Comparator.naturalOrder())));
        return roots;
    }

    @Override
    public List<Long> descendantIds(Long id) {
        List<Long> ids = new ArrayList<>();
        if (id == null) {
            return ids;
        }
        collectDescendantIds(id, ids);
        return ids;
    }

    private void collectDescendantIds(Long id, List<Long> ids) {
        collectDescendantIds(id, ids, new HashSet<>());
    }

    private void collectDescendantIds(Long id, List<Long> ids, Set<Long> visited) {
        if (id == null || !visited.add(id)) {
            return;
        }
        ids.add(id);
        List<Category> children = list(Wrappers.<Category>lambdaQuery()
                .eq(Category::getParentId, id)
                .orderByAsc(Category::getSortNo).orderByAsc(Category::getId));
        for (Category child : children) {
            collectDescendantIds(child.getId(), ids, visited);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Category saveOrUpdateCategory(CategorySaveRequest request) {
        boolean isEdit = request.getId() != null;
        Category existing = null;
        if (isEdit) {
            existing = getById(request.getId());
            if (existing == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "栏目不存在");
            }
        }

        Category entity = new Category();
        entity.setChannelKey(request.getChannelKey());
        entity.setParentId(request.getParentId() != null ? request.getParentId()
                : (isEdit ? existing.getParentId() : 0L));
        entity.setName(request.getName());
        entity.setCode(request.getCode());
        entity.setSortNo(request.getSortNo() != null ? request.getSortNo()
                : (isEdit ? existing.getSortNo() : 0));
        entity.setU9ModuleCode(request.getU9ModuleCode());
        entity.setEnabled(request.getEnabled() != null ? request.getEnabled()
                : (isEdit ? existing.getEnabled() : true));
        entity.setRemark(request.getRemark());

        if (isEdit) {
            if (Objects.equals(request.getId(), entity.getParentId())) {
                throw new BizException(ErrorCode.PARAM_ERROR, "上级栏目不能是自己");
            }
            if (entity.getParentId() != null && entity.getParentId() != 0L
                    && descendantIds(request.getId()).contains(entity.getParentId())) {
                throw new BizException(ErrorCode.PARAM_ERROR, "上级栏目不能是自己的子栏目");
            }
            entity.setId(request.getId());
            updateById(entity);
        } else {
            save(entity);
        }
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long id) {
        if (getById(id) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "栏目不存在");
        }
        long children = count(Wrappers.<Category>lambdaQuery().eq(Category::getParentId, id));
        if (children > 0) {
            throw new BizException(ErrorCode.CONFLICT, "存在子栏目，无法删除");
        }
        Long articles = articleMapper.selectCount(Wrappers.<Article>lambdaQuery().eq(Article::getCategoryId, id));
        if (articles != null && articles > 0) {
            throw new BizException(ErrorCode.CONFLICT, "栏目下有 " + articles + " 篇文章，无法删除");
        }
        removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void move(Long id, Long parentId) {
        Category category = getById(id);
        if (category == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "栏目不存在");
        }
        if (Objects.equals(id, parentId)) {
            throw new BizException(ErrorCode.PARAM_ERROR, "上级栏目不能是自己");
        }
        if (parentId != null && parentId != 0L && descendantIds(id).contains(parentId)) {
            throw new BizException(ErrorCode.PARAM_ERROR, "上级栏目不能是自己的子栏目");
        }
        category.setParentId(parentId == null ? 0L : parentId);
        updateById(category);
    }
}
