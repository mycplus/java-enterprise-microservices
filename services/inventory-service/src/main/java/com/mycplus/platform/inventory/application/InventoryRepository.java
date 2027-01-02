package com.mycplus.platform.inventory.application;

import com.mycplus.platform.inventory.domain.InventoryItem;
import com.mycplus.platform.inventory.domain.ReservationLine;
import com.mycplus.platform.inventory.domain.ReservationView;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The stock store. Implementations own the transaction boundary and the lock order.
 *
 * <p>{@link #reserve} and {@link #release} must not read a stock row before their guarded update
 * in the same transaction: MariaDB 12.3.4 raises error 1020 for an update after any read when
 * another transaction changed the row. The implementation also ensures that a reservation's lines
 * are unique and sorted by {@code product_id}.
 */
public interface InventoryRepository {

    Optional<InventoryItem> findItem(UUID productId);

    List<InventoryItem> findLowStock(int threshold);

    void createItem(UUID productId, int onHand, String reason, Instant occurredAt);

    AdjustmentResult adjust(UUID productId, int delta, String reason, Instant occurredAt);

    /**
     * Stores a HELD reservation and moves all lines from available to reserved, or none of them.
     * A second call for the same order returns the first reservation unchanged.
     */
    ReservationView reserve(UUID orderId, List<ReservationLine> lines, Instant expiresAt);

    Optional<ReservationView> findReservation(UUID orderId);

    /** Marks a HELD reservation RELEASED and returns its units, once. */
    ReservationView release(UUID orderId);
}
