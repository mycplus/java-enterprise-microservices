package com.mycplus.platform.product.domain;

/**
 * Publication state of a product.
 *
 * <p>Draft and active products can move between those states. Both can be archived, and an
 * archived product is terminal.
 */
public enum PublicationStatus {
    DRAFT,
    ACTIVE,
    ARCHIVED;

    public boolean canTransitionTo(PublicationStatus target) {
        if (target == null) {
            throw new IllegalArgumentException("target status must not be null");
        }
        return switch (this) {
            case DRAFT -> target == ACTIVE || target == ARCHIVED;
            case ACTIVE -> target == DRAFT || target == ARCHIVED;
            case ARCHIVED -> false;
        };
    }
}
