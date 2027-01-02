package com.mycplus.platform.inventory.persistence;

import com.mycplus.platform.inventory.application.InsufficientStockException;
import com.mycplus.platform.inventory.application.InventoryItemExistsException;
import com.mycplus.platform.inventory.application.InventoryItemNotFoundException;
import com.mycplus.platform.inventory.application.InventoryService;
import com.mycplus.platform.inventory.application.ReservationNotFoundException;
import com.mycplus.platform.inventory.application.StockOutOfRangeException;
import com.mycplus.platform.inventory.domain.InventoryItem;
import com.mycplus.platform.inventory.domain.ReservationLine;
import com.mycplus.platform.inventory.domain.ReservationStatus;
import com.mycplus.platform.inventory.domain.ReservationView;
import com.mycplus.platform.inventory.infrastructure.persistence.InventoryItemEntity;
import com.mycplus.platform.inventory.infrastructure.persistence.InventoryItemJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mariadb.MariaDBContainer;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * MariaDB tests for the guarded update, the reservation rules, the audit trail and the schema.
 * Reservation calls are application calls on purpose: no HTTP route reserves stock yet.
 */
@SpringBootTest
@ActiveProfiles("it")
@Testcontainers(disabledWithoutDocker = false)
class InventoryPersistenceIT {

    private static final UUID SEED_PRODUCT = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SEED_MOVEMENT = UUID.fromString("00000000-0000-0000-0000-000000000101");

    @Container
    static final MariaDBContainer DATABASE = new MariaDBContainer("mariadb:12.3.4")
            .withDatabaseName("inventory_db")
            .withUsername("inventory_app")
            .withPassword("test-inventory-password")
            .withStartupTimeout(Duration.ofMinutes(3));

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
    }

    @Autowired
    private InventoryService service;

    @Autowired
    private InventoryItemJpaRepository items;

    @Autowired
    private JdbcTemplate jdbc;

    @Value("${spring.jpa.hibernate.ddl-auto}")
    private String ddlAuto;

    @BeforeEach
    void resetNonSeedRows() {
        jdbc.update("DELETE FROM stock_reservation_line");
        jdbc.update("DELETE FROM stock_reservation");
        jdbc.update("DELETE FROM stock_movement WHERE product_id <> ?", SEED_PRODUCT.toString());
        jdbc.update("DELETE FROM inventory_item WHERE product_id <> ?", SEED_PRODUCT.toString());
        jdbc.update("DELETE FROM stock_movement WHERE product_id = ? AND id <> ?",
                SEED_PRODUCT.toString(), SEED_MOVEMENT.toString());
        jdbc.update("UPDATE inventory_item SET on_hand = 5, reserved = 0, version = 0 WHERE product_id = ?",
                SEED_PRODUCT.toString());
    }

    @Test
    void flywayCreatesTheSchemaAndTheSeedWithSnapshotIsolationOn() {
        assertThat(ddlAuto).isEqualTo("validate");
        Integer tables = jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = 'inventory_db'
                  AND table_name IN ('inventory_item', 'stock_reservation', 'stock_reservation_line',
                                     'stock_movement', 'flyway_schema_history')
                """, Integer.class);
        assertThat(tables).isEqualTo(5);
        Integer migrations = jdbc.queryForObject(
                "SELECT COUNT(*) FROM inventory_db.flyway_schema_history WHERE success = 1", Integer.class);
        assertThat(migrations).isEqualTo(2);

        InventoryItem seed = service.getItem(SEED_PRODUCT);
        assertThat(seed.onHand()).isEqualTo(5);
        assertThat(seed.reserved()).isZero();
        assertThat(seed.available()).isEqualTo(5);
        List<Movement> seedMovements = movements(SEED_PRODUCT);
        assertThat(seedMovements).containsExactly(new Movement(5, 5, "Initial stock"));

        assertThat(jdbc.queryForObject("SELECT @@innodb_snapshot_isolation", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT @@transaction_isolation", String.class))
                .isEqualTo("REPEATABLE-READ");
        assertThat(jdbc.queryForObject("SELECT VERSION()", String.class)).contains("12.3.4");
    }

    @Test
    void schemaRejectsRowsThatBreakTheInvariants() {
        assertConstraint("ck_inventory_item_counts",
                () -> jdbc.update("UPDATE inventory_item SET reserved = on_hand + 1 WHERE product_id = ?",
                        SEED_PRODUCT.toString()));
        assertConstraint("ck_inventory_item_counts",
                () -> jdbc.update("UPDATE inventory_item SET reserved = -1 WHERE product_id = ?",
                        SEED_PRODUCT.toString()));
        assertConstraint("ck_stock_movement_after",
                () -> jdbc.update("""
                        INSERT INTO stock_movement (id, product_id, delta, on_hand_after, reason, occurred_at)
                        VALUES (?, ?, -1, -1, 'Bad row', NOW(6))
                        """, UUID.randomUUID().toString(), UUID.randomUUID().toString()));
        assertConstraint("ck_stock_movement_reason",
                () -> jdbc.update("""
                        INSERT INTO stock_movement (id, product_id, delta, on_hand_after, reason, occurred_at)
                        VALUES (?, ?, 1, 1, '   ', NOW(6))
                        """, UUID.randomUUID().toString(), UUID.randomUUID().toString()));

        UUID orderId = UUID.randomUUID();
        UUID reservationId = UUID.randomUUID();
        assertConstraint("ck_stock_reservation_status",
                () -> jdbc.update("""
                        INSERT INTO stock_reservation (id, order_id, status, expires_at)
                        VALUES (?, ?, 'MAYBE', NOW(6))
                        """, reservationId.toString(), orderId.toString()));

        jdbc.update("""
                INSERT INTO stock_reservation (id, order_id, status, expires_at)
                VALUES (?, ?, 'HELD', NOW(6))
                """, reservationId.toString(), orderId.toString());
        assertConstraint("uq_stock_reservation_order",
                () -> jdbc.update("""
                        INSERT INTO stock_reservation (id, order_id, status, expires_at)
                        VALUES (?, ?, 'HELD', NOW(6))
                        """, UUID.randomUUID().toString(), orderId.toString()));
        assertConstraint("ck_stock_reservation_line_quantity",
                () -> jdbc.update("""
                        INSERT INTO stock_reservation_line (reservation_id, product_id, quantity)
                        VALUES (?, ?, 0)
                        """, reservationId.toString(), SEED_PRODUCT.toString()));
        assertConstraint("fk_stock_reservation_line_reservation",
                () -> jdbc.update("""
                        INSERT INTO stock_reservation_line (reservation_id, product_id, quantity)
                        VALUES (?, ?, 1)
                        """, UUID.randomUUID().toString(), SEED_PRODUCT.toString()));

        jdbc.update("""
                INSERT INTO stock_reservation_line (reservation_id, product_id, quantity)
                VALUES (?, ?, 1)
                """, reservationId.toString(), SEED_PRODUCT.toString());
        assertThatThrownBy(
                () -> jdbc.update("""
                        INSERT INTO stock_reservation_line (reservation_id, product_id, quantity)
                        VALUES (?, ?, 2)
                        """, reservationId.toString(), SEED_PRODUCT.toString()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void createAndAdjustAuditEveryChangeWithItsReason() {
        UUID productId = UUID.randomUUID();
        Instant before = Instant.now();
        InventoryItem created = service.createItem(productId, 10, "  Delivery one  ");
        assertThat(created.onHand()).isEqualTo(10);
        assertThat(created.reserved()).isZero();
        assertThat(created.version()).isZero();
        assertThat(movements(productId)).containsExactly(new Movement(10, 10, "Delivery one"));
        assertThatThrownBy(() -> service.createItem(productId, 4, "Again"))
                .isInstanceOf(InventoryItemExistsException.class);
        assertThat(movements(productId)).hasSize(1);

        service.adjust(productId, 3, "Delivery two");
        service.adjust(productId, -5, "Damaged in the warehouse");
        InventoryItem zeroChange = service.adjust(productId, 0, "Counted, no change");
        assertThat(zeroChange.onHand()).isEqualTo(8);
        assertThat(movements(productId)).containsExactlyInAnyOrder(
                new Movement(10, 10, "Delivery one"),
                new Movement(3, 13, "Delivery two"),
                new Movement(-5, 8, "Damaged in the warehouse"),
                new Movement(0, 8, "Counted, no change"));

        Instant occurredAt = jdbc.queryForObject("""
                SELECT occurred_at FROM stock_movement
                WHERE product_id = ? AND reason = 'Delivery one'
                """, (rs, rowNumber) -> rs.getObject("occurred_at", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                productId.toString());
        assertThat(occurredAt).isCloseTo(before, within(60, ChronoUnit.SECONDS));

        UUID reservedProduct = UUID.randomUUID();
        service.createItem(reservedProduct, 3, "Delivery");
        ReservationView held = service.reserve(UUID.randomUUID(),
                List.of(new ReservationLine(reservedProduct, 2)),
                Instant.now().plus(15, ChronoUnit.MINUTES));
        assertThat(held.status()).isEqualTo(ReservationStatus.HELD);

        assertThatThrownBy(() -> service.adjust(reservedProduct, -2, "Too much"))
                .isInstanceOf(StockOutOfRangeException.class);
        InventoryItem unchanged = service.getItem(reservedProduct);
        assertThat(unchanged.onHand()).isEqualTo(3);
        assertThat(unchanged.reserved()).isEqualTo(2);
        assertThat(movements(reservedProduct)).hasSize(1);

        InventoryItem atLimit = service.adjust(reservedProduct, -1, "One broken box");
        assertThat(atLimit.onHand()).isEqualTo(2);
        assertThat(atLimit.available()).isZero();
        assertThatThrownBy(() -> service.adjust(reservedProduct, -1, "One more"))
                .isInstanceOf(StockOutOfRangeException.class);
        assertThat(service.getItem(reservedProduct).onHand()).isEqualTo(2);

        UUID unknown = UUID.randomUUID();
        assertThatThrownBy(() -> service.adjust(unknown, 1, "Delivery"))
                .isInstanceOf(InventoryItemNotFoundException.class);
        assertThatThrownBy(() -> service.getItem(unknown)).isInstanceOf(InventoryItemNotFoundException.class);
        assertThatThrownBy(() -> service.adjust(reservedProduct, 1, "   "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void reserveMergesDuplicateProductsSortsLinesAndStoresExpiry() {
        UUID first = UUID.fromString("00000000-0000-0000-0000-0000000000b1");
        UUID second = UUID.fromString("00000000-0000-0000-0000-0000000000b2");
        service.createItem(first, 5, "Delivery");
        service.createItem(second, 5, "Delivery");
        UUID orderId = UUID.randomUUID();
        Instant expiresAt = Instant.parse("2027-06-01T12:34:56.123456Z");

        ReservationView reservation = service.reserve(orderId, List.of(
                new ReservationLine(second, 1),
                new ReservationLine(first, 2),
                new ReservationLine(second, 2),
                new ReservationLine(first, 1)), expiresAt);

        assertThat(reservation.orderId()).isEqualTo(orderId);
        assertThat(reservation.status()).isEqualTo(ReservationStatus.HELD);
        assertThat(reservation.expiresAt()).isEqualTo(expiresAt);
        assertThat(reservation.lines()).containsExactly(
                new ReservationLine(first, 3), new ReservationLine(second, 3));
        assertThat(service.getItem(first).reserved()).isEqualTo(3);
        assertThat(service.getItem(second).reserved()).isEqualTo(3);
        assertThat(service.getItem(first).available()).isEqualTo(2);

        LocalDateTime storedExpiry = jdbc.queryForObject(
                "SELECT expires_at FROM stock_reservation WHERE order_id = ?",
                (rs, rowNumber) -> rs.getObject("expires_at", LocalDateTime.class), orderId.toString());
        assertThat(storedExpiry).isEqualTo(LocalDateTime.ofInstant(expiresAt, ZoneOffset.UTC));
        Integer lineRows = jdbc.queryForObject("""
                SELECT COUNT(*) FROM stock_reservation_line l
                JOIN stock_reservation r ON r.id = l.reservation_id
                WHERE r.order_id = ?
                """, Integer.class, orderId.toString());
        assertThat(lineRows).isEqualTo(2);
        assertThat(service.findReservation(orderId)).isPresent();

        for (List<ReservationLine> invalid : List.<List<ReservationLine>>of(
                List.of(),
                List.of(new ReservationLine(first, 0)),
                List.of(new ReservationLine(first, -1)))) {
            assertThatThrownBy(() -> service.reserve(UUID.randomUUID(), invalid, expiresAt))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> service.reserve(UUID.randomUUID(),
                List.of(new ReservationLine(first, 600_000), new ReservationLine(first, 600_000)), expiresAt))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(service.getItem(first).reserved()).isEqualTo(3);
    }

    @Test
    void oneLineWithoutStockHoldsNothingFromTheOrder() {
        UUID first = UUID.fromString("00000000-0000-0000-0000-0000000000c1");
        UUID second = UUID.fromString("00000000-0000-0000-0000-0000000000c2");
        service.createItem(first, 5, "Delivery");
        service.createItem(second, 1, "Delivery");
        UUID failingOrder = UUID.randomUUID();

        assertThatThrownBy(() -> service.reserve(failingOrder, List.of(
                new ReservationLine(first, 2), new ReservationLine(second, 2)),
                Instant.now().plus(15, ChronoUnit.MINUTES)))
                .isInstanceOf(InsufficientStockException.class);

        assertThat(service.getItem(first).reserved()).isZero();
        assertThat(service.getItem(second).reserved()).isZero();
        assertThat(count("stock_reservation", "order_id", failingOrder)).isZero();
        assertThat(count("stock_reservation_line", null, null)).isZero();
        assertThat(service.findReservation(failingOrder)).isEmpty();

        UUID unknown = UUID.randomUUID();
        assertThatThrownBy(() -> service.reserve(UUID.randomUUID(), List.of(
                new ReservationLine(first, 1), new ReservationLine(unknown, 1)),
                Instant.now().plus(15, ChronoUnit.MINUTES)))
                .isInstanceOf(InsufficientStockException.class);
        assertThat(service.getItem(first).reserved()).isZero();

        ReservationView accepted = service.reserve(UUID.randomUUID(), List.of(
                new ReservationLine(first, 2), new ReservationLine(second, 1)),
                Instant.now().plus(15, ChronoUnit.MINUTES));
        assertThat(accepted.lines()).hasSize(2);
        assertThat(service.getItem(first).reserved()).isEqualTo(2);
        assertThat(service.getItem(second).reserved()).isEqualTo(1);
        assertThat(service.getItem(second).available()).isZero();
    }

    @Test
    void theSameOrderGetsTheFirstReservationAgain() {
        UUID product = UUID.randomUUID();
        service.createItem(product, 5, "Delivery");
        UUID orderId = UUID.randomUUID();
        Instant firstExpiry = Instant.now().plus(15, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.MICROS);
        ReservationView first = service.reserve(orderId,
                List.of(new ReservationLine(product, 2)), firstExpiry);

        ReservationView again = service.reserve(orderId,
                List.of(new ReservationLine(product, 4)), firstExpiry.plus(30, ChronoUnit.MINUTES));
        assertThat(again).isEqualTo(first);
        assertThat(service.getItem(product).reserved()).isEqualTo(2);
        assertThat(count("stock_reservation", "order_id", orderId)).isEqualTo(1);
        assertThat(count("stock_reservation_line", null, null)).isEqualTo(1);

        ReservationView released = service.release(orderId);
        assertThat(released.status()).isEqualTo(ReservationStatus.RELEASED);
        assertThat(service.getItem(product).reserved()).isZero();

        ReservationView afterRelease = service.reserve(orderId,
                List.of(new ReservationLine(product, 1)), firstExpiry.plus(30, ChronoUnit.MINUTES));
        assertThat(afterRelease.status()).isEqualTo(ReservationStatus.RELEASED);
        assertThat(afterRelease.id()).isEqualTo(first.id());
        assertThat(service.getItem(product).reserved()).isZero();
        assertThat(count("stock_reservation", "order_id", orderId)).isEqualTo(1);
    }

    @Test
    void concurrentDuplicateOrdersReserveOnceAndReturnOneId() throws Exception {
        UUID product = UUID.randomUUID();
        service.createItem(product, 10, "Delivery");
        for (int round = 0; round < 10; round++) {
            UUID orderId = UUID.randomUUID();
            Instant expiresAt = Instant.now().plus(15, ChronoUnit.MINUTES);
            List<RaceResult<ReservationView>> results = race(8, index -> () -> service.reserve(orderId,
                    List.of(new ReservationLine(product, 1)), expiresAt));
            assertThat(results).allSatisfy(result -> assertThat(result.failure()).isNull());
            assertThat(results.stream().map(result -> result.value().id()).distinct()).hasSize(1);
            assertThat(service.getItem(product).reserved()).isEqualTo(round + 1);
            assertThat(count("stock_reservation", "order_id", orderId)).isEqualTo(1);
        }
        assertThat(service.getItem(product).reserved()).isEqualTo(10);
    }

    @Test
    void releaseIsIdempotentAloneAndUnderConcurrency() throws Exception {
        UUID product = UUID.randomUUID();
        service.createItem(product, 5, "Delivery");
        UUID orderId = UUID.randomUUID();
        service.reserve(orderId, List.of(new ReservationLine(product, 2)),
                Instant.now().plus(15, ChronoUnit.MINUTES));

        ReservationView first = service.release(orderId);
        assertThat(first.status()).isEqualTo(ReservationStatus.RELEASED);
        ReservationView second = service.release(orderId);
        assertThat(second).isEqualTo(first);
        assertThat(service.getItem(product).reserved()).isZero();
        assertThat(service.getItem(product).onHand()).isEqualTo(5);

        assertThatThrownBy(() -> service.release(UUID.randomUUID()))
                .isInstanceOf(ReservationNotFoundException.class);

        for (int round = 0; round < 10; round++) {
            UUID roundProduct = UUID.randomUUID();
            service.createItem(roundProduct, 5, "Delivery");
            UUID roundOrder = UUID.randomUUID();
            service.reserve(roundOrder, List.of(new ReservationLine(roundProduct, 3)),
                    Instant.now().plus(15, ChronoUnit.MINUTES));
            List<RaceResult<ReservationView>> results = race(8, index -> () -> service.release(roundOrder));
            assertThat(results).allSatisfy(result -> {
                assertThat(result.failure()).isNull();
                assertThat(result.value().status()).isEqualTo(ReservationStatus.RELEASED);
            });
            assertThat(service.getItem(roundProduct).reserved()).isZero();
        }
    }

    @Test
    void concurrentReservationsNeverOversellTheLastUnits() throws Exception {
        List<String> rounds = new ArrayList<>();
        for (int round = 0; round < 10; round++) {
            UUID product = UUID.randomUUID();
            service.createItem(product, 8, "Delivery");
            Instant expiresAt = Instant.now().plus(15, ChronoUnit.MINUTES);
            long start = System.nanoTime();
            List<RaceResult<ReservationView>> results = race(16, index -> () -> service.reserve(
                    UUID.randomUUID(), List.of(new ReservationLine(product, 1)), expiresAt));
            long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

            long accepted = results.stream().filter(result -> result.failure() == null).count();
            long rejected = results.stream()
                    .filter(result -> result.failure() instanceof InsufficientStockException).count();
            assertThat(accepted).isEqualTo(8);
            assertThat(rejected).isEqualTo(8);
            assertThat(results).allSatisfy(result -> assertThat(result.failure() == null
                    || result.failure() instanceof InsufficientStockException).isTrue());

            InventoryItem item = service.getItem(product);
            assertThat(item.reserved()).isEqualTo(8);
            assertThat(item.onHand()).isEqualTo(8);
            assertThat(item.available()).isZero();
            assertThat(heldUnits(product)).isEqualTo(8);
            assertThat(count("stock_reservation", null, null)).isEqualTo((round + 1) * 8);
            rounds.add("round=" + (round + 1) + " accepted=" + accepted + " rejected=" + rejected
                    + " millis=" + millis);
        }
        System.out.println("INVENTORY RACE " + String.join(" | ", rounds));

        UUID last = UUID.randomUUID();
        service.createItem(last, 1, "One left");
        List<RaceResult<ReservationView>> two = race(2, index -> () -> service.reserve(
                UUID.randomUUID(), List.of(new ReservationLine(last, 1)),
                Instant.now().plus(15, ChronoUnit.MINUTES)));
        assertThat(two.stream().filter(result -> result.failure() == null).count()).isEqualTo(1);
        assertThat(two.stream().filter(result -> result.failure() instanceof InsufficientStockException).count())
                .isEqualTo(1);
        assertThat(service.getItem(last).reserved()).isEqualTo(1);
    }

    @Test
    void reservationsAndReleasesAtTheSameTimeKeepTheInvariant() throws Exception {
        for (int round = 0; round < 10; round++) {
            UUID product = UUID.randomUUID();
            service.createItem(product, 10, "Delivery");
            UUID releasedOrder = UUID.randomUUID();
            service.reserve(releasedOrder, List.of(new ReservationLine(product, 4)),
                    Instant.now().plus(15, ChronoUnit.MINUTES));

            List<RaceResult<ReservationView>> results = race(9, index -> () -> {
                if (index == 0) {
                    return service.release(releasedOrder);
                }
                return service.reserve(UUID.randomUUID(), List.of(new ReservationLine(product, 1)),
                        Instant.now().plus(15, ChronoUnit.MINUTES));
            });
            assertThat(results).allSatisfy(result -> assertThat(result.failure() == null
                    || result.failure() instanceof InsufficientStockException).isTrue());
            InventoryItem item = service.getItem(product);
            assertThat(item.onHand()).isEqualTo(10);
            assertThat(item.reserved()).isBetween(0, 10);
            assertThat(heldUnits(product)).isEqualTo(item.reserved());
            assertThat(service.findReservation(releasedOrder).orElseThrow().status())
                    .isEqualTo(ReservationStatus.RELEASED);
        }
    }

    @Test
    void anEntityLoadedBeforeAReservationCannotOverwriteIt() {
        UUID productId = UUID.randomUUID();
        service.createItem(productId, 5, "Delivery");
        InventoryItemEntity loadedEarlier = items.findById(productId).orElseThrow();
        UUID orderId = UUID.randomUUID();
        service.reserve(orderId, List.of(new ReservationLine(productId, 3)), Instant.now());

        loadedEarlier.setReserved(1);
        assertThatThrownBy(() -> items.saveAndFlush(loadedEarlier))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(service.getItem(productId).reserved()).isEqualTo(3);

        InventoryItemEntity loadedBeforeRelease = items.findById(productId).orElseThrow();
        service.release(orderId);
        assertThatThrownBy(() -> items.saveAndFlush(loadedBeforeRelease))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    void stockStopsAtTheDocumentedMaximum() {
        UUID productId = UUID.randomUUID();
        service.createItem(productId, InventoryService.MAX_ON_HAND - 1, "Delivery");
        assertThat(service.adjust(productId, 1, "One more").onHand()).isEqualTo(InventoryService.MAX_ON_HAND);
        assertThatThrownBy(() -> service.adjust(productId, 1, "Too many"))
                .isInstanceOf(StockOutOfRangeException.class);
        assertThat(movements(productId)).hasSize(2);
    }

    @Test
    void lowStockUsesAvailableUnitsAndTheThreshold() {
        UUID empty = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
        UUID low = UUID.fromString("00000000-0000-0000-0000-0000000000d2");
        UUID plenty = UUID.fromString("00000000-0000-0000-0000-0000000000d3");
        service.createItem(empty, 0, "Opened");
        service.createItem(low, 2, "Delivery");
        service.createItem(plenty, 20, "Delivery");
        service.reserve(UUID.randomUUID(), List.of(new ReservationLine(plenty, 18)),
                Instant.now().plus(15, ChronoUnit.MINUTES));

        List<InventoryItem> listed = service.lowStock(5);
        assertThat(listed).extracting(InventoryItem::productId)
                .containsExactly(empty, low, plenty, SEED_PRODUCT);
        assertThat(listed).extracting(InventoryItem::available).containsExactly(0, 2, 2, 5);

        assertThat(service.lowStock(0)).extracting(InventoryItem::productId)
                .containsExactly(empty);
        assertThat(service.lowStock(5))
                .allSatisfy(item -> assertThat(item.available()).isLessThanOrEqualTo(5));
        assertThatThrownBy(() -> service.lowStock(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    private int heldUnits(UUID productId) {
        Integer units = jdbc.queryForObject("""
                SELECT COALESCE(SUM(l.quantity), 0)
                FROM stock_reservation_line l
                JOIN stock_reservation r ON r.id = l.reservation_id
                WHERE l.product_id = ? AND r.status = 'HELD'
                """, Integer.class, productId.toString());
        return units == null ? 0 : units;
    }

    private List<Movement> movements(UUID productId) {
        return jdbc.query("""
                SELECT delta, on_hand_after, reason FROM stock_movement
                WHERE product_id = ? ORDER BY occurred_at, delta
                """, (rs, rowNumber) -> new Movement(
                rs.getInt("delta"), rs.getInt("on_hand_after"), rs.getString("reason")), productId.toString());
    }

    private int count(String table, String column, UUID value) {
        if (column == null) {
            Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
            return count == null ? 0 : count;
        }
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?", Integer.class, value.toString());
        return count == null ? 0 : count;
    }

    private <T> List<RaceResult<T>> race(int threads, IntFunction<Callable<T>> work) throws Exception {
        CyclicBarrier start = new CyclicBarrier(threads);
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<RaceResult<T>>> futures = new ArrayList<>();
            for (int index = 0; index < threads; index++) {
                Callable<T> call = work.apply(index);
                futures.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    try {
                        return new RaceResult<>(call.call(), null);
                    }
                    catch (Throwable failure) {
                        return new RaceResult<T>(null, failure);
                    }
                }));
            }
            List<RaceResult<T>> results = new ArrayList<>();
            for (Future<RaceResult<T>> future : futures) {
                results.add(future.get(60, TimeUnit.SECONDS));
            }
            return results;
        }
    }

    private static void assertConstraint(String name, Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(name);
    }

    private record Movement(int delta, int onHandAfter, String reason) {
    }

    private record RaceResult<T>(T value, Throwable failure) {
    }
}
