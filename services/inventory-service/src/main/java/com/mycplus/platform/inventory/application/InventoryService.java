package com.mycplus.platform.inventory.application;

import com.mycplus.platform.inventory.domain.InventoryItem;
import com.mycplus.platform.inventory.domain.ReservationLine;
import com.mycplus.platform.inventory.domain.ReservationView;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Stock use cases. Reservations and releases are application methods for now: Order Service will
 * call them from Article 13. There is deliberately no HTTP route for them.
 */
@Service
public class InventoryService {

    public static final int MAX_ON_HAND = 1_000_000;
    public static final int MAX_QUANTITY = 1_000_000;
    private static final int MAX_REASON_LENGTH = 255;

    private static final Comparator<InventoryItem> LOW_STOCK_ORDER = Comparator
            .comparingInt(InventoryItem::available)
            .thenComparing(item -> item.productId().toString());

    private final InventoryRepository repository;
    private final Clock clock;

    public InventoryService(InventoryRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** Advisory: a product is available when at least one unit is not reserved. */
    public boolean isAvailable(UUID productId) {
        Objects.requireNonNull(productId, "productId");
        return repository.findItem(productId).map(item -> item.available() > 0).orElse(false);
    }

    public InventoryItem getItem(UUID productId) {
        Objects.requireNonNull(productId, "productId");
        return repository.findItem(productId).orElseThrow(() -> new InventoryItemNotFoundException(productId));
    }

    public List<InventoryItem> lowStock(int threshold) {
        requireRange("threshold", threshold, 0, MAX_ON_HAND);
        return repository.findLowStock(threshold).stream().sorted(LOW_STOCK_ORDER).toList();
    }

    public InventoryItem createItem(UUID productId, int onHand, String reason) {
        Objects.requireNonNull(productId, "productId");
        requireRange("onHand", onHand, 0, MAX_ON_HAND);
        String cleanReason = requireReason(reason);
        repository.createItem(productId, onHand, cleanReason, clock.instant());
        return getItem(productId);
    }

    public InventoryItem adjust(UUID productId, int delta, String reason) {
        Objects.requireNonNull(productId, "productId");
        requireRange("delta", delta, -MAX_ON_HAND, MAX_ON_HAND);
        String cleanReason = requireReason(reason);
        AdjustmentResult result = repository.adjust(productId, delta, cleanReason, clock.instant());
        return switch (result.outcome()) {
            case ADJUSTED -> result.item();
            case NOT_FOUND -> throw new InventoryItemNotFoundException(productId);
            case BELOW_RESERVED -> throw new StockBelowReservedException(productId);
        };
    }

    /**
     * Reserves every line or none. Duplicate products are merged and the lines are sorted by
     * {@code product_id}, so every reservation takes row locks in the same order. Calling it again
     * for the same order returns the first reservation.
     */
    public ReservationView reserve(UUID orderId, List<ReservationLine> lines, Instant expiresAt) {
        Objects.requireNonNull(orderId, "orderId");
        Objects.requireNonNull(expiresAt, "expiresAt");
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("A reservation needs at least one line.");
        }
        Map<UUID, Integer> merged = new TreeMap<>();
        for (ReservationLine line : lines) {
            if (line == null || line.productId() == null) {
                throw new IllegalArgumentException("Every reservation line needs a productId.");
            }
            requireRange("quantity", line.quantity(), 1, MAX_QUANTITY);
            merged.merge(line.productId(), line.quantity(), Math::addExact);
        }
        for (Integer quantity : merged.values()) {
            requireRange("quantity", quantity, 1, MAX_QUANTITY);
        }
        List<ReservationLine> sorted = merged.entrySet().stream()
                .map(entry -> new ReservationLine(entry.getKey(), entry.getValue()))
                .toList();
        return repository.reserve(orderId, sorted, expiresAt);
    }

    /** Releases the order's reservation once. Releasing it again changes nothing. */
    public ReservationView release(UUID orderId) {
        Objects.requireNonNull(orderId, "orderId");
        return repository.release(orderId);
    }

    /** The stored reservation for an order, if it exists. Used by the tests and by later articles. */
    public Optional<ReservationView> findReservation(UUID orderId) {
        Objects.requireNonNull(orderId, "orderId");
        return repository.findReservation(orderId);
    }

    private static String requireReason(String reason) {
        if (reason == null) {
            throw new IllegalArgumentException("A reason is required.");
        }
        String trimmed = reason.strip();
        if (trimmed.isEmpty() || trimmed.length() > MAX_REASON_LENGTH || trimmed.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("The reason must be 1 to 255 printable characters.");
        }
        return trimmed;
    }

    private static void requireRange(String name, int value, int minimum, int maximum) {
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException(name + " must be between " + minimum + " and " + maximum + ".");
        }
    }
}
