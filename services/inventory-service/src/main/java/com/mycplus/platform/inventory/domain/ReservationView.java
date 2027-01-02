package com.mycplus.platform.inventory.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A stored reservation and its lines, with lines in {@code product_id} order. */
public record ReservationView(
        UUID id,
        UUID orderId,
        ReservationStatus status,
        Instant expiresAt,
        List<ReservationLine> lines) {

    public ReservationView {
        lines = List.copyOf(lines);
    }
}
