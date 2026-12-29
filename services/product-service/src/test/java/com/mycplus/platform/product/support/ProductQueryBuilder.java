package com.mycplus.platform.product.support;

import com.mycplus.platform.product.application.ProductQuery;
import com.mycplus.platform.product.application.ProductSort;

import java.util.UUID;

/**
 * Builds a product query with the same defaults as the public HTTP endpoint.
 */
public final class ProductQueryBuilder {

    private String search;
    private UUID categoryId;
    private ProductSort sort = ProductSort.NAME_ASC;
    private int page;
    private int size = 20;

    private ProductQueryBuilder() {
    }

    public static ProductQueryBuilder aProductQuery() {
        return new ProductQueryBuilder();
    }

    public ProductQueryBuilder withSearch(String search) {
        this.search = search;
        return this;
    }

    public ProductQueryBuilder withCategoryId(UUID categoryId) {
        this.categoryId = categoryId;
        return this;
    }

    public ProductQueryBuilder withSort(ProductSort sort) {
        this.sort = sort;
        return this;
    }

    public ProductQueryBuilder withPage(int page) {
        this.page = page;
        return this;
    }

    public ProductQueryBuilder withSize(int size) {
        this.size = size;
        return this;
    }

    public ProductQuery build() {
        return new ProductQuery(search, categoryId, sort, page, size);
    }
}
