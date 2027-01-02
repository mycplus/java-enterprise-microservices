package com.mycplus.platform.inventory.infrastructure.persistence;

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
import org.springframework.context.annotation.Profile;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The MariaDB store. Writes that can race are single guarded statements run in an explicit
 * transaction before any read of the same row. The test-only optimistic and pessimistic versions
 * live in the test sources. Every guarded statement raises {@code version}, so that saving an entity
 * loaded earlier fails instead of overwriting the new counts.
 */
@Repository
@Profile("!test")
public class JpaInventoryRepository implements InventoryRepository {

    private static final int MAX_RESERVATION_ATTEMPTS = 3;

    private static final String INSERT_ITEM = """
            INSERT INTO inventory_item (product_id, on_hand, reserved, version)
            VALUES (?, ?, 0, 0)
            """;
    private static final String INSERT_MOVEMENT = """
            INSERT INTO stock_movement (id, product_id, delta, on_hand_after, reason, occurred_at)
            VALUES (?, ?, ?, ?, ?, ?)
            """;
    private static final String GUARDED_ADJUST = """
            UPDATE inventory_item SET on_hand = on_hand + ?, version = version + 1
            WHERE product_id = ? AND on_hand + ? >= reserved AND on_hand + ? <= ?
            """;
    private static final String READ_ITEM = """
            SELECT product_id, on_hand, reserved, version FROM inventory_item WHERE product_id = ?
            """;
    private static final String ITEM_EXISTS = "SELECT COUNT(*) FROM inventory_item WHERE product_id = ?";
    private static final String INSERT_RESERVATION = """
            INSERT INTO stock_reservation (id, order_id, status, expires_at)
            VALUES (?, ?, 'HELD', ?)
            """;
    private static final String GUARDED_RESERVE = """
            UPDATE inventory_item SET reserved = reserved + ?, version = version + 1
            WHERE product_id = ? AND on_hand - reserved >= ?
            """;
    private static final String INSERT_LINE = """
            INSERT INTO stock_reservation_line (reservation_id, product_id, quantity)
            VALUES (?, ?, ?)
            """;
    private static final String SELECT_RESERVATION = """
            SELECT id, order_id, status, expires_at FROM stock_reservation WHERE order_id = ?
            """;
    private static final String SELECT_LINES = """
            SELECT product_id, quantity FROM stock_reservation_line WHERE reservation_id = ?
            """;
    private static final String MARK_RELEASED = """
            UPDATE stock_reservation SET status = 'RELEASED'
            WHERE order_id = ? AND status = 'HELD'
            """;
    private static final String GUARDED_RELEASE = """
            UPDATE inventory_item SET reserved = reserved - ?, version = version + 1
            WHERE product_id = ? AND reserved >= ?
            """;

    private final InventoryItemJpaRepository items;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;

    public JpaInventoryRepository(
            InventoryItemJpaRepository items,
            JdbcTemplate jdbc,
            PlatformTransactionManager transactionManager) {
        this.items = items;
        this.jdbc = jdbc;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    @Override
    public Optional<InventoryItem> findItem(UUID productId) {
        return items.findById(productId).map(JpaInventoryRepository::toDomain);
    }

    @Override
    public List<InventoryItem> findLowStock(int threshold) {
        return items.findLowStock(threshold).stream().map(JpaInventoryRepository::toDomain).toList();
    }

    @Override
    public void createItem(UUID productId, int onHand, String reason, Instant occurredAt) {
        try {
            transactions.executeWithoutResult(status -> {
                jdbc.update(INSERT_ITEM, productId.toString(), onHand);
                jdbc.update(INSERT_MOVEMENT, UUID.randomUUID().toString(), productId.toString(),
                        onHand, onHand, reason, utc(occurredAt));
            });
        }
        catch (DuplicateKeyException ex) {
            throw new InventoryItemExistsException(productId);
        }
    }

    @Override
    public AdjustmentResult adjust(UUID productId, int delta, String reason, Instant occurredAt) {
        return transactions.execute(status -> {
            int changed = jdbc.update(GUARDED_ADJUST, delta, productId.toString(), delta, delta,
                    InventoryService.MAX_ON_HAND);
            if (changed == 0) {
                Integer existing = jdbc.queryForObject(ITEM_EXISTS, Integer.class, productId.toString());
                return existing != null && existing > 0
                        ? AdjustmentResult.outOfRange()
                        : AdjustmentResult.notFound();
            }
            InventoryItem item = readItem(productId)
                    .orElseThrow(() -> new IllegalStateException("The adjusted item disappeared."));
            jdbc.update(INSERT_MOVEMENT, UUID.randomUUID().toString(), productId.toString(),
                    delta, item.onHand(), reason, utc(occurredAt));
            return AdjustmentResult.adjusted(item);
        });
    }

    @Override
    public ReservationView reserve(UUID orderId, List<ReservationLine> lines, Instant expiresAt) {
        for (int attempt = 1; ; attempt++) {
            try {
                return reserveOnce(orderId, lines, expiresAt);
            }
            catch (CannotAcquireLockException ex) {
                // A deadlock (1213) rolls the whole transaction back. It can still happen when
                // many transactions insert random order ids into the unique order_id index, so
                // the whole transaction is tried again, not just one statement.
                if (attempt >= MAX_RESERVATION_ATTEMPTS) {
                    throw ex;
                }
            }
        }
    }

    private ReservationView reserveOnce(UUID orderId, List<ReservationLine> lines, Instant expiresAt) {
        UUID reservationId = UUID.randomUUID();
        try {
            return transactions.execute(status -> {
                jdbc.update(INSERT_RESERVATION, reservationId.toString(), orderId.toString(), utc(expiresAt));
                for (ReservationLine line : lines) {
                    int changed = jdbc.update(GUARDED_RESERVE, line.quantity(), line.productId().toString(),
                            line.quantity());
                    if (changed == 0) {
                        throw new InsufficientStockException(line.productId(), line.quantity());
                    }
                }
                for (ReservationLine line : lines) {
                    jdbc.update(INSERT_LINE, reservationId.toString(), line.productId().toString(), line.quantity());
                }
                return new ReservationView(reservationId, orderId, ReservationStatus.HELD, expiresAt, lines);
            });
        }
        catch (DuplicateKeyException ex) {
            // The order was reserved between the caller's attempt and this insert. The unique key
            // on order_id rolls the attempt back; the first stored reservation is the answer.
            return findReservation(orderId).orElseThrow(() -> ex);
        }
    }

    @Override
    public Optional<ReservationView> findReservation(UUID orderId) {
        List<StoredReservation> headers = jdbc.query(SELECT_RESERVATION, (rs, rowNumber) -> new StoredReservation(
                UUID.fromString(rs.getString("id")),
                UUID.fromString(rs.getString("order_id")),
                ReservationStatus.valueOf(rs.getString("status")),
                rs.getObject("expires_at", LocalDateTime.class).toInstant(ZoneOffset.UTC)), orderId.toString());
        if (headers.isEmpty()) {
            return Optional.empty();
        }
        StoredReservation header = headers.getFirst();
        List<ReservationLine> lines = jdbc.query(SELECT_LINES, (rs, rowNumber) -> new ReservationLine(
                        UUID.fromString(rs.getString("product_id")), rs.getInt("quantity")),
                header.id().toString()).stream()
                .sorted(Comparator.comparing(ReservationLine::productId))
                .toList();
        return Optional.of(new ReservationView(
                header.id(), header.orderId(), header.status(), header.expiresAt(), lines));
    }

    @Override
    public ReservationView release(UUID orderId) {
        ReservationView existing = findReservation(orderId)
                .orElseThrow(() -> new ReservationNotFoundException(orderId));
        if (existing.status() == ReservationStatus.RELEASED) {
            return existing;
        }
        transactions.executeWithoutResult(status -> {
            int changed = jdbc.update(MARK_RELEASED, orderId.toString());
            if (changed == 0) {
                return;
            }
            for (ReservationLine line : existing.lines()) {
                int updated = jdbc.update(GUARDED_RELEASE, line.quantity(),
                        line.productId().toString(), line.quantity());
                if (updated == 0) {
                    throw new IllegalStateException(
                            "Reserved units are lower than the stored reservation for product " + line.productId() + ".");
                }
            }
        });
        return findReservation(orderId)
                .orElseThrow(() -> new IllegalStateException("The reservation disappeared during release."));
    }

    private Optional<InventoryItem> readItem(UUID productId) {
        return jdbc.query(READ_ITEM, rs -> {
            if (!rs.next()) {
                return Optional.<InventoryItem>empty();
            }
            return Optional.of(new InventoryItem(
                    UUID.fromString(rs.getString("product_id")),
                    rs.getInt("on_hand"),
                    rs.getInt("reserved"),
                    rs.getLong("version")));
        }, productId.toString());
    }

    private static InventoryItem toDomain(InventoryItemEntity entity) {
        return new InventoryItem(
                entity.getProductId(),
                entity.getOnHand(),
                entity.getReserved(),
                entity.getVersion() == null ? 0L : entity.getVersion());
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private record StoredReservation(
            UUID id, UUID orderId, ReservationStatus status, Instant expiresAt) {
    }
}
