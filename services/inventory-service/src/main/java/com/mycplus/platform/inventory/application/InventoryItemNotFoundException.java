package com.mycplus.platform.inventory.application;

import java.util.UUID;

public class InventoryItemNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InventoryItemNotFoundException(UUID productId) {
        super("No inventory item exists for product " + productId + ".");
    }
}
