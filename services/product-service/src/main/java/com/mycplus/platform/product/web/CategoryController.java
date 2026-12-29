package com.mycplus.platform.product.web;

import com.mycplus.platform.product.application.CatalogQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(path = "/api/v1/categories", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Categories", description = "Public category tree.")
public class CategoryController {

    private final CatalogQueryService queryService;

    public CategoryController(CatalogQueryService queryService) {
        this.queryService = queryService;
    }

    @Operation(operationId = "listCategories", summary = "Get the category tree")
    @GetMapping
    public List<CategoryNodeResponse> tree() {
        return CatalogWebMapper.toCategoryTree(queryService.categoryTree());
    }
}
