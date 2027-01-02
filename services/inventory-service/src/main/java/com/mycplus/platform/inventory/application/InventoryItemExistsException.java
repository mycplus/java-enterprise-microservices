package com.mycplus.platform.inventory.application;

import java.util.UUID;

public class InventoryItemExistsException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InventoryItemExistsException(UUID productId) {
        super("Inventory already exists for product " + productId + ".");
    }
}
