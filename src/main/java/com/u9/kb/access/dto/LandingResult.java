package com.u9.kb.access.dto;

import com.u9.kb.category.entity.Category;
import lombok.Data;

import java.util.List;
import java.util.Set;

@Data
public class LandingResult {

    private String account;

    private String name;

    private Set<String> visibleModules;

    private List<Category> visibleCategories;
}
