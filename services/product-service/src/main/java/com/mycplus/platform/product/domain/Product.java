package com.mycplus.platform.product.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A catalog product. The product is an entity: its UUID identifies it while its details and
 * publication state change.
 *
 * <p>A new product starts as a draft. Status changes go through {@link #publish(Instant)},
 * {@link #unpublish(Instant)} and {@link #archive(Instant)}. Archived products are read-only. The product
 * model checks what one product can know; uniqueness, category existence and the tree rule
 * are catalog-level invariants.
 */
public final class Product {

    private static final int MAX_NAME_LENGTH = 120;

    private final UUID id;
    private final Sku sku;
    private final String name;
    private final Money price;
    private final UUID categoryId;
    private final PublicationStatus status;
    private final Instant createdAt;
    private final Instant updatedAt;

    private Product(
            UUID id,
            Sku sku,
            String name,
            Money price,
            UUID categoryId,
            PublicationStatus status,
            Instant createdAt,
            Instant updatedAt) {
        if (id == null) {
            throw new IllegalArgumentException("product id must not be null");
        }
        if (sku == null) {
            throw new IllegalArgumentException("SKU must not be null");
        }
        this.name = normalizedName(name);
        if (price == null) {
            throw new IllegalArgumentException("price must not be null");
        }
        if (!price.isPositive()) {
            throw new IllegalArgumentException("price must be positive");
        }
        if (categoryId == null) {
            throw new IllegalArgumentException("category id must not be null");
        }
        if (status == null) {
            throw new IllegalArgumentException("publication status must not be null");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("created time must not be null");
        }
        if (updatedAt == null) {
            throw new IllegalArgumentException("updated time must not be null");
        }
        this.id = id;
        this.sku = sku;
        this.price = price;
        this.categoryId = categoryId;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Product create(Sku sku, String name, Money price, UUID categoryId, Instant now) {
        return new Product(
                UUID.randomUUID(), sku, name, price, categoryId, PublicationStatus.DRAFT, now, now);
    }

    /**
     * Restores a stored product without replaying its publication history.
     *
     * <p>The persistence adapter uses this factory after reading a row. The product rules still
     * validate its values; only the status transitions are not replayed.
     */
    public static Product reconstitute(
            UUID id,
            Sku sku,
            String name,
            Money price,
            UUID categoryId,
            PublicationStatus status,
            Instant createdAt,
            Instant updatedAt) {
        return new Product(id, sku, name, price, categoryId, status, createdAt, updatedAt);
    }

    public Product withDetails(
            Sku newSku, String newName, Money newPrice, UUID newCategoryId, Instant now) {
        if (status == PublicationStatus.ARCHIVED) {
            throw new IllegalStateException("an archived product cannot be edited");
        }
        return new Product(id, newSku, newName, newPrice, newCategoryId, status, createdAt, now);
    }

    public Product publish(Instant now) {
        return transitionTo(PublicationStatus.ACTIVE, now);
    }

    public Product unpublish(Instant now) {
        return transitionTo(PublicationStatus.DRAFT, now);
    }

    public Product archive(Instant now) {
        return transitionTo(PublicationStatus.ARCHIVED, now);
    }

    private Product transitionTo(PublicationStatus target, Instant now) {
        if (!status.canTransitionTo(target)) {
            throw new IllegalStateException(
                    "cannot change publication status from " + status + " to " + target);
        }
        return new Product(id, sku, name, price, categoryId, target, createdAt, now);
    }

    private static String normalizedName(String value) {
        if (value == null) {
            throw new IllegalArgumentException("product name must not be null");
        }
        String normalized = value.strip();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("product name must not be blank");
        }
        if (normalized.codePointCount(0, normalized.length()) > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "product name must be at most " + MAX_NAME_LENGTH + " characters");
        }
        if (normalized.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("product name must not contain control characters");
        }
        return normalized;
    }

    public UUID id() {
        return id;
    }

    public Sku sku() {
        return sku;
    }

    public String name() {
        return name;
    }

    public Money price() {
        return price;
    }

    public UUID categoryId() {
        return categoryId;
    }

    public PublicationStatus status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Product product)) {
            return false;
        }
        return id.equals(product.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Product[id=" + id
                + ", sku=" + sku
                + ", name=" + name
                + ", price=" + price
                + ", categoryId=" + categoryId
                + ", status=" + status
                + ", createdAt=" + createdAt
                + ", updatedAt=" + updatedAt
                + "]";
    }
}
