package com.mycplus.platform.product.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * A node in the product category tree.
 *
 * <p>A category names its parent by id. Rejecting a self-parent here prevents the simplest
 * cycle. Checking that a set of categories forms a tree, and that a parent exists, belongs to
 * the catalog implementation that stores the nodes.
 */
public record Category(UUID id, String name, UUID parentId) {

    private static final int MAX_NAME_LENGTH = 80;

    public Category {
        if (id == null) {
            throw new IllegalArgumentException("category id must not be null");
        }
        name = normalizedName(name);
        if (id.equals(parentId)) {
            throw new IllegalArgumentException("a category cannot be its own parent");
        }
    }

    private static String normalizedName(String value) {
        if (value == null) {
            throw new IllegalArgumentException("category name must not be null");
        }
        String normalized = value.strip();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("category name must not be blank");
        }
        if (normalized.codePointCount(0, normalized.length()) > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "category name must be at most " + MAX_NAME_LENGTH + " characters");
        }
        if (normalized.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("category name must not contain control characters");
        }
        return normalized;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Category category)) {
            return false;
        }
        return id.equals(category.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Category[id=" + id + ", name=" + name + ", parentId=" + parentId + "]";
    }
}
