package com.mycplus.platform.product.application;

import com.mycplus.platform.product.domain.Money;
import com.mycplus.platform.product.domain.Sku;

import java.util.UUID;

/**
 * The editable details an administrator supplies for a product.
 */
public record ProductDetails(Sku sku, String name, Money price, UUID categoryId) {

    public ProductDetails {
        if (sku == null) {
            throw new IllegalArgumentException("SKU must not be null");
        }
        if (name == null) {
            throw new IllegalArgumentException("product name must not be null");
        }
        if (price == null) {
            throw new IllegalArgumentException("price must not be null");
        }
        if (categoryId == null) {
            throw new IllegalArgumentException("category id must not be null");
        }
    }
}
