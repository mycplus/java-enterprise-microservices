package com.mycplus.platform.inventory.application;

import java.util.UUID;

/** The guarded update changed no row: the product does not have enough available stock. */
public class InsufficientStockException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final UUID productId;

    public InsufficientStockException(UUID productId, int requested) {
        super("Not enough available stock for product " + productId + " (requested " + requested + ").");
        this.productId = productId;
    }

    public UUID productId() {
        return productId;
    }
}
