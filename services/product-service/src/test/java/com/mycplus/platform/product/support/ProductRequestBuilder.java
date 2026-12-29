package com.mycplus.platform.product.support;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.web.ProductRequest;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

/**
 * Builds a valid product write request. Raw JSON stays explicit where the wire shape is the test.
 */
public final class ProductRequestBuilder {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private String sku = "DSK-REQUEST-01";
    private String name = "Request Desk";
    private String price = "100.00";
    private UUID categoryId = CatalogFixtures.DESKS;

    private ProductRequestBuilder() {
    }

    public static ProductRequestBuilder aProductRequest() {
        return new ProductRequestBuilder();
    }

    public ProductRequestBuilder withSku(String sku) {
        this.sku = sku;
        return this;
    }

    public ProductRequestBuilder withName(String name) {
        this.name = name;
        return this;
    }

    public ProductRequestBuilder withPrice(String price) {
        this.price = price;
        return this;
    }

    public ProductRequestBuilder withCategoryId(UUID categoryId) {
        this.categoryId = categoryId;
        return this;
    }

    public ProductRequest build() {
        return new ProductRequest(sku, name, price, categoryId);
    }

    public String json() {
        try {
            return JSON.writeValueAsString(build());
        } catch (JacksonException ex) {
            throw new IllegalStateException("request could not be serialized", ex);
        }
    }
}
