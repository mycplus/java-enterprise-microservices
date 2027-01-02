package com.mycplus.platform.inventory.locking;

import com.mycplus.platform.inventory.infrastructure.persistence.InventoryItemEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

/** Test-only pessimistic finder: SELECT ... FOR UPDATE. */
public interface LockingInventoryItemRepository extends Repository<InventoryItemEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from InventoryItemEntity i where i.productId = :productId")
    Optional<InventoryItemEntity> findForUpdate(@Param("productId") UUID productId);
}
