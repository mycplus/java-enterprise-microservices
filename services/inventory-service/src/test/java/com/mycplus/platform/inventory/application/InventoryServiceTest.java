package com.mycplus.platform.inventory.application;

import com.mycplus.platform.inventory.domain.InventoryItem;
import com.mycplus.platform.inventory.domain.ReservationLine;
import com.mycplus.platform.inventory.domain.ReservationStatus;
import com.mycplus.platform.inventory.domain.ReservationView;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The ordering and validation rules of the reservation method, without a database. The MariaDB
 * tests prove the lock behavior; this test fails at once if the merge or the product_id sort is
 * removed from the service, which a two-order race cannot guarantee.
 */
class InventoryServiceTest {

    private static final UUID FIRST = UUID.fromString("00000000-0000-0000-0000-000000000011");
    private static final UUID SECOND = UUID.fromString("00000000-0000-0000-0000-000000000022");
    private static final Instant EXPIRES = Instant.parse("2027-06-01T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-01-02T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void reserveMergesDuplicateProductsAndSortsLinesByProductId() {
        RecordingRepository repository = new RecordingRepository();
        InventoryService service = new InventoryService(repository, CLOCK);
        UUID orderId = UUID.randomUUID();

        ReservationView reservation = service.reserve(orderId, List.of(
                new ReservationLine(SECOND, 1),
                new ReservationLine(FIRST, 2),
                new ReservationLine(SECOND, 2),
                new ReservationLine(FIRST, 1)), EXPIRES);

        assertThat(repository.orderId).isEqualTo(orderId);
        assertThat(repository.expiresAt).isEqualTo(EXPIRES);
        assertThat(repository.lines).containsExactly(
                new ReservationLine(FIRST, 3), new ReservationLine(SECOND, 3));
        assertThat(reservation.lines()).containsExactly(
                new ReservationLine(FIRST, 3), new ReservationLine(SECOND, 3));
        assertThat(reservation.status()).isEqualTo(ReservationStatus.HELD);
    }

    @Test
    void reserveRejectsLinesThatCannotBeStored() {
        RecordingRepository repository = new RecordingRepository();
        InventoryService service = new InventoryService(repository, CLOCK);

        for (List<ReservationLine> invalid : List.<List<ReservationLine>>of(
                List.of(),
                List.of(new ReservationLine(FIRST, 0)),
                List.of(new ReservationLine(FIRST, -1)),
                List.of(new ReservationLine(FIRST, 600_000), new ReservationLine(FIRST, 600_000)))) {
            assertThatThrownBy(() -> service.reserve(UUID.randomUUID(), invalid, EXPIRES))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(repository.lines).isNull();
    }

    private static final class RecordingRepository implements InventoryRepository {

        private UUID orderId;
        private Instant expiresAt;
        private List<ReservationLine> lines;

        @Override
        public Optional<InventoryItem> findItem(UUID productId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<InventoryItem> findLowStock(int threshold) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void createItem(UUID productId, int onHand, String reason, Instant occurredAt) {
            throw new UnsupportedOperationException();
        }

        @Override
        public AdjustmentResult adjust(UUID productId, int delta, String reason, Instant occurredAt) {
            throw new UnsupportedOperationException();
        }

        @Override
        public ReservationView reserve(UUID orderId, List<ReservationLine> lines, Instant expiresAt) {
            this.orderId = orderId;
            this.lines = List.copyOf(lines);
            this.expiresAt = expiresAt;
            return new ReservationView(
                    UUID.randomUUID(), orderId, ReservationStatus.HELD, expiresAt, lines);
        }

        @Override
        public Optional<ReservationView> findReservation(UUID orderId) {
            return Optional.empty();
        }

        @Override
        public ReservationView release(UUID orderId) {
            throw new UnsupportedOperationException();
        }
    }
}
