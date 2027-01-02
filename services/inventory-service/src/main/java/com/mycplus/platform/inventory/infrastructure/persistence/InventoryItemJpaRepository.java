package com.mycplus.platform.inventory.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface InventoryItemJpaRepository extends JpaRepository<InventoryItemEntity, UUID> {

    @Query("""
            select i from InventoryItemEntity i
            where i.onHand - i.reserved <= :threshold
            order by (i.onHand - i.reserved) asc, i.productId asc
            """)
    List<InventoryItemEntity> findLowStock(@Param("threshold") int threshold);
}
