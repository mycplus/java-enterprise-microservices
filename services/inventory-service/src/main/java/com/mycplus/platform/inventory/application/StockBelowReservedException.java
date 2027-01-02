package com.mycplus.platform.inventory.application;

import java.util.UUID;

public class StockBelowReservedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public StockBelowReservedException(UUID productId) {
        super("The adjustment would leave on hand below reserved stock for product " + productId + ".");
    }
}
