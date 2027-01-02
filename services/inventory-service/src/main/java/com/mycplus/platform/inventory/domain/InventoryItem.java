package com.mycplus.platform.inventory.domain;

import java.util.UUID;

/**
 * One stock row. {@code onHand} is the physical count, {@code reserved} the units promised to HELD
 * reservations. The invariant {@code onHand >= reserved >= 0} holds after every commit.
 */
public record InventoryItem(UUID productId, int onHand, int reserved, long version) {

    public int available() {
        return onHand - reserved;
    }
}
