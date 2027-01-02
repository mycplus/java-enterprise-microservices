package com.mycplus.platform.inventory.locking;

import com.mycplus.platform.inventory.application.InsufficientStockException;
import com.mycplus.platform.inventory.domain.ReservationLine;
import com.mycplus.platform.inventory.infrastructure.persistence.InventoryItemEntity;
import com.mycplus.platform.inventory.infrastructure.persistence.InventoryItemJpaRepository;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Test-only pessimistic approach: lock each item with SELECT ... FOR UPDATE in product_id order,
 * check availability, change reserved and save. A waiting request reads the latest committed row
 * after the lock is released, so there is no retry.
 */
public class PessimisticReservationApproach implements ReservationApproach {

    private final LockingInventoryItemRepository lockingItems;
    private final InventoryItemJpaRepository items;
    private final TransactionTemplate transactions;

    public PessimisticReservationApproach(
            LockingInventoryItemRepository lockingItems,
            InventoryItemJpaRepository items,
            TransactionTemplate transactions) {
        this.lockingItems = lockingItems;
        this.items = items;
        this.transactions = transactions;
    }

    @Override
    public String name() {
        return "pessimistic FOR UPDATE";
    }

    @Override
    public void reserve(UUID orderId, List<ReservationLine> lines, Instant expiresAt) {
        List<ReservationLine> ordered = lines.stream()
                .sorted(Comparator.comparing(ReservationLine::productId))
                .toList();
        transactions.executeWithoutResult(status -> {
            for (ReservationLine line : ordered) {
                InventoryItemEntity item = lockingItems.findForUpdate(line.productId())
                        .orElseThrow(() -> new InsufficientStockException(line.productId(), line.quantity()));
                if (item.available() < line.quantity()) {
                    throw new InsufficientStockException(line.productId(), line.quantity());
                }
                item.setReserved(item.getReserved() + line.quantity());
                items.saveAndFlush(item);
            }
        });
    }
}
