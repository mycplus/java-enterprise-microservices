package com.mycplus.article08.naive;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Test-only tables show why two services cannot share one product table and how owned tables
 * plus an order snapshot remove the coupling.
 */
@Tag("failure-demo")
@Testcontainers(disabledWithoutDocker = false)
class SharedProductTableFailureDemoIT {

    @Container
    static final MariaDBContainer DATABASE = new MariaDBContainer("mariadb:12.3.4")
            .withDatabaseName("shop_demo")
            .withUsername("shop_demo")
            .withPassword("demo-password")
            .withStartupTimeout(Duration.ofMinutes(3));

    @BeforeEach
    void removeDemoTables() {
        execute("DROP TABLE IF EXISTS demo_order_line");
        execute("DROP TABLE IF EXISTS demo_inventory_item");
        execute("DROP TABLE IF EXISTS demo_product");
        execute("DROP TABLE IF EXISTS shared_product");
    }

    @Test
    void oneSharedProductTableBreaksBothReadersWhenProductChangesIt() throws Exception {
        execute("""
                CREATE TABLE shared_product (
                    id UUID PRIMARY KEY,
                    sku VARCHAR(24) NOT NULL,
                    name VARCHAR(120) NOT NULL,
                    price_cents INT NOT NULL,
                    stock INT NOT NULL
                ) ENGINE=InnoDB
                """);
        execute("""
                INSERT INTO shared_product (id, sku, name, price_cents, stock)
                VALUES ('00000000-0000-0000-0000-000000000081', 'DSK-SHARED-01',
                        'Shared Desk', 29900, 10)
                """);

        update("UPDATE shared_product SET stock = stock - 2 WHERE sku = 'DSK-SHARED-01'");
        assertThat(queryLong("SELECT stock FROM shared_product WHERE sku = 'DSK-SHARED-01'"))
                .isEqualTo(8);
        assertThat(queryLong("SELECT price_cents FROM shared_product WHERE sku = 'DSK-SHARED-01'"))
                .isEqualTo(29900);

        // The Product team removes stock from its table and renames the price column.
        execute("ALTER TABLE shared_product DROP COLUMN stock");
        execute("ALTER TABLE shared_product CHANGE COLUMN price_cents price DECIMAL(19,2) NOT NULL");

        assertSqlFailure(
                () -> update("UPDATE shared_product SET stock = stock - 2 WHERE sku = 'DSK-SHARED-01'"),
                1054, "42S22", "Unknown column 'stock'");
        assertSqlFailure(
                () -> queryLong("SELECT price_cents FROM shared_product WHERE sku = 'DSK-SHARED-01'"),
                1054, "42S22", "Unknown column 'price_cents'");
    }

    @Test
    void ownedTablesAndAnOrderSnapshotSurviveAProductChange() throws Exception {
        execute("""
                CREATE TABLE demo_product (
                    id UUID PRIMARY KEY,
                    sku VARCHAR(24) NOT NULL,
                    name VARCHAR(120) NOT NULL,
                    price DECIMAL(19,2) NOT NULL,
                    currency CHAR(3) NOT NULL,
                    created_at DATETIME(6) NOT NULL,
                    updated_at DATETIME(6) NOT NULL
                ) ENGINE=InnoDB
                """);
        execute("""
                CREATE TABLE demo_inventory_item (
                    product_id UUID PRIMARY KEY,
                    on_hand INT NOT NULL,
                    reserved INT NOT NULL,
                    CONSTRAINT ck_demo_stock CHECK (on_hand >= reserved AND reserved >= 0)
                ) ENGINE=InnoDB
                """);
        execute("""
                CREATE TABLE demo_order_line (
                    id UUID PRIMARY KEY,
                    order_id UUID NOT NULL,
                    product_id UUID NOT NULL,
                    product_name VARCHAR(120) NOT NULL,
                    unit_price DECIMAL(19,2) NOT NULL,
                    currency CHAR(3) NOT NULL,
                    quantity INT NOT NULL,
                    line_total DECIMAL(19,2) NOT NULL
                ) ENGINE=InnoDB
                """);

        UUID productId = UUID.randomUUID();
        insertProduct(productId, "DSK-OWNED-01", "Owned Desk", "299.00");
        execute("""
                INSERT INTO demo_inventory_item (product_id, on_hand, reserved)
                VALUES ('%s', 10, 0)
                """.formatted(productId));
        insertOrderLine(UUID.randomUUID(), productId, "299.00");

        // Only Product changes its table; Inventory and Order keep their own columns.
        execute("""
                ALTER TABLE demo_product
                    CHANGE COLUMN price unit_price DECIMAL(19,2) NOT NULL,
                    ADD COLUMN description VARCHAR(200) NULL
                """);
        execute("UPDATE demo_product SET unit_price = 349.00 WHERE id = '%s'".formatted(productId));

        update("UPDATE demo_inventory_item SET reserved = reserved + 2 WHERE product_id = '%s'"
                .formatted(productId));
        assertThat(queryLong("SELECT reserved FROM demo_inventory_item WHERE product_id = '%s'"
                .formatted(productId))).isEqualTo(2);
        assertThat(queryString("""
                SELECT CONCAT(product_name, ':', unit_price, ':', line_total)
                FROM demo_order_line WHERE product_id = '%s'
                """.formatted(productId))).isEqualTo("Owned Desk:299.00:598.00");

        insertOrderLine(UUID.randomUUID(), productId, "349.00");
        assertThat(queryLong("SELECT COUNT(*) FROM demo_order_line WHERE product_id = '%s'"
                .formatted(productId))).isEqualTo(2);
        assertThat(queryString("""
                SELECT GROUP_CONCAT(CONCAT(product_name, ':', unit_price) ORDER BY unit_price SEPARATOR '|')
                FROM demo_order_line WHERE product_id = '%s'
                """.formatted(productId))).isEqualTo("Owned Desk:299.00|Owned Desk:349.00");
    }

    private static void insertProduct(UUID id, String sku, String name, String price) {
        try (Connection connection = connection();
                PreparedStatement statement = connection.prepareStatement("""
                        INSERT INTO demo_product
                            (id, sku, name, price, currency, created_at, updated_at)
                        VALUES (?, ?, ?, ?, 'USD', '2026-01-15 09:30:00.000000',
                                '2026-01-15 09:30:00.000000')
                        """)) {
            statement.setString(1, id.toString());
            statement.setString(2, sku);
            statement.setString(3, name);
            statement.setBigDecimal(4, new BigDecimal(price));
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static void insertOrderLine(UUID id, UUID productId, String unitPrice) {
        execute("""
                INSERT INTO demo_order_line
                    (id, order_id, product_id, product_name, unit_price, currency, quantity, line_total)
                VALUES ('%s', '%s', '%s', 'Owned Desk', %s, 'USD', 2, %s)
                """.formatted(id, UUID.randomUUID(), productId, unitPrice,
                new BigDecimal(unitPrice).multiply(BigDecimal.valueOf(2))));
    }

    private static Connection connection() throws SQLException {
        return DriverManager.getConnection(
                DATABASE.getJdbcUrl(), DATABASE.getUsername(), DATABASE.getPassword());
    }

    private static void execute(String sql) {
        try (Connection connection = connection(); Statement statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (SQLException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static int update(String sql) throws SQLException {
        try (Connection connection = connection(); Statement statement = connection.createStatement()) {
            return statement.executeUpdate(sql);
        }
    }

    private static long queryLong(String sql) throws SQLException {
        try (Connection connection = connection();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(sql)) {
            assertThat(result.next()).isTrue();
            return result.getLong(1);
        }
    }

    private static String queryString(String sql) throws SQLException {
        try (Connection connection = connection();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(sql)) {
            assertThat(result.next()).isTrue();
            return result.getString(1);
        }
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
