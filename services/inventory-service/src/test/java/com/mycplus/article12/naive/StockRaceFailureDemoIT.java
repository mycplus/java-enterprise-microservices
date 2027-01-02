package com.mycplus.article12.naive;

import com.mycplus.platform.inventory.InventoryServiceApplication;
import com.mycplus.platform.inventory.application.InventoryService;
import com.mycplus.platform.inventory.domain.ReservationLine;
import com.mycplus.platform.inventory.domain.ReservationView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mariadb.MariaDBContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.fail;

/**
 * Failure first. A naive read-check-write either oversells (MySQL and MariaDB before 11.8, shown
 * with snapshot isolation off) or fails with the unknown error 1020 on this project's MariaDB
 * 12.3.4. Two orders that update the same rows in opposite order deadlock with error 1213.
 *
 * <p>Each round is deterministic: both transactions read before either writes, and the second
 * transaction commits before the first one updates. Every race runs ten rounds.
 */
@Tag("failure-demo")
@SpringBootTest(
        classes = InventoryServiceApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("it")
@Testcontainers(disabledWithoutDocker = false)
class StockRaceFailureDemoIT {

    private static final int ROUNDS = 10;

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
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private InventoryService service;

    @BeforeEach
    void createNaiveTables() {
        jdbc.execute("DROP TABLE IF EXISTS naive_reservation");
        jdbc.execute("DROP TABLE IF EXISTS naive_stock");
        jdbc.execute("DROP TABLE IF EXISTS naive_checked");
        jdbc.execute("""
                CREATE TABLE naive_stock (
                    product_id UUID PRIMARY KEY,
                    on_hand INT NOT NULL,
                    reserved INT NOT NULL
                ) ENGINE=InnoDB
                """);
        jdbc.execute("""
                CREATE TABLE naive_reservation (
                    order_id UUID PRIMARY KEY,
                    product_id UUID NOT NULL,
                    quantity INT NOT NULL
                ) ENGINE=InnoDB
                """);
        jdbc.execute("""
                CREATE TABLE naive_checked (
                    product_id UUID PRIMARY KEY,
                    on_hand INT NOT NULL,
                    reserved INT NOT NULL,
                    CONSTRAINT ck_naive_checked CHECK (on_hand >= reserved)
                ) ENGINE=InnoDB
                """);
    }

    @Test
    void readCheckWriteHitsError1020OnTheProjectMariaDb() throws Exception {
        int hits1020 = 0;
        int oversold = 0;
        for (int round = 1; round <= ROUNDS; round++) {
            UUID product = UUID.randomUUID();
            jdbc.update("INSERT INTO naive_stock (product_id, on_hand, reserved) VALUES (?, 1, 0)",
                    product.toString());
            NaiveRound result = naiveRace("naive_stock", product, false);

            assertThat(result.t1Outcome()).isEqualTo("failed");
            assertThat(result.t1ErrorCode()).isEqualTo(1020);
            assertThat(result.t1SqlState()).isEqualTo("HY000");
            assertThat(result.t1FailureClass()).isEqualTo("java.sql.SQLException");
            assertThat(result.t1Message()).contains("Record has changed since last read in table 'naive_stock'");
            assertThat(result.t2Outcome()).isEqualTo("committed");
            assertThat(result.onHand()).isEqualTo(1);
            assertThat(result.reserved()).isEqualTo(1);
            assertThat(result.accepted()).isEqualTo(1);
            if (result.t1ErrorCode() != null && result.t1ErrorCode() == 1020) {
                hits1020++;
            }
            if (result.reserved() > result.onHand()) {
                oversold++;
            }
        }
        assertThat(hits1020).isEqualTo(ROUNDS);
        assertThat(oversold).isZero();
        System.out.println("FAILURE-DEMO naive default settings: rounds=" + ROUNDS
                + " error1020=" + hits1020 + " oversold=" + oversold
                + " finalReserved=1 onHand=1 acceptedOrders=1");
    }

    @Test
    void readCheckWriteOversellsWhenSnapshotIsolationIsOff() throws Exception {
        int oversold = 0;
        for (int round = 1; round <= ROUNDS; round++) {
            UUID product = UUID.randomUUID();
            jdbc.update("INSERT INTO naive_stock (product_id, on_hand, reserved) VALUES (?, 1, 0)",
                    product.toString());
            NaiveRound result = naiveRace("naive_stock", product, true);

            assertThat(result.t1Outcome()).isEqualTo("committed");
            assertThat(result.t2Outcome()).isEqualTo("committed");
            assertThat(result.onHand()).isEqualTo(1);
            assertThat(result.reserved()).isEqualTo(2);
            assertThat(result.accepted()).isEqualTo(2);
            if (result.reserved() > result.onHand()) {
                oversold++;
            }
        }
        assertThat(oversold).isEqualTo(ROUNDS);
        System.out.println("FAILURE-DEMO naive snapshot off: rounds=" + ROUNDS
                + " oversold=" + oversold + " finalReserved=2 onHand=1 acceptedOrders=2");
    }

    @Test
    void theCheckConstraintTurnsTheOversellIntoError4025() throws Exception {
        int hits4025 = 0;
        for (int round = 1; round <= ROUNDS; round++) {
            UUID product = UUID.randomUUID();
            jdbc.update("INSERT INTO naive_checked (product_id, on_hand, reserved) VALUES (?, 1, 0)",
                    product.toString());
            NaiveRound result = naiveRace("naive_checked", product, true);

            assertThat(result.t1Outcome()).isEqualTo("failed");
            assertThat(result.t1ErrorCode()).isEqualTo(4025);
            assertThat(result.t1SqlState()).isEqualTo("23000");
            assertThat(result.t1Message()).contains("ck_naive_checked");
            assertThat(result.t2Outcome()).isEqualTo("committed");
            assertThat(result.reserved()).isEqualTo(1);
            assertThat(result.accepted()).isEqualTo(1);
            if (result.t1ErrorCode() != null && result.t1ErrorCode() == 4025) {
                hits4025++;
            }
        }
        assertThat(hits4025).isEqualTo(ROUNDS);
        System.out.println("FAILURE-DEMO check constraint snapshot off: rounds=" + ROUNDS
                + " error4025=" + hits4025 + " finalReserved=1 onHand=1 acceptedOrders=1");
    }

    @Test
    void savingACalculatedTotalOversellsAndTheCheckConstraintSeesNothing() throws Exception {
        for (int round = 1; round <= ROUNDS; round++) {
            UUID product = UUID.randomUUID();
            jdbc.update("INSERT INTO naive_checked (product_id, on_hand, reserved) VALUES (?, 1, 0)",
                    product.toString());
            NaiveRound result = naiveRace("naive_checked", product, true, true);

            assertThat(result.accepted()).isEqualTo(2);
            assertThat(result.reserved()).isEqualTo(1);
        }
        System.out.println("FAILURE-DEMO calculated total, snapshot off: rounds=" + ROUNDS
                + " acceptedOrders=2 finalReserved=1 onHand=1");
    }

    @Test
    void jdbcTemplateMaps1020ToUncategorizedSqlExceptionNotAnOptimisticLockFailure() {
        int rounds = 0;
        for (int round = 1; round <= ROUNDS; round++) {
            UUID product = UUID.randomUUID();
            jdbc.update("INSERT INTO naive_stock (product_id, on_hand, reserved) VALUES (?, 1, 0)",
                    product.toString());
            TransactionTemplate transactions = new TransactionTemplate(transactionManager);
            Throwable failure = catchThrowable(() -> transactions.executeWithoutResult(status -> {
                jdbc.queryForObject(
                        "SELECT reserved FROM naive_stock WHERE product_id = ?", Integer.class, product.toString());
                try (Connection other = connection()) {
                    other.createStatement().executeUpdate(
                            "UPDATE naive_stock SET reserved = reserved + 1 WHERE product_id = '" + product + "'");
                }
                catch (SQLException ex) {
                    throw new IllegalStateException(ex);
                }
                jdbc.update("UPDATE naive_stock SET reserved = reserved + 1 WHERE product_id = ?",
                        product.toString());
            }));

            assertThat(failure).isInstanceOf(UncategorizedSQLException.class);
            assertThat(failure).isNotInstanceOf(OptimisticLockingFailureException.class);
            SQLException sql = sqlCause(failure);
            assertThat(sql.getErrorCode()).isEqualTo(1020);
            assertThat(sql.getSQLState()).isEqualTo("HY000");
            boolean caughtByUsualRetry = failure instanceof OptimisticLockingFailureException;
            assertThat(caughtByUsualRetry).isFalse();
            assertThat(jdbc.queryForObject("SELECT reserved FROM naive_stock WHERE product_id = ?",
                    Integer.class, product.toString())).isEqualTo(1);
            rounds++;
        }
        assertThat(rounds).isEqualTo(ROUNDS);
        System.out.println("FAILURE-DEMO JdbcTemplate mapping: rounds=" + ROUNDS
                + " exception=org.springframework.jdbc.UncategorizedSQLException"
                + " cause=java.sql.SQLException error=1020 state=HY000"
                + " caughtByOptimisticLockingFailureException=false"
                + " retryOnUsualExceptions=false");
    }

    @Test
    void oppositeRowOrderDeadlocksWithoutSorting() throws Exception {
        int deadlocks = 0;
        for (int round = 1; round <= ROUNDS; round++) {
            UUID first = UUID.randomUUID();
            UUID second = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO inventory_item (product_id, on_hand, reserved, version)
                    VALUES (?, 10, 0, 0), (?, 10, 0, 0)
                    """, first.toString(), second.toString());
            List<DeadlockAttempt> attempts = unsortedDeadlock(first, second);
            long failed = attempts.stream().filter(attempt -> attempt.errorCode() != null).count();
            assertThat(failed).isEqualTo(1);
            DeadlockAttempt loser = attempts.stream().filter(attempt -> attempt.errorCode() != null)
                    .findFirst().orElseThrow();
            DeadlockAttempt winner = attempts.stream().filter(attempt -> attempt.errorCode() == null)
                    .findFirst().orElseThrow();
            assertThat(loser.errorCode()).isEqualTo(1213);
            assertThat(loser.sqlState()).isEqualTo("40001");
            assertThat(loser.message()).contains("Deadlock found when trying to get lock");
            assertThat(winner.outcome()).isEqualTo("committed");
            assertThat(jdbc.queryForObject(
                    "SELECT reserved FROM inventory_item WHERE product_id = ?", Integer.class, first.toString()))
                    .isEqualTo(1);
            assertThat(jdbc.queryForObject(
                    "SELECT reserved FROM inventory_item WHERE product_id = ?", Integer.class, second.toString()))
                    .isEqualTo(1);
            deadlocks++;
        }
        assertThat(deadlocks).isEqualTo(ROUNDS);
        System.out.println("FAILURE-DEMO unsorted rows: rounds=" + ROUNDS
                + " deadlocks=" + deadlocks + " error=1213 state=40001 oneOrderCommitted=true");
    }

    @Test
    void sortingTheLinesAvoidsTheDeadlockInTheProductionCode() throws Exception {
        UUID first = UUID.fromString("00000000-0000-0000-0000-000000000301");
        UUID second = UUID.fromString("00000000-0000-0000-0000-000000000302");
        service.createItem(first, 100, "Delivery");
        service.createItem(second, 100, "Delivery");
        Instant expiresAt = Instant.now().plus(15, ChronoUnit.MINUTES);
        int completed = 0;

        for (int round = 1; round <= ROUNDS; round++) {
            UUID orderOne = UUID.randomUUID();
            UUID orderTwo = UUID.randomUUID();
            List<Throwable> failures = twoWayRace(index -> () -> {
                if (index == 0) {
                    return service.reserve(orderOne,
                            List.of(new ReservationLine(second, 1), new ReservationLine(first, 1)), expiresAt);
                }
                return service.reserve(orderTwo,
                        List.of(new ReservationLine(first, 1), new ReservationLine(second, 1)), expiresAt);
            });
            assertThat(failures).containsExactly(null, null);
            assertThat(service.getItem(first).reserved()).isEqualTo(round * 2);
            assertThat(service.getItem(second).reserved()).isEqualTo(round * 2);
            ReservationView one = service.findReservation(orderOne).orElseThrow();
            assertThat(one.lines()).containsExactly(
                    new ReservationLine(first, 1), new ReservationLine(second, 1));
            completed += 2;
        }
        Integer held = jdbc.queryForObject(
                "SELECT COUNT(*) FROM stock_reservation WHERE status = 'HELD'", Integer.class);
        assertThat(held).isEqualTo(ROUNDS * 2);
        System.out.println("FAILURE-DEMO production sorted path: rounds=" + ROUNDS
                + " bothOrdersSucceeded=" + completed + " failures=0");
    }

    @Test
    void rowsTakenInTheSameProductOrderDoNotDeadlock() throws Exception {
        int deadlocks = 0;
        int committed = 0;
        for (int round = 1; round <= ROUNDS; round++) {
            UUID first = UUID.randomUUID();
            UUID second = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO inventory_item (product_id, on_hand, reserved, version)
                    VALUES (?, 10, 0, 0), (?, 10, 0, 0)
                    """, first.toString(), second.toString());
            List<DeadlockAttempt> attempts = sortedDeadlockFreeRace(first, second);
            assertThat(attempts).allSatisfy(attempt -> {
                assertThat(attempt.errorCode()).isNull();
                assertThat(attempt.outcome()).isEqualTo("committed");
            });
            deadlocks += (int) attempts.stream().filter(attempt -> attempt.errorCode() != null).count();
            committed += (int) attempts.stream().filter(attempt -> attempt.outcome().equals("committed")).count();
        }
        assertThat(deadlocks).isZero();
        assertThat(committed).isEqualTo(ROUNDS * 2);
        System.out.println("FAILURE-DEMO sorted raw rows: rounds=" + ROUNDS
                + " deadlocks=" + deadlocks + " bothCommitted=" + committed);
    }

    private NaiveRound naiveRace(String table, UUID product, boolean snapshotOff) throws Exception {
        return naiveRace(table, product, snapshotOff, false);
    }

    /** With {@code writeTotal}, the update stores the number calculated in Java, as saving an entity does. */
    private NaiveRound naiveRace(
            String table, UUID product, boolean snapshotOff, boolean writeTotal) throws Exception {
        CyclicBarrier bothRead = new CyclicBarrier(2);
        CountDownLatch t2Committed = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Attempt> t1 = pool.submit(() -> {
                try (Connection connection = connection()) {
                    if (snapshotOff) {
                        connection.createStatement().execute("SET SESSION innodb_snapshot_isolation = OFF");
                    }
                    connection.setAutoCommit(false);
                    try {
                        int[] stock = readStock(connection, table, product);
                        bothRead.await(10, TimeUnit.SECONDS);
                        if (!t2Committed.await(15, TimeUnit.SECONDS)) {
                            return new Attempt("timeout", null, null, null);
                        }
                        if (stock[0] - stock[1] >= 1) {
                            insertReservation(connection, product);
                        }
                        try (PreparedStatement update = connection.prepareStatement(
                                "UPDATE " + table + " SET reserved = " + (writeTotal ? stock[1] + 1 : "reserved + 1")
                                        + " WHERE product_id = ?")) {
                            update.setString(1, product.toString());
                            update.executeUpdate();
                        }
                        connection.commit();
                        return new Attempt("committed", null, null, null);
                    }
                    catch (SQLException ex) {
                        connection.rollback();
                        return new Attempt("failed", ex.getErrorCode(), ex.getSQLState(),
                                ex.getClass().getName() + ": " + ex.getMessage());
                    }
                }
                catch (Exception ex) {
                    return new Attempt("failed", null, null, ex.getClass().getName() + ": " + ex.getMessage());
                }
            });
            Future<Attempt> t2 = pool.submit(() -> {
                try (Connection connection = connection()) {
                    if (snapshotOff) {
                        connection.createStatement().execute("SET SESSION innodb_snapshot_isolation = OFF");
                    }
                    connection.setAutoCommit(false);
                    try {
                        int[] stock = readStock(connection, table, product);
                        bothRead.await(10, TimeUnit.SECONDS);
                        if (stock[0] - stock[1] >= 1) {
                            insertReservation(connection, product);
                        }
                        try (PreparedStatement update = connection.prepareStatement(
                                "UPDATE " + table + " SET reserved = " + (writeTotal ? stock[1] + 1 : "reserved + 1")
                                        + " WHERE product_id = ?")) {
                            update.setString(1, product.toString());
                            update.executeUpdate();
                        }
                        connection.commit();
                        return new Attempt("committed", null, null, null);
                    }
                    catch (SQLException ex) {
                        connection.rollback();
                        return new Attempt("failed", ex.getErrorCode(), ex.getSQLState(),
                                ex.getClass().getName() + ": " + ex.getMessage());
                    }
                    finally {
                        t2Committed.countDown();
                    }
                }
                catch (Exception ex) {
                    t2Committed.countDown();
                    return new Attempt("failed", null, null, ex.getClass().getName() + ": " + ex.getMessage());
                }
            });
            Attempt first = t1.get(30, TimeUnit.SECONDS);
            Attempt second = t2.get(30, TimeUnit.SECONDS);
            int reserved = jdbc.queryForObject(
                    "SELECT reserved FROM " + table + " WHERE product_id = ?", Integer.class, product.toString());
            int onHand = jdbc.queryForObject(
                    "SELECT on_hand FROM " + table + " WHERE product_id = ?", Integer.class, product.toString());
            int accepted = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM naive_reservation WHERE product_id = ?", Integer.class, product.toString());
            return new NaiveRound(first.outcome(), first.errorCode(), first.sqlState(),
                    first.message(), second.outcome(), onHand, reserved, accepted);
        }
        finally {
            pool.shutdownNow();
        }
    }

    private static int[] readStock(Connection connection, String table, UUID product) throws SQLException {
        try (PreparedStatement select = connection.prepareStatement(
                "SELECT on_hand, reserved FROM " + table + " WHERE product_id = ?")) {
            select.setString(1, product.toString());
            try (ResultSet rows = select.executeQuery()) {
                if (!rows.next()) {
                    throw new SQLException("No stock row for " + product);
                }
                return new int[] {rows.getInt("on_hand"), rows.getInt("reserved")};
            }
        }
    }

    private static void insertReservation(Connection connection, UUID product) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO naive_reservation (order_id, product_id, quantity) VALUES (?, ?, 1)")) {
            insert.setString(1, UUID.randomUUID().toString());
            insert.setString(2, product.toString());
            insert.executeUpdate();
        }
    }

    private List<DeadlockAttempt> unsortedDeadlock(UUID first, UUID second) throws Exception {
        CyclicBarrier start = new CyclicBarrier(2);
        CyclicBarrier firstUpdatesDone = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<DeadlockAttempt> one = pool.submit(() -> {
                try (Connection connection = connection()) {
                    connection.setAutoCommit(false);
                    start.await(10, TimeUnit.SECONDS);
                    reserveRow(connection, first);
                    firstUpdatesDone.await(10, TimeUnit.SECONDS);
                    reserveRow(connection, second);
                    connection.commit();
                    return new DeadlockAttempt("committed", null, null, null);
                }
                catch (SQLException ex) {
                    return new DeadlockAttempt("failed", ex.getErrorCode(), ex.getSQLState(), ex.getMessage());
                }
            });
            Future<DeadlockAttempt> two = pool.submit(() -> {
                try (Connection connection = connection()) {
                    connection.setAutoCommit(false);
                    start.await(10, TimeUnit.SECONDS);
                    reserveRow(connection, second);
                    firstUpdatesDone.await(10, TimeUnit.SECONDS);
                    reserveRow(connection, first);
                    connection.commit();
                    return new DeadlockAttempt("committed", null, null, null);
                }
                catch (SQLException ex) {
                    return new DeadlockAttempt("failed", ex.getErrorCode(), ex.getSQLState(), ex.getMessage());
                }
            });
            return List.of(one.get(30, TimeUnit.SECONDS), two.get(30, TimeUnit.SECONDS));
        }
        finally {
            pool.shutdownNow();
        }
    }

    private List<DeadlockAttempt> sortedDeadlockFreeRace(UUID first, UUID second) throws Exception {
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<DeadlockAttempt>> futures = new ArrayList<>();
            for (int index = 0; index < 2; index++) {
                futures.add(pool.submit(() -> {
                    try (Connection connection = connection()) {
                        connection.setAutoCommit(false);
                        start.await(10, TimeUnit.SECONDS);
                        reserveRow(connection, first);
                        reserveRow(connection, second);
                        connection.commit();
                        return new DeadlockAttempt("committed", null, null, null);
                    }
                    catch (SQLException ex) {
                        return new DeadlockAttempt("failed", ex.getErrorCode(), ex.getSQLState(), ex.getMessage());
                    }
                }));
            }
            List<DeadlockAttempt> attempts = new ArrayList<>();
            for (Future<DeadlockAttempt> future : futures) {
                attempts.add(future.get(30, TimeUnit.SECONDS));
            }
            return attempts;
        }
        finally {
            pool.shutdownNow();
        }
    }

    private static void reserveRow(Connection connection, UUID product) throws SQLException {
        try (PreparedStatement update = connection.prepareStatement("""
                UPDATE inventory_item SET reserved = reserved + 1
                WHERE product_id = ? AND on_hand - reserved >= 1
                """)) {
            update.setString(1, product.toString());
            update.executeUpdate();
        }
    }

    private <T> List<Throwable> twoWayRace(java.util.function.IntFunction<Callable<T>> work) throws Exception {
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Throwable>> futures = new ArrayList<>();
            for (int index = 0; index < 2; index++) {
                Callable<T> call = work.apply(index);
                futures.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    try {
                        call.call();
                        return null;
                    }
                    catch (Throwable failure) {
                        return failure;
                    }
                }));
            }
            List<Throwable> failures = new ArrayList<>();
            for (Future<Throwable> future : futures) {
                failures.add(future.get(30, TimeUnit.SECONDS));
            }
            return failures;
        }
        finally {
            pool.shutdownNow();
        }
    }

    private static Connection connection() throws SQLException {
        return DriverManager.getConnection(
                DATABASE.getJdbcUrl(), DATABASE.getUsername(), DATABASE.getPassword());
    }

    private static SQLException sqlCause(Throwable failure) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current instanceof SQLException sql) {
                return sql;
            }
        }
        throw new AssertionError("No SQLException in the cause chain", failure);
    }

    private record Attempt(String outcome, Integer errorCode, String sqlState, String message) {
    }

    private record NaiveRound(
            String t1Outcome,
            Integer t1ErrorCode,
            String t1SqlState,
            String t1Failure,
            String t2Outcome,
            int onHand,
            int reserved,
            int accepted) {

        String t1FailureClass() {
            return t1Failure == null ? null : t1Failure.substring(0, t1Failure.indexOf(':'));
        }

        String t1Message() {
            return t1Failure == null ? null : t1Failure.substring(t1Failure.indexOf(':') + 2);
        }
    }

    private record DeadlockAttempt(String outcome, Integer errorCode, String sqlState, String message) {
    }
}
