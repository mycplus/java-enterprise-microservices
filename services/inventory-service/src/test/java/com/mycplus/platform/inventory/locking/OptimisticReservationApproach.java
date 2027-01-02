package com.mycplus.platform.inventory.locking;

import com.mycplus.platform.inventory.application.InsufficientStockException;
import com.mycplus.platform.inventory.domain.ReservationLine;
import com.mycplus.platform.inventory.infrastructure.persistence.InventoryItemEntity;
import com.mycplus.platform.inventory.infrastructure.persistence.InventoryItemJpaRepository;
import org.hibernate.exception.SnapshotIsolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Test-only optimistic approach: read the item, check availability, change reserved and save with
 * {@code @Version}. A conflict retries the whole transaction, up to a limit. On MariaDB 12.3.4 a
 * concurrent conflict can surface as SQL error 1020 inside a JpaSystemException instead of the
 * usual optimistic-lock exception, so both are retryable here.
 */
public class OptimisticReservationApproach implements ReservationApproach {

    public static final int DEFAULT_MAX_ATTEMPTS = 5;

    private final InventoryItemJpaRepository items;
    private final TransactionTemplate transactions;
    private final int maxAttempts;
    private final AtomicInteger conflicts = new AtomicInteger();
    private final AtomicInteger retries = new AtomicInteger();
    private final AtomicInteger exhausted = new AtomicInteger();

    public OptimisticReservationApproach(
            InventoryItemJpaRepository items,
            TransactionTemplate transactions,
            int maxAttempts) {
        this.items = items;
        this.transactions = transactions;
        this.maxAttempts = maxAttempts;
    }

    @Override
    public String name() {
        return "optimistic @Version";
    }

    @Override
    public void reserve(UUID orderId, List<ReservationLine> lines, Instant expiresAt) {
        List<ReservationLine> ordered = lines.stream()
                .sorted(Comparator.comparing(ReservationLine::productId))
                .toList();
        for (int attempt = 1; ; attempt++) {
            try {
                transactions.executeWithoutResult(status -> {
                    for (ReservationLine line : ordered) {
                        InventoryItemEntity item = items.findById(line.productId())
                                .orElseThrow(() -> new InsufficientStockException(line.productId(), line.quantity()));
                        if (item.available() < line.quantity()) {
                            throw new InsufficientStockException(line.productId(), line.quantity());
                        }
                        item.setReserved(item.getReserved() + line.quantity());
                        items.saveAndFlush(item);
                    }
                });
                return;
            }
            catch (OptimisticLockingFailureException ex) {
                retryOrGiveUp(attempt, ex);
            }
            catch (JpaSystemException ex) {
                if (!isSnapshotIsolationConflict(ex)) {
                    throw ex;
                }
                retryOrGiveUp(attempt, ex);
            }
        }
    }

    private void retryOrGiveUp(int attempt, RuntimeException failure) {
        conflicts.incrementAndGet();
        if (attempt >= maxAttempts) {
            exhausted.incrementAndGet();
            throw new RetryExhaustedException(
                    "Gave up after " + maxAttempts + " attempts: " + failure.getClass().getSimpleName(), failure);
        }
        retries.incrementAndGet();
    }

    static boolean isSnapshotIsolationConflict(Throwable failure) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current instanceof SnapshotIsolationException) {
                return true;
            }
            if (current instanceof SQLException sql && sql.getErrorCode() == 1020) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void resetCounters() {
        conflicts.set(0);
        retries.set(0);
        exhausted.set(0);
    }

    @Override
    public int conflicts() {
        return conflicts.get();
    }

    @Override
    public int retries() {
        return retries.get();
    }

    @Override
    public int exhausted() {
        return exhausted.get();
    }
}
