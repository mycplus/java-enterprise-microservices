package com.mycplus.platform.inventory.locking;

import com.mycplus.platform.inventory.domain.ReservationLine;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** One way to reserve stock in the comparison. Only the guarded version is production code. */
public interface ReservationApproach {

    String name();

    void reserve(UUID orderId, List<ReservationLine> lines, Instant expiresAt);

    default void resetCounters() {
    }

    default int conflicts() {
        return 0;
    }

    default int retries() {
        return 0;
    }

    default int exhausted() {
        return 0;
    }
}
