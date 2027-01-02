package com.mycplus.platform.inventory.web;

import com.mycplus.platform.inventory.domain.InventoryItem;

import java.util.UUID;

final class InventoryWebMapper {

    private InventoryWebMapper() {
    }

    static InventoryItemResponse toResponse(InventoryItem item) {
        return new InventoryItemResponse(
                item.productId(), item.onHand(), item.reserved(), item.available());
    }

    static AvailabilityResponse toAvailability(UUID productId, boolean available) {
        return new AvailabilityResponse(productId, available);
    }
}
