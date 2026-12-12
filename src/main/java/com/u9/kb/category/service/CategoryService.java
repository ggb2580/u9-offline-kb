package com.u9.kb.category.service;

import com.u9.kb.category.dto.CategorySaveRequest;
import com.u9.kb.category.entity.Category;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

public interface CategoryService extends IService<Category> {

    List<Category> tree(String channelKey, boolean onlyEnabled);

    List<Long> descendantIds(Long id);

    Category saveOrUpdateCategory(CategorySaveRequest request);

    void deleteCategory(Long id);

    void move(Long id, Long parentId);
}
