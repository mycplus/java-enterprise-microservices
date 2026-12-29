package com.mycplus.platform.product.support;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.application.ProductDetails;
import com.mycplus.platform.product.domain.Money;
import com.mycplus.platform.product.domain.Sku;

import java.util.UUID;

/**
 * Builds the four fields an administrator may change.
 */
public final class ProductDetailsBuilder {

    private Sku sku = new Sku("DSK-DETAILS-01");
    private String name = "Details Desk";
    private Money price = Money.usd("100.00");
    private UUID categoryId = CatalogFixtures.DESKS;

    private ProductDetailsBuilder() {
    }

    public static ProductDetailsBuilder aProductDetails() {
        return new ProductDetailsBuilder();
    }

    public ProductDetailsBuilder withSku(String sku) {
        this.sku = new Sku(sku);
        return this;
    }

    public ProductDetailsBuilder withName(String name) {
        this.name = name;
        return this;
    }

    public ProductDetailsBuilder withPrice(String price) {
        this.price = Money.usd(price);
        return this;
    }

    public ProductDetailsBuilder withCategoryId(UUID categoryId) {
        this.categoryId = categoryId;
        return this;
    }

    public ProductDetails build() {
        return new ProductDetails(sku, name, price, categoryId);
    }
}
