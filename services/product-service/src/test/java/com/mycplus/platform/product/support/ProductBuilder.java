package com.mycplus.platform.product.support;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.domain.Money;
import com.mycplus.platform.product.domain.Product;
import com.mycplus.platform.product.domain.PublicationStatus;
import com.mycplus.platform.product.domain.Sku;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Builds a real product through the domain operations. The id stays server-generated.
 */
public final class ProductBuilder {

    private String sku = "DSK-BUILDER-01";
    private String name = "Builder Desk";
    private String price = "100.00";
    private UUID categoryId = CatalogFixtures.DESKS;
    private PublicationStatus status = PublicationStatus.DRAFT;
    private Instant createdAt = MutableClock.T0;
    private Instant updatedAt = MutableClock.T0;

    private ProductBuilder() {
    }

    public static ProductBuilder aDraftProduct() {
        return new ProductBuilder();
    }

    public static ProductBuilder anActiveProduct() {
        return new ProductBuilder().withStatus(PublicationStatus.ACTIVE);
    }

    public static ProductBuilder anArchivedProduct() {
        return new ProductBuilder().withStatus(PublicationStatus.ARCHIVED);
    }

    public ProductBuilder withSku(String sku) {
        this.sku = sku;
        return this;
    }

    public ProductBuilder withName(String name) {
        this.name = name;
        return this;
    }

    public ProductBuilder withPrice(String price) {
        this.price = price;
        return this;
    }

    public ProductBuilder withCategoryId(UUID categoryId) {
        this.categoryId = categoryId;
        return this;
    }

    public ProductBuilder withStatus(PublicationStatus status) {
        this.status = Objects.requireNonNull(status, "status must not be null");
        return this;
    }

    public ProductBuilder createdAt(Instant createdAt) {
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        return this;
    }

    public ProductBuilder updatedAt(Instant updatedAt) {
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        return this;
    }

    public Product build() {
        if (createdAt == null || updatedAt == null) {
            throw new IllegalStateException("createdAt and updatedAt are required");
        }
        if (updatedAt.isBefore(createdAt)) {
            throw new IllegalArgumentException("updatedAt must not be before createdAt");
        }
        Product product = Product.create(
                new Sku(sku), name, Money.usd(price), categoryId, createdAt);
        return switch (status) {
            case DRAFT -> updatedAt.equals(createdAt)
                    ? product
                    : product.withDetails(product.sku(), product.name(), product.price(),
                            product.categoryId(), updatedAt);
            case ACTIVE -> product.publish(updatedAt);
            case ARCHIVED -> product.publish(createdAt).archive(updatedAt);
        };
    }
}
