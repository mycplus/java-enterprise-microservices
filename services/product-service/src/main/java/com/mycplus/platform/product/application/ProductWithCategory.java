package com.mycplus.platform.product.application;

import com.mycplus.platform.product.domain.Product;

/**
 * A product read model with the name of the category it belongs to.
 *
 * <p>The domain product keeps only {@code categoryId}. The persistence adapter supplies the name
 * from the category row, and the web mapper turns this record into the API response.
 */
public record ProductWithCategory(Product product, String categoryName) {

    public ProductWithCategory {
        if (product == null) {
            throw new IllegalArgumentException("product must not be null");
        }
        if (categoryName == null || categoryName.isBlank()) {
            throw new IllegalArgumentException("category name must not be blank");
        }
    }
}
