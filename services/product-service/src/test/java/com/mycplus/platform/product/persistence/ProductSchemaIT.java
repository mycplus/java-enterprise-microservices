package com.mycplus.platform.product.persistence;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mariadb.MariaDBContainer;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs the real Product Service migration against an empty MariaDB container and checks the
 * constraints a caller can reach only through SQL.
 */
@Testcontainers(disabledWithoutDocker = false)
class ProductSchemaIT {

    @Container
    static final MariaDBContainer DATABASE = new MariaDBContainer("mariadb:12.3.4")
            .withDatabaseName("product_db")
            .withUsername("product_app")
            .withPassword("test-app-password")
            .withStartupTimeout(Duration.ofMinutes(3));

    private static List<String> tablesBeforeMigration;
    private static Flyway flyway;
    private static MigrateResult firstMigration;

    @BeforeAll
    static void migrateEmptyDatabase() throws Exception {
        try (Connection connection = connection()) {
            tablesBeforeMigration = userTables(connection);
        }
        flyway = Flyway.configure()
                .dataSource(DATABASE.getJdbcUrl(), DATABASE.getUsername(), DATABASE.getPassword())
                .locations("classpath:db/migration")
                .load();
        firstMigration = flyway.migrate();
    }

    @BeforeEach
    void clearRows() throws Exception {
        execute("DELETE FROM product");
        execute("DELETE FROM category WHERE parent_id IS NOT NULL "
                + "AND id NOT IN ('00000000-0000-0000-0000-000000000001', "
                + "'00000000-0000-0000-0000-000000000002', "
                + "'00000000-0000-0000-0000-000000000003', "
                + "'00000000-0000-0000-0000-000000000004', "
                + "'00000000-0000-0000-0000-000000000005', "
                + "'00000000-0000-0000-0000-000000000006')");
        execute("DELETE FROM category WHERE parent_id IS NULL "
                + "AND id NOT IN ('00000000-0000-0000-0000-000000000001', "
                + "'00000000-0000-0000-0000-000000000002', "
                + "'00000000-0000-0000-0000-000000000003', "
                + "'00000000-0000-0000-0000-000000000004', "
                + "'00000000-0000-0000-0000-000000000005', "
                + "'00000000-0000-0000-0000-000000000006')");
    }

    @Test
    void migratesEmptyProductDatabaseAndKeepsItsHistoryThere() throws Exception {
        assertThat(tablesBeforeMigration).isEmpty();
        assertThat(firstMigration.migrationsExecuted).isEqualTo(2);
        assertThat(firstMigration.success).isTrue();
        assertThat(firstMigration.migrations).extracting(migration -> migration.version)
                .containsExactly("1", "2");
        assertThat(firstMigration.migrations).extracting(migration -> migration.description)
                .containsExactly("create product catalog", "seed categories");

        try (Connection connection = connection()) {
            assertThat(userTables(connection)).containsExactlyInAnyOrder("category", "product");
            assertThat(rowCount(connection, "category")).isEqualTo(6);
            assertThat(rowCount(connection, "product")).isZero();
            assertThat(sqlValue(connection,
                    "SELECT table_schema FROM information_schema.tables "
                            + "WHERE table_name = 'flyway_schema_history'"))
                    .isEqualTo("product_db");
            assertThat(sqlValues(connection,
                    "SELECT CONCAT(version, ':', success) FROM product_db.flyway_schema_history "
                            + "ORDER BY installed_rank"))
                    .containsExactly("1:1", "2:1");
            assertThat(flyway.info().applied()).hasSize(2);
            assertThat(flyway.info().pending()).isEmpty();
            assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("2");
            flyway.validate();
        }
    }

    @Test
    void secondMigrationIsANoOp() throws Exception {
        MigrateResult second = flyway.migrate();

        assertThat(second.migrationsExecuted).isZero();
        assertThat(second.success).isTrue();
        try (Connection connection = connection()) {
            assertThat(rowCount(connection, "flyway_schema_history")).isEqualTo(2);
        }
    }

    @Test
    void createsTheExpectedKeysAndIndexes() throws Exception {
        try (Connection connection = connection()) {
            assertThat(constraintNames(connection, "category")).containsExactlyInAnyOrder(
                    "PRIMARY", "fk_category_parent", "ck_category_parent_not_self",
                    "ck_category_name_not_blank");
            assertThat(constraintNames(connection, "product")).containsExactlyInAnyOrder(
                    "PRIMARY", "uq_product_sku", "fk_product_category", "ck_product_sku_format",
                    "ck_product_price_positive", "ck_product_currency_usd", "ck_product_status",
                    "ck_product_name_not_blank");
            assertThat(indexColumns(connection, "category")).containsEntry("ix_category_parent",
                    List.of("parent_id"));
            assertThat(indexColumns(connection, "product"))
                    .containsEntry("uq_product_sku", List.of("sku"))
                    .containsEntry("ix_product_category", List.of("category_id"))
                    .containsEntry("ix_product_status_name", List.of("status", "name", "id"))
                    .containsEntry("ix_product_status_price", List.of("status", "price", "id"));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidProductValues")
    void rejectsInvalidProductValues(
            String name, String sku, String productName, BigDecimal price, String currency,
            String status, String constraint) throws Exception {
        UUID categoryId = insertCategory("Desks", null);

        assertSqlFailure(() -> insertProduct(
                        UUID.randomUUID(), sku, productName, price, currency, categoryId, status),
                4025, "23000", constraint);
    }

    static Stream<Arguments> invalidProductValues() {
        return Stream.of(
                Arguments.of("lowercase sku", "dsk-bad-01", "Bad SKU", new BigDecimal("10.00"),
                        "USD", "DRAFT", "ck_product_sku_format"),
                Arguments.of("space in sku", "DSK BAD 01", "Bad SKU", new BigDecimal("10.00"),
                        "USD", "DRAFT", "ck_product_sku_format"),
                Arguments.of("double hyphen in sku", "DSK--BAD", "Bad SKU", new BigDecimal("10.00"),
                        "USD", "DRAFT", "ck_product_sku_format"),
                Arguments.of("sku too short", "DS", "Bad SKU", new BigDecimal("10.00"),
                        "USD", "DRAFT", "ck_product_sku_format"),
                Arguments.of("line break after sku", "DSK-BAD-01\n", "Bad SKU", new BigDecimal("10.00"),
                        "USD", "DRAFT", "ck_product_sku_format"),
                Arguments.of("zero price", "DSK-BAD-01", "Bad Price", new BigDecimal("0.00"),
                        "USD", "DRAFT", "ck_product_price_positive"),
                Arguments.of("negative price", "DSK-BAD-01", "Bad Price", new BigDecimal("-1.00"),
                        "USD", "DRAFT", "ck_product_price_positive"),
                Arguments.of("euro currency", "DSK-BAD-01", "Bad Currency", new BigDecimal("10.00"),
                        "EUR", "DRAFT", "ck_product_currency_usd"),
                Arguments.of("lowercase currency", "DSK-BAD-01", "Bad Currency",
                        new BigDecimal("10.00"), "usd", "DRAFT", "ck_product_currency_usd"),
                Arguments.of("lowercase status", "DSK-BAD-01", "Bad Status",
                        new BigDecimal("10.00"), "USD", "active", "ck_product_status"),
                Arguments.of("unknown status", "DSK-BAD-01", "Bad Status",
                        new BigDecimal("10.00"), "USD", "PUBLISHED", "ck_product_status"),
                Arguments.of("empty name", "DSK-BAD-01", "", new BigDecimal("10.00"),
                        "USD", "DRAFT", "ck_product_name_not_blank"),
                Arguments.of("name of spaces", "DSK-BAD-01", "   ", new BigDecimal("10.00"),
                        "USD", "DRAFT", "ck_product_name_not_blank"));
    }

    @Test
    void rejectsOverlongSkuAndNameAtTheColumnBoundary() throws Exception {
        UUID categoryId = insertCategory("Desks", null);

        assertSqlFailure(() -> insertProduct(
                        UUID.randomUUID(), "A".repeat(25), "Bad SKU", new BigDecimal("10.00"),
                        "USD", categoryId, "DRAFT"),
                1406, "22001", "Data too long");
        assertSqlFailure(() -> insertProduct(
                        UUID.randomUUID(), "DSK-BAD-01", "A".repeat(121), new BigDecimal("10.00"),
                        "USD", categoryId, "DRAFT"),
                1406, "22001", "Data too long");
    }

    @Test
    void duplicateSkuIsRejectedWithoutChangingTheFirstProduct() throws Exception {
        UUID categoryId = insertCategory("Desks", null);
        String sku = uniqueSku();
        UUID firstId = UUID.randomUUID();
        insertProduct(firstId, sku, "First Desk", new BigDecimal("299.00"), "USD", categoryId, "ACTIVE");

        assertSqlFailure(() -> insertProduct(
                        UUID.randomUUID(), sku, "Second Desk", new BigDecimal("199.00"), "USD",
                        categoryId, "DRAFT"),
                1062, "23000", "uq_product_sku");

        try (Connection connection = connection()) {
            assertThat(rowCount(connection, "product")).isOne();
            assertThat(sqlValue(connection,
                    "SELECT CONCAT(sku, ':', name, ':', price) FROM product WHERE id = '" + firstId + "'"))
                    .isEqualTo(sku + ":First Desk:299.00");
        }
    }

    @Test
    void categoryParentMustExistAndCannotBeTheCategoryItself() throws Exception {
        UUID missingParent = UUID.randomUUID();
        assertSqlFailure(() -> insertCategory("Standing Desks", missingParent),
                1452, "23000", "fk_category_parent");

        UUID categoryId = insertCategory("Desks", null);
        assertSqlFailure(() -> execute(
                        "UPDATE category SET parent_id = '" + categoryId + "' WHERE id = '" + categoryId + "'"),
                4025, "23000", "ck_category_parent_not_self");
        try (Connection connection = connection()) {
            assertThat(sqlValue(connection,
                    "SELECT IFNULL(CAST(parent_id AS CHAR), 'null') FROM category WHERE id = '" + categoryId + "'"))
                    .isEqualTo("null");
        }
    }

    @Test
    void mariaDbRoundsAThirdDecimalInsteadOfRejectingIt() throws Exception {
        UUID categoryId = insertCategory("Desks", null);
        UUID productId = UUID.randomUUID();
        insertProduct(productId, uniqueSku(), "Desk", new BigDecimal("10.999"), "USD", categoryId, "DRAFT");

        try (Connection connection = connection()) {
            assertThat(sqlValue(connection, "SELECT price FROM product WHERE id = '" + productId + "'"))
                    .isEqualTo("11.00");
        }
    }

    @Test
    void categoryNeedsAName() {
        assertSqlFailure(() -> insertCategory("   ", null), 4025, "23000", "ck_category_name_not_blank");
    }

    @Test
    void categoryWithProductsCannotBeDeleted() throws Exception {
        UUID categoryId = insertCategory("Desks", null);
        insertProduct(UUID.randomUUID(), uniqueSku(), "Desk", new BigDecimal("299.00"), "USD",
                categoryId, "DRAFT");

        assertSqlFailure(() -> execute("DELETE FROM category WHERE id = '" + categoryId + "'"),
                1451, "23000", "fk_product_category");
    }

    @Test
    void duplicateCategoryIdIsRejected() throws Exception {
        UUID categoryId = insertCategory("Desks", null);

        assertSqlFailure(() -> insertCategory(categoryId, "Another Desks", null),
                1062, "23000", "PRIMARY");
    }

    @Test
    void productUserCanOnlyChangeItsOwnSchema() throws Exception {
        String table = "probe_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);

        try (Connection connection = connection()) {
            assertThat(sqlValue(connection, "SELECT CURRENT_USER()")).startsWith("product_app@");
            List<String> grants = sqlValues(connection, "SHOW GRANTS FOR CURRENT_USER()");
            assertThat(grants).anyMatch(grant -> grant.contains("ON `product\\_db`.*"));
            assertThat(grants).noneMatch(grant -> grant.startsWith("GRANT ALL") && grant.contains("ON *.*"));
        }

        execute("CREATE TABLE product_db." + table + " (id INT PRIMARY KEY)");
        execute("DROP TABLE product_db." + table);
        assertSqlFailure(() -> execute("CREATE TABLE other_db.x (id INT)"),
                1142, "42000", "CREATE command denied");
    }

    private static Connection connection() throws SQLException {
        return DriverManager.getConnection(
                DATABASE.getJdbcUrl(), DATABASE.getUsername(), DATABASE.getPassword());
    }

    private static List<String> userTables(Connection connection) throws SQLException {
        return sqlValues(connection,
                "SELECT table_name FROM information_schema.tables "
                        + "WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE' "
                        + "AND table_name <> 'flyway_schema_history' ORDER BY table_name");
    }

    private static List<String> constraintNames(Connection connection, String table) throws SQLException {
        return sqlValues(connection,
                "SELECT constraint_name FROM information_schema.table_constraints "
                        + "WHERE table_schema = DATABASE() AND table_name = '" + table + "' "
                        + "ORDER BY constraint_name");
    }

    private static java.util.Map<String, List<String>> indexColumns(Connection connection, String table)
            throws SQLException {
        java.util.Map<String, List<String>> indexes = new java.util.LinkedHashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT index_name, column_name FROM information_schema.statistics "
                        + "WHERE table_schema = DATABASE() AND table_name = ? "
                        + "ORDER BY index_name, seq_in_index")) {
            statement.setString(1, table);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    indexes.computeIfAbsent(result.getString("index_name"), ignored -> new ArrayList<>())
                            .add(result.getString("column_name"));
                }
            }
        }
        return indexes;
    }

    private static long rowCount(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            result.next();
            return result.getLong(1);
        }
    }

    private static String sqlValue(Connection connection, String query) throws SQLException {
        List<String> values = sqlValues(connection, query);
        assertThat(values).hasSize(1);
        return values.getFirst();
    }

    private static List<String> sqlValues(Connection connection, String query) throws SQLException {
        List<String> values = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(query)) {
            while (result.next()) {
                values.add(result.getString(1));
            }
        }
        return values;
    }

    private static void execute(String sql) throws SQLException {
        try (Connection connection = connection(); Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private static UUID insertCategory(String name, UUID parentId) throws SQLException {
        UUID id = UUID.randomUUID();
        insertCategory(id, name, parentId);
        return id;
    }

    private static void insertCategory(UUID id, String name, UUID parentId) throws SQLException {
        try (Connection connection = connection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO category (id, name, parent_id) VALUES (?, ?, ?)")) {
            statement.setString(1, id.toString());
            statement.setString(2, name);
            statement.setString(3, parentId == null ? null : parentId.toString());
            statement.executeUpdate();
        }
    }

    private static void insertProduct(
            UUID id, String sku, String name, BigDecimal price, String currency,
            UUID categoryId, String status) throws SQLException {
        try (Connection connection = connection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO product (id, sku, name, price, currency, category_id, status, "
                                + "created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            statement.setString(1, id.toString());
            statement.setString(2, sku);
            statement.setString(3, name);
            statement.setBigDecimal(4, price);
            statement.setString(5, currency);
            statement.setString(6, categoryId.toString());
            statement.setString(7, status);
            statement.setString(8, "2026-01-15 09:30:00.000000");
            statement.setString(9, "2026-01-15 09:30:00.000000");
            statement.executeUpdate();
        }
    }

    private static String uniqueSku() {
        return "TST-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8)
                .toUpperCase(Locale.ROOT);
    }

    private static void assertSqlFailure(
            SqlAction action, int errorCode, String sqlState, String messagePart) {
        assertThatThrownBy(action::run)
                .isInstanceOf(SQLException.class)
                .satisfies(thrown -> {
                    SQLException exception = (SQLException) thrown;
                    assertThat(exception.getErrorCode()).isEqualTo(errorCode);
                    assertThat(exception.getSQLState()).isEqualTo(sqlState);
                    assertThat(exception.getMessage()).contains(messagePart);
                });
    }

    @FunctionalInterface
    private interface SqlAction {
        void run() throws Exception;
    }
}
