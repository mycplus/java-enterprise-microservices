package com.mycplus.platform.inventory.infrastructure.persistence;

import com.mycplus.platform.inventory.domain.ReservationLine;
import com.mycplus.platform.inventory.domain.ReservationStatus;
import com.mycplus.platform.inventory.domain.ReservationView;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * The whole-transaction deadlock retry: a 1213 (or another CannotAcquireLockException) rolls the
 * transaction back, so the service starts it again from the header insert. The JdbcTemplate stub
 * scripts the exception, which makes the retry rule testable without provoking a real deadlock.
 */
class JpaInventoryRepositoryReserveRetryTest {

    private static final Instant EXPIRES = Instant.parse("2027-06-01T12:00:00Z");

    @Test
    void retriesTheWholeReservationTransactionAfterADeadlock() {
        ScriptedJdbc jdbc = new ScriptedJdbc(1);
        JpaInventoryRepository repository = new JpaInventoryRepository(
                mock(InventoryItemJpaRepository.class), jdbc, mock(PlatformTransactionManager.class));
        UUID orderId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        ReservationView view = repository.reserve(
                orderId, List.of(new ReservationLine(productId, 2)), EXPIRES);

        assertThat(view.status()).isEqualTo(ReservationStatus.HELD);
        assertThat(view.orderId()).isEqualTo(orderId);
        assertThat(view.lines()).containsExactly(new ReservationLine(productId, 2));
        assertThat(jdbc.sqls).hasSize(4);
        assertThat(jdbc.sqls.get(0)).contains("INSERT INTO stock_reservation ");
        assertThat(jdbc.sqls.get(1)).contains("INSERT INTO stock_reservation ");
        assertThat(jdbc.sqls.get(2)).contains("UPDATE inventory_item SET reserved = reserved + ?");
        assertThat(jdbc.sqls.get(3)).contains("INSERT INTO stock_reservation_line ");
    }

    @Test
    void givesUpAfterThreeAttempts() {
        ScriptedJdbc jdbc = new ScriptedJdbc(Integer.MAX_VALUE);
        JpaInventoryRepository repository = new JpaInventoryRepository(
                mock(InventoryItemJpaRepository.class), jdbc, mock(PlatformTransactionManager.class));

        assertThatThrownBy(() -> repository.reserve(
                UUID.randomUUID(), List.of(new ReservationLine(UUID.randomUUID(), 1)), EXPIRES))
                .isInstanceOf(CannotAcquireLockException.class);
        assertThat(jdbc.sqls).hasSize(3);
        assertThat(jdbc.sqls).allSatisfy(sql -> assertThat(sql).contains("INSERT INTO stock_reservation "));
    }

    private static final class ScriptedJdbc extends JdbcTemplate {

        private final int failures;
        private final List<String> sqls = new ArrayList<>();

        private ScriptedJdbc(int failures) {
            this.failures = failures;
        }

        @Override
        public int update(String sql, Object... args) {
            sqls.add(sql);
            if (sqls.size() <= failures) {
                throw new CannotAcquireLockException("deadlock (test)");
            }
            return 1;
        }
    }
}
