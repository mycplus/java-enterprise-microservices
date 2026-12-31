package com.mycplus.platform.product.web;

import com.mycplus.platform.product.application.CatalogQueryService;
import com.mycplus.platform.product.application.ProductNotFoundException;
import com.mycplus.platform.product.application.ProductQuery;
import com.mycplus.platform.product.application.ProductSort;
import com.mycplus.platform.product.config.PagingProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping(path = "/api/v1/products", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Products", description = "Public, read-only access to the active catalog.")
public class ProductController {

    private static final int MAX_SEARCH_LENGTH = 120;

    private final CatalogQueryService queryService;
    private final PagingProperties paging;

    public ProductController(CatalogQueryService queryService, PagingProperties paging) {
        this.queryService = queryService;
        this.paging = paging;
    }

    @Operation(operationId = "listProducts", summary = "List active products")
    @GetMapping
    public ProductPageResponse list(
            @Parameter(
                    description = "Part of a product name or SKU; case-insensitive, at most 120 characters after trimming.",
                    schema = @Schema(type = "string", maxLength = 120))
            @RequestParam(required = false) String search,
            @Parameter(description = "Include products in this category and its descendants.")
            @RequestParam(required = false) UUID categoryId,
            @Parameter(
                    description = "Allowlisted sort order. The database decides the alphabet; products that tie are ordered by id.",
                    schema = @Schema(
                            type = "string",
                            allowableValues = {"NAME_ASC", "NAME_DESC", "PRICE_ASC", "PRICE_DESC"},
                            defaultValue = "NAME_ASC"))
            @RequestParam(required = false) String sort,
            @Parameter(
                    description = "Zero-based page number.",
                    schema = @Schema(type = "integer", format = "int32", minimum = "0"))
            @RequestParam(required = false) Integer page,
            @Parameter(
                    description = "Page size, from 1 up to catalog.paging.max-size (100 in the default and local profiles).",
                    schema = @Schema(type = "integer", format = "int32", minimum = "1", maximum = "100"))
            @RequestParam(required = false) Integer size) {
        String trimmedSearch = search == null ? "" : search.strip();
        if (trimmedSearch.length() > MAX_SEARCH_LENGTH) {
            throw new InvalidRequestException(
                    "search must be at most " + MAX_SEARCH_LENGTH + " characters");
        }
        int pageNumber = page == null ? paging.defaultPage() : page;
        int pageSize = size == null ? paging.defaultSize() : size;
        if (pageNumber < 0) {
            throw new InvalidRequestException("page must be zero or greater");
        }
        if (pageSize < 1 || pageSize > paging.maxSize()) {
            throw new InvalidRequestException(
                    "size must be between 1 and " + paging.maxSize());
        }
        ProductQuery query = new ProductQuery(trimmedSearch, categoryId, parseSort(sort), pageNumber, pageSize);
        return CatalogWebMapper.toPage(queryService.search(query));
    }

    @Operation(operationId = "getProduct", summary = "Get one active product")
    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable UUID id) {
        return queryService.findActiveProduct(id)
                .map(CatalogWebMapper::toResponse)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    private static ProductSort parseSort(String sort) {
        if (sort == null) {
            return ProductSort.NAME_ASC;
        }
        return switch (sort) {
            case "NAME_ASC" -> ProductSort.NAME_ASC;
            case "NAME_DESC" -> ProductSort.NAME_DESC;
            case "PRICE_ASC" -> ProductSort.PRICE_ASC;
            case "PRICE_DESC" -> ProductSort.PRICE_DESC;
            default -> throw new InvalidRequestException(
                    "sort must be one of NAME_ASC, NAME_DESC, PRICE_ASC, PRICE_DESC");
        };
    }
}
