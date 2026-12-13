package com.u9.kb.category.controller;

import com.u9.kb.category.dto.CategorySaveRequest;
import com.u9.kb.category.entity.Category;
import com.u9.kb.category.service.CategoryService;
import com.u9.kb.common.Result;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping("/tree")
    public Result<List<Category>> tree(
            @RequestParam(required = false) String channelKey,
            @RequestParam(defaultValue = "true") boolean onlyEnabled) {
        return Result.ok(categoryService.tree(channelKey, onlyEnabled));
    }

    @GetMapping("/{id}")
    public Result<Category> get(@PathVariable Long id) {
        Category category = categoryService.getById(id);
        if (category == null) {
            throw new com.u9.kb.common.BizException(com.u9.kb.common.ErrorCode.NOT_FOUND, "栏目不存在");
        }
        return Result.ok(category);
    }

    @PostMapping
    public Result<Category> create(@Valid @RequestBody CategorySaveRequest request) {
        return Result.ok(categoryService.saveOrUpdateCategory(request));
    }

    @PutMapping
    public Result<Category> update(@Valid @RequestBody CategorySaveRequest request) {
        return Result.ok(categoryService.saveOrUpdateCategory(request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        categoryService.deleteCategory(id);
        return Result.ok();
    }

    @PutMapping("/{id}/move")
    public Result<Void> move(@PathVariable Long id, @RequestBody Map<String, Long> body) {
        categoryService.move(id, body.get("parentId"));
        return Result.ok();
    }
}
