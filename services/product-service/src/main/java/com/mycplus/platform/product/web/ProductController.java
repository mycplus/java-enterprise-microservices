package com.mycplus.platform.product.web;

import com.mycplus.platform.product.application.CatalogQueryService;
import com.mycplus.platform.product.application.ProductQuery;
import com.mycplus.platform.product.application.ProductSort;
import com.mycplus.platform.product.config.PagingProperties;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private static final int MAX_SEARCH_LENGTH = 120;

    private final CatalogQueryService queryService;
    private final PagingProperties paging;

    public ProductController(CatalogQueryService queryService, PagingProperties paging) {
        this.queryService = queryService;
        this.paging = paging;
    }

    @GetMapping
    public ProductPageResponse list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        String trimmedSearch = search == null ? "" : search.strip();
        if (trimmedSearch.length() > MAX_SEARCH_LENGTH) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "search must be at most " + MAX_SEARCH_LENGTH + " characters");
        }
        int pageNumber = page == null ? paging.defaultPage() : page;
        int pageSize = size == null ? paging.defaultSize() : size;
        if (pageNumber < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "page must be zero or greater");
        }
        if (pageSize < 1 || pageSize > paging.maxSize()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "size must be between 1 and " + paging.maxSize());
        }
        ProductQuery query = new ProductQuery(trimmedSearch, categoryId, parseSort(sort), pageNumber, pageSize);
        return CatalogWebMapper.toPage(queryService.search(query));
    }

    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable UUID id) {
        return queryService.findActiveProduct(id)
                .map(CatalogWebMapper::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "product not found"));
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
            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "sort must be one of NAME_ASC, NAME_DESC, PRICE_ASC, PRICE_DESC");
        };
    }
}
