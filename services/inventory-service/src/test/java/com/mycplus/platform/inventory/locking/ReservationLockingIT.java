package com.mycplus.platform.inventory.locking;

import com.mycplus.platform.inventory.application.InsufficientStockException;
import com.mycplus.platform.inventory.application.InventoryService;
import com.mycplus.platform.inventory.domain.InventoryItem;
import com.mycplus.platform.inventory.domain.ReservationLine;
import com.mycplus.platform.inventory.infrastructure.persistence.InventoryItemEntity;
import com.mycplus.platform.inventory.infrastructure.persistence.InventoryItemJpaRepository;
import org.hibernate.exception.SnapshotIsolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mariadb.MariaDBContainer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * The same race, three ways: the production guarded update and the test-only optimistic and
 * pessimistic versions. Ten rounds of one popular product and of an order with several products.
 * This class also records the exact Spring exceptions MariaDB 12.3.4 raises on a version conflict.
 */
@SpringBootTest(properties = "spring.datasource.hikari.maximum-pool-size=32")
@ActiveProfiles("it")
@Testcontainers(disabledWithoutDocker = false)
class ReservationLockingIT {

    private static final int ROUNDS = 10;
    private static final Instant EXPIRES_AT = Instant.parse("2027-06-01T12:00:00Z");
    private static final Path MEASUREMENTS = Path.of("target/article12-measurements.txt");
    private static final UUID POPULAR = UUID.fromString("00000000-0000-0000-0000-000000000201");
    private static final List<UUID> MANY_PRODUCTS = java.util.stream.IntStream.range(0, 10)
            .mapToObj(index -> UUID.fromString(String.format("00000000-0000-0000-0000-%012d", 101 + index)))
            .toList();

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
    private LockingInventoryItemRepository lockingItems;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactions;

    @BeforeEach
    void setUp() {
        transactions = new TransactionTemplate(transactionManager);
    }

    @Test
    void optimisticConflictIsError1020InsideJpaSystemExceptionNotAnOptimisticLockFailure() throws Exception {
        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            for (int round = 1; round <= ROUNDS; round++) {
                UUID productId = UUID.randomUUID();
                service.createItem(productId, 5, "Delivery");
                CountDownLatch t1Read = new CountDownLatch(1);
                CountDownLatch t2Committed = new CountDownLatch(1);
                Future<Throwable> t1 = pool.submit(() -> {
                    try {
                        transactions.executeWithoutResult(status -> {
                            InventoryItemEntity item = items.findById(productId).orElseThrow();
                            t1Read.countDown();
                            await(t2Committed);
                            item.setReserved(item.getReserved() + 1);
                            items.saveAndFlush(item);
                        });
                        return null;
                    }
                    catch (Throwable failure) {
                        return failure;
                    }
                });
                assertThat(t1Read.await(10, TimeUnit.SECONDS)).isTrue();
                transactions.executeWithoutResult(status -> {
                    InventoryItemEntity item = items.findById(productId).orElseThrow();
                    item.setReserved(item.getReserved() + 1);
                    items.saveAndFlush(item);
                });
                t2Committed.countDown();
                Throwable failure = t1.get(30, TimeUnit.SECONDS);

                assertThat(failure).isInstanceOf(JpaSystemException.class);
                assertThat(failure).isNotInstanceOf(OptimisticLockingFailureException.class);
                assertThat(failure).isNotInstanceOf(ObjectOptimisticLockingFailureException.class);
                assertThat(OptimisticReservationApproach.isSnapshotIsolationConflict(failure)).isTrue();
                assertThat(causeChain(failure)).anyMatch(SnapshotIsolationException.class::isInstance);
                SQLException sql = rootSqlException(failure);
                assertThat(sql.getErrorCode()).isEqualTo(1020);
                assertThat(sql.getSQLState()).isEqualTo("HY000");
                assertThat(causeChain(failure).stream().map(t -> t.getClass().getName()).toList())
                        .anyMatch(name -> name.contains("SnapshotIsolationException"));

                InventoryItem item = service.getItem(productId);
                assertThat(item.reserved()).isEqualTo(1);
                assertThat(item.version()).isEqualTo(1);
                if (round == 1 || round == ROUNDS) {
                    System.out.println("JPA CONFLICT round=" + round + " exception=" + failure.getClass().getName()
                            + " cause=" + causeChain(failure).stream().map(t -> t.getClass().getSimpleName()).toList()
                            + " error=" + sql.getErrorCode() + " reserved=" + item.reserved());
                }
            }
        }
    }

    @Test
    void aStaleVersionInALaterTransactionRaisesTheUsualOptimisticLockException() {
        UUID productId = UUID.randomUUID();
        service.createItem(productId, 5, "Delivery");
        InventoryItemEntity stale = transactions.execute(status -> items.findById(productId).orElseThrow());
        transactions.executeWithoutResult(status -> {
            InventoryItemEntity current = items.findById(productId).orElseThrow();
            current.setReserved(1);
            items.saveAndFlush(current);
        });

        Throwable failure = catchThrowable(() -> transactions.executeWithoutResult(status -> {
            stale.setReserved(2);
            items.saveAndFlush(stale);
        }));

        assertThat(failure).isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(failure).isNotInstanceOf(JpaSystemException.class);
        assertThat(OptimisticReservationApproach.isSnapshotIsolationConflict(failure)).isFalse();
        InventoryItem item = service.getItem(productId);
        assertThat(item.reserved()).isEqualTo(1);
        assertThat(item.version()).isEqualTo(1);
        System.out.println("JPA STALE exception=" + failure.getClass().getName()
                + " reserved=" + item.reserved() + " version=" + item.version());
    }

    @Test
    void aPessimisticLockWaitsAndThenReadsTheLatestCommittedRow() throws Exception {
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            for (int round = 1; round <= ROUNDS; round++) {
                UUID productId = UUID.randomUUID();
                service.createItem(productId, 5, "Delivery");
                CountDownLatch t1Locked = new CountDownLatch(1);
                CountDownLatch t2Starting = new CountDownLatch(1);
                AtomicInteger t2SawReserved = new AtomicInteger(-1);
                Future<String> t1 = pool.submit(() -> {
                    transactions.executeWithoutResult(status -> {
                        InventoryItemEntity item = lockingItems.findForUpdate(productId).orElseThrow();
                        t1Locked.countDown();
                        await(t2Starting);
                        sleep(200);
                        item.setReserved(item.getReserved() + 1);
                        items.saveAndFlush(item);
                    });
                    return "t1 ok";
                });
                assertThat(t1Locked.await(10, TimeUnit.SECONDS)).isTrue();
                long start = System.nanoTime();
                Future<String> t2 = pool.submit(() -> {
                    t2Starting.countDown();
                    transactions.executeWithoutResult(status -> {
                        InventoryItemEntity item = lockingItems.findForUpdate(productId).orElseThrow();
                        t2SawReserved.set(item.getReserved());
                        item.setReserved(item.getReserved() + 1);
                        items.saveAndFlush(item);
                    });
                    return "t2 ok";
                });
                assertThat(t1.get(30, TimeUnit.SECONDS)).isEqualTo("t1 ok");
                assertThat(t2.get(30, TimeUnit.SECONDS)).isEqualTo("t2 ok");
                long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
                assertThat(t2SawReserved.get()).isEqualTo(1);
                InventoryItem item = service.getItem(productId);
                assertThat(item.reserved()).isEqualTo(2);
                assertThat(item.version()).isEqualTo(2);
                if (round == 1 || round == ROUNDS) {
                    System.out.println("PESSIMISTIC WAIT round=" + round + " t2SawReserved=" + t2SawReserved.get()
                            + " t2ElapsedMillis=" + elapsedMillis + " reserved=" + item.reserved());
                }
            }
        }
    }

    @Test
    @Timeout(value = 12, unit = TimeUnit.MINUTES)
    void theThreeApproachesFaceTheSameRace() throws Exception {
        writeMeasurementsHeader();
        List<ReservationApproach> approaches = List.of(
                new GuardedReservationApproach(service),
                new OptimisticReservationApproach(items, transactions,
                        OptimisticReservationApproach.DEFAULT_MAX_ATTEMPTS),
                new PessimisticReservationApproach(lockingItems, items, transactions));

        for (Workload workload : List.of(popularWorkload(), manyProductsWorkload())) {
            for (ReservationApproach approach : approaches) {
                runWorkload(workload, approach);
            }
        }
    }

    private void runWorkload(Workload workload, ReservationApproach approach) throws Exception {
        List<Long> millis = new ArrayList<>();
        List<Integer> acceptedCounts = new ArrayList<>();
        int outOfStockTotal = 0;
        int exhaustedTotal = 0;
        int conflictsTotal = 0;
        int retriesTotal = 0;
        for (int round = 1; round <= ROUNDS; round++) {
            resetDatabase(workload.onHand());
            approach.resetCounters();
            long start = System.nanoTime();
            List<RaceOutcome> outcomes = race(workload.threads(), index -> () -> {
                Order order = workload.orders().get(index);
                approach.reserve(order.orderId(), order.lines(), EXPIRES_AT);
                return null;
            });
            long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

            long accepted = outcomes.stream().filter(outcome -> outcome.failure() == null).count();
            long outOfStock = outcomes.stream()
                    .filter(outcome -> outcome.failure() instanceof InsufficientStockException).count();
            long exhausted = outcomes.stream()
                    .filter(outcome -> outcome.failure() instanceof RetryExhaustedException).count();
            long other = outcomes.size() - accepted - outOfStock - exhausted;
            String unexpected = outcomes.stream()
                    .map(RaceOutcome::failure)
                    .filter(failure -> failure != null
                            && !(failure instanceof InsufficientStockException)
                            && !(failure instanceof RetryExhaustedException))
                    .map(failure -> failure.getClass().getName() + ": " + failure.getMessage())
                    .collect(Collectors.joining("; "));

            assertThat(other).as("unexpected failures: " + unexpected).isZero();
            assertThat(accepted).isLessThanOrEqualTo(workload.maxAccepted());
            assertThat(accepted + outOfStock + exhausted).isEqualTo(workload.orders().size());
            if (approach instanceof GuardedReservationApproach || approach instanceof PessimisticReservationApproach) {
                if (workload.exactAccepted()) {
                    assertThat(accepted).isEqualTo(workload.expectedAccepted());
                    assertThat(outOfStock).isEqualTo(workload.orders().size() - workload.expectedAccepted());
                }
                assertThat(exhausted).isZero();
            }
            if (approach instanceof OptimisticReservationApproach) {
                assertThat(approach.conflicts()).isEqualTo(approach.retries() + approach.exhausted());
                assertThat(approach.exhausted()).isEqualTo((int) exhausted);
            }
            if (!(approach instanceof GuardedReservationApproach)) {
                // The two test-only versions change stock only. Record the orders they accepted
                // here, after the race, so the same stored-row invariant can be checked for all
                // three. The production path stores its reservation inside the transaction.
                List<Order> acceptedOrders = new ArrayList<>();
                for (int index = 0; index < outcomes.size(); index++) {
                    if (outcomes.get(index).failure() == null) {
                        acceptedOrders.add(workload.orders().get(index));
                    }
                }
                transactions.executeWithoutResult(status -> {
                    for (Order order : acceptedOrders) {
                        UUID reservationId = UUID.randomUUID();
                        ReservationRows.insertHeader(jdbc, reservationId, order.orderId(), EXPIRES_AT);
                        ReservationRows.insertLines(jdbc, reservationId, order.lines());
                    }
                });
            }
            assertInvariants(workload, (int) accepted);

            millis.add(elapsed);
            acceptedCounts.add((int) accepted);
            outOfStockTotal += (int) outOfStock;
            exhaustedTotal += (int) exhausted;
            conflictsTotal += approach.conflicts();
            retriesTotal += approach.retries();
            String row = "ROUND workload=" + workload.name()
                    + " approach=" + approach.name()
                    + " round=" + round
                    + " millis=" + elapsed
                    + " accepted=" + accepted
                    + " outOfStock=" + outOfStock
                    + " exhausted=" + exhausted
                    + " conflicts=" + approach.conflicts()
                    + " retries=" + approach.retries();
            System.out.println("MEASURE " + row);
            appendMeasurement(row);
        }
        List<Long> sorted = millis.stream().sorted().toList();
        String summary = "SUMMARY workload=" + workload.name()
                + " approach=" + approach.name()
                + " threads=" + workload.threads()
                + " rounds=" + ROUNDS
                + " medianMs=" + median(sorted)
                + " minMs=" + sorted.getFirst()
                + " maxMs=" + sorted.getLast()
                + " acceptedMin=" + acceptedCounts.stream().mapToInt(Integer::intValue).min().orElse(0)
                + " acceptedMax=" + acceptedCounts.stream().mapToInt(Integer::intValue).max().orElse(0)
                + " acceptedTotal=" + acceptedCounts.stream().mapToInt(Integer::intValue).sum()
                + " outOfStockTotal=" + outOfStockTotal
                + " exhaustedTotal=" + exhaustedTotal
                + " conflictsTotal=" + conflictsTotal
                + " retriesTotal=" + retriesTotal;
        System.out.println("MEASURE " + summary);
        appendMeasurement(summary);
    }

    private void assertInvariants(Workload workload, int accepted) {
        for (Map.Entry<UUID, Integer> entry : workload.onHand().entrySet()) {
            InventoryItem item = service.getItem(entry.getKey());
            assertThat(item.onHand()).isEqualTo(entry.getValue());
            assertThat(item.reserved()).isBetween(0, item.onHand());
            assertThat(heldUnits(entry.getKey())).isEqualTo(item.reserved());
        }
        assertThat(count("SELECT COUNT(*) FROM stock_reservation WHERE status = 'HELD'")).isEqualTo(accepted);
        assertThat(count("SELECT COUNT(*) FROM stock_reservation")).isEqualTo(accepted);
        assertThat(count("SELECT COUNT(*) FROM stock_reservation_line"))
                .isEqualTo(accepted * workload.linesPerOrder());
        assertThat(count("""
                SELECT COUNT(*) FROM stock_reservation_line l
                JOIN stock_reservation r ON r.id = l.reservation_id
                WHERE r.status <> 'HELD'
                """)).isZero();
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

    private int count(String sql) {
        Integer value = jdbc.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }

    private void resetDatabase(Map<UUID, Integer> onHand) {
        jdbc.update("DELETE FROM stock_reservation_line");
        jdbc.update("DELETE FROM stock_reservation");
        jdbc.update("DELETE FROM stock_movement");
        jdbc.update("DELETE FROM inventory_item");
        for (Map.Entry<UUID, Integer> entry : onHand.entrySet()) {
            jdbc.update("""
                    INSERT INTO inventory_item (product_id, on_hand, reserved, version)
                    VALUES (?, ?, 0, 0)
                    """, entry.getKey().toString(), entry.getValue());
        }
    }

    private static Workload popularWorkload() {
        Map<UUID, Integer> onHand = new LinkedHashMap<>();
        onHand.put(POPULAR, 8);
        List<Order> orders = new ArrayList<>();
        for (int index = 0; index < 16; index++) {
            orders.add(new Order(UUID.randomUUID(), List.of(new ReservationLine(POPULAR, 1))));
        }
        return new Workload("popular", onHand, orders, 1, 16, 8, 8, true);
    }

    private static Workload manyProductsWorkload() {
        Map<UUID, Integer> onHand = new LinkedHashMap<>();
        for (UUID product : MANY_PRODUCTS) {
            onHand.put(product, 3);
        }
        List<Order> orders = new ArrayList<>();
        for (int index = 0; index < 16; index++) {
            List<ReservationLine> lines = new ArrayList<>();
            for (int offset : new int[] {0, 3, 6}) {
                lines.add(new ReservationLine(MANY_PRODUCTS.get((index + offset) % 10), 1));
            }
            lines.sort(Comparator.comparing(ReservationLine::productId));
            orders.add(new Order(UUID.randomUUID(), List.copyOf(lines)));
        }
        return new Workload("manyProducts", onHand, orders, 3, 16, 10, 10, false);
    }

    private record Order(UUID orderId, List<ReservationLine> lines) {
    }

    private record Workload(
            String name,
            Map<UUID, Integer> onHand,
            List<Order> orders,
            int linesPerOrder,
            int threads,
            int maxAccepted,
            int expectedAccepted,
            boolean exactAccepted) {
    }

    private record RaceOutcome(Throwable failure) {
    }

    private <T> List<RaceOutcome> race(int threads, IntFunction<Callable<T>> work) throws Exception {
        CyclicBarrier start = new CyclicBarrier(threads);
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<RaceOutcome>> futures = new ArrayList<>();
            for (int index = 0; index < threads; index++) {
                Callable<T> call = work.apply(index);
                futures.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    try {
                        call.call();
                        return new RaceOutcome(null);
                    }
                    catch (Throwable failure) {
                        return new RaceOutcome(failure);
                    }
                }));
            }
            List<RaceOutcome> outcomes = new ArrayList<>();
            for (Future<RaceOutcome> future : futures) {
                outcomes.add(future.get(90, TimeUnit.SECONDS));
            }
            return outcomes;
        }
    }

    private static String median(List<Long> sorted) {
        int size = sorted.size();
        if (size % 2 == 1) {
            return String.valueOf(sorted.get(size / 2));
        }
        double middle = (sorted.get(size / 2 - 1) + sorted.get(size / 2)) / 2.0;
        return String.format(java.util.Locale.ROOT, "%.1f", middle);
    }

    private void writeMeasurementsHeader() throws IOException {
        Files.createDirectories(MEASUREMENTS.toAbsolutePath().getParent());
        Files.writeString(MEASUREMENTS, "", StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        Runtime runtime = Runtime.getRuntime();
        String machine = "MACHINE cpus=" + runtime.availableProcessors()
                + " os=" + System.getProperty("os.name") + " " + System.getProperty("os.version")
                + " arch=" + System.getProperty("os.arch")
                + " java=" + System.getProperty("java.version")
                + " maxHeapMb=" + runtime.maxMemory() / (1024 * 1024);
        String database = "DATABASE " + jdbc.queryForObject("SELECT VERSION()", String.class)
                + " snapshotIsolation=" + jdbc.queryForObject("SELECT @@innodb_snapshot_isolation", Integer.class)
                + " isolation=" + jdbc.queryForObject("SELECT @@transaction_isolation", String.class);
        String note = "NOTE retries=" + OptimisticReservationApproach.DEFAULT_MAX_ATTEMPTS
                + " expiresAt=" + EXPIRES_AT
                + " startedAt=" + Instant.now();
        System.out.println("MEASURE " + machine);
        System.out.println("MEASURE " + database);
        System.out.println("MEASURE " + note);
        Files.writeString(MEASUREMENTS, machine + System.lineSeparator() + database + System.lineSeparator()
                + note + System.lineSeparator(), StandardOpenOption.APPEND);
    }

    private static void appendMeasurement(String row) throws IOException {
        Files.writeString(MEASUREMENTS, row + System.lineSeparator(), StandardOpenOption.APPEND);
    }

    private static List<Throwable> causeChain(Throwable failure) {
        List<Throwable> chain = new ArrayList<>();
        for (Throwable current = failure; current != null; current = current.getCause()) {
            chain.add(current);
        }
        return chain;
    }

    private static SQLException rootSqlException(Throwable failure) {
        return causeChain(failure).stream()
                .filter(SQLException.class::isInstance)
                .map(SQLException.class::cast)
                .findFirst()
                .orElseThrow(() -> new AssertionError("No SQLException in the cause chain", failure));
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(15, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for the other transaction.");
            }
        }
        catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        }
        catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
