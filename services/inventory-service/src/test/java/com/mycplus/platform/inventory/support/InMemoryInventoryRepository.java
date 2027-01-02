package com.mycplus.platform.inventory.support;

import com.mycplus.platform.inventory.application.AdjustmentResult;
import com.mycplus.platform.inventory.application.InsufficientStockException;
import com.mycplus.platform.inventory.application.InventoryItemExistsException;
import com.mycplus.platform.inventory.application.InventoryRepository;
import com.mycplus.platform.inventory.application.InventoryService;
import com.mycplus.platform.inventory.application.ReservationNotFoundException;
import com.mycplus.platform.inventory.domain.InventoryItem;
import com.mycplus.platform.inventory.domain.ReservationLine;
import com.mycplus.platform.inventory.domain.ReservationStatus;
import com.mycplus.platform.inventory.domain.ReservationView;

import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * In-memory port for HTTP, security, OpenAPI and real-token tests. The MariaDB tests exercise the
 * real SQL, locking and audit trail; this fake keeps the payload tests fast and atomic.
 */
public class InMemoryInventoryRepository implements InventoryRepository {

    private final Map<UUID, InventoryItem> items = new LinkedHashMap<>();
    private final Map<UUID, ReservationView> reservationsByOrder = new LinkedHashMap<>();

    @Override
    public synchronized Optional<InventoryItem> findItem(UUID productId) {
        return Optional.ofNullable(items.get(productId));
    }

    @Override
    public synchronized List<InventoryItem> findLowStock(int threshold) {
        return items.values().stream()
                .filter(item -> item.available() <= threshold)
                .toList();
    }

    @Override
    public synchronized void createItem(UUID productId, int onHand, String reason, Instant occurredAt) {
        if (items.containsKey(productId)) {
            throw new InventoryItemExistsException(productId);
        }
        items.put(productId, new InventoryItem(productId, onHand, 0, 0L));
    }

    @Override
    public synchronized AdjustmentResult adjust(UUID productId, int delta, String reason, Instant occurredAt) {
        InventoryItem item = items.get(productId);
        if (item == null) {
            return AdjustmentResult.notFound();
        }
        int newOnHand = item.onHand() + delta;
        if (newOnHand < item.reserved() || newOnHand > InventoryService.MAX_ON_HAND) {
            return AdjustmentResult.outOfRange();
        }
        InventoryItem adjusted = new InventoryItem(productId, newOnHand, item.reserved(), item.version());
        items.put(productId, adjusted);
        return AdjustmentResult.adjusted(adjusted);
    }

    @Override
    public synchronized ReservationView reserve(UUID orderId, List<ReservationLine> lines, Instant expiresAt) {
        ReservationView existing = reservationsByOrder.get(orderId);
        if (existing != null) {
            return existing;
        }
        for (ReservationLine line : lines) {
            InventoryItem item = items.get(line.productId());
            if (item == null || item.available() < line.quantity()) {
                throw new InsufficientStockException(line.productId(), line.quantity());
            }
        }
        for (ReservationLine line : lines) {
            InventoryItem item = items.get(line.productId());
            items.put(line.productId(), new InventoryItem(
                    item.productId(), item.onHand(), item.reserved() + line.quantity(), item.version()));
        }
        List<ReservationLine> sorted = lines.stream()
                .sorted(Comparator.comparing(ReservationLine::productId))
                .toList();
        ReservationView view = new ReservationView(
                UUID.randomUUID(), orderId, ReservationStatus.HELD, expiresAt, sorted);
        reservationsByOrder.put(orderId, view);
        return view;
    }

    @Override
    public synchronized Optional<ReservationView> findReservation(UUID orderId) {
        return Optional.ofNullable(reservationsByOrder.get(orderId));
    }

    @Override
    public synchronized ReservationView release(UUID orderId) {
        ReservationView existing = reservationsByOrder.get(orderId);
        if (existing == null) {
            throw new ReservationNotFoundException(orderId);
        }
        if (existing.status() == ReservationStatus.RELEASED) {
            return existing;
        }
        for (ReservationLine line : existing.lines()) {
            InventoryItem item = items.get(line.productId());
            if (item == null || item.reserved() < line.quantity()) {
                throw new IllegalStateException("Reserved units are lower than the stored reservation.");
            }
            items.put(line.productId(), new InventoryItem(
                    item.productId(), item.onHand(), item.reserved() - line.quantity(), item.version()));
        }
        ReservationView released = new ReservationView(
                existing.id(), existing.orderId(), ReservationStatus.RELEASED, existing.expiresAt(), existing.lines());
        reservationsByOrder.put(orderId, released);
        return released;
    }

    public synchronized void clear() {
        items.clear();
        reservationsByOrder.clear();
    }
}
