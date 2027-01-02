package com.mycplus.platform.inventory.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.UUID;

/**
 * The JPA view of a stock row. Production writes use the guarded SQL in
 * {@link JpaInventoryRepository}; the test-only optimistic and pessimistic approaches load and
 * save this entity, which is why it carries {@code @Version}.
 */
@Entity
@Table(name = "inventory_item")
public class InventoryItemEntity {

    @Id
    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "on_hand", nullable = false)
    private int onHand;

    @Column(name = "reserved", nullable = false)
    private int reserved;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected InventoryItemEntity() {
    }

    public InventoryItemEntity(UUID productId, int onHand, int reserved) {
        this.productId = productId;
        this.onHand = onHand;
        this.reserved = reserved;
    }

    public UUID getProductId() {
        return productId;
    }

    public int getOnHand() {
        return onHand;
    }

    public int getReserved() {
        return reserved;
    }

    public void setReserved(int reserved) {
        this.reserved = reserved;
    }

    public Long getVersion() {
        return version;
    }

    public int available() {
        return onHand - reserved;
    }
}
