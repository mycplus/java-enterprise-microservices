package com.mycplus.platform.inventory.locking;

import com.mycplus.platform.inventory.domain.ReservationLine;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/** Stores the reservation header and lines for the test-only approaches, in the same shape as production. */
final class ReservationRows {

    private ReservationRows() {
    }

    static void insertHeader(
            JdbcTemplate jdbc,
            UUID reservationId,
            UUID orderId,
            Instant expiresAt) {
        jdbc.update("""
                INSERT INTO stock_reservation (id, order_id, status, expires_at)
                VALUES (?, ?, 'HELD', ?)
                """, reservationId.toString(), orderId.toString(),
                LocalDateTime.ofInstant(expiresAt, ZoneOffset.UTC));
    }

    static void insertLines(JdbcTemplate jdbc, UUID reservationId, List<ReservationLine> orderedLines) {
        for (ReservationLine line : orderedLines) {
            jdbc.update("""
                    INSERT INTO stock_reservation_line (reservation_id, product_id, quantity)
                    VALUES (?, ?, ?)
                    """, reservationId.toString(), line.productId().toString(), line.quantity());
        }
    }
}
