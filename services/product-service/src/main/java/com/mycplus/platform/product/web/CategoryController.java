package com.mycplus.platform.product.web;

import com.mycplus.platform.product.application.CatalogQueryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

    private final CatalogQueryService queryService;

    public CategoryController(CatalogQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    public List<CategoryNodeResponse> tree() {
        return CatalogWebMapper.toCategoryTree(queryService.categoryTree());
    }
}
