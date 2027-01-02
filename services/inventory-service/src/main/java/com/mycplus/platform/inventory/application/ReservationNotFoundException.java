package com.mycplus.platform.inventory.application;

import java.util.UUID;

public class ReservationNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ReservationNotFoundException(UUID orderId) {
        super("No reservation exists for order " + orderId + ".");
    }
}
