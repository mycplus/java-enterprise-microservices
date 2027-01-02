package com.mycplus.platform.inventory.domain;

import java.util.UUID;

/** One product and quantity in an order's reservation. */
public record ReservationLine(UUID productId, int quantity) {
}
