package com.mycplus.platform.inventory.locking;

import com.mycplus.platform.inventory.application.InventoryService;
import com.mycplus.platform.inventory.domain.ReservationLine;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The production path: one guarded UPDATE per line, no retry and no read before the update. */
public class GuardedReservationApproach implements ReservationApproach {

    private final InventoryService service;

    public GuardedReservationApproach(InventoryService service) {
        this.service = service;
    }

    @Override
    public String name() {
        return "guarded update";
    }

    @Override
    public void reserve(UUID orderId, List<ReservationLine> lines, Instant expiresAt) {
        service.reserve(orderId, lines, expiresAt);
    }
}
