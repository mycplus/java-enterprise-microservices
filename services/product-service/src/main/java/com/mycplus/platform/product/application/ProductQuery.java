package com.mycplus.platform.product.application;

import java.util.Locale;
import java.util.UUID;

/**
 * A normalized request for the public catalog.
 *
 * @param search text to find in a product name or SKU; null and blank mean no text filter
 * @param categoryId optional category whose subtree must contain the product
 * @param sort order to apply
 * @param page zero-based page number
 * @param size page size, at least one
 */
public record ProductQuery(String search, UUID categoryId, ProductSort sort, int page, int size) {

    public ProductQuery {
        if (sort == null) {
            throw new IllegalArgumentException("sort must not be null");
        }
        if (page < 0) {
            throw new IllegalArgumentException("page must not be negative");
        }
        if (size < 1) {
            throw new IllegalArgumentException("size must be at least 1");
        }
        search = search == null ? "" : search.strip().toLowerCase(Locale.ROOT);
    }
}
