package com.mycplus.platform.inventory.application;

import com.mycplus.platform.inventory.domain.InventoryItem;

public record AdjustmentResult(AdjustmentOutcome outcome, InventoryItem item) {

    public static AdjustmentResult adjusted(InventoryItem item) {
        return new AdjustmentResult(AdjustmentOutcome.ADJUSTED, item);
    }

    public static AdjustmentResult notFound() {
        return new AdjustmentResult(AdjustmentOutcome.NOT_FOUND, null);
    }

    public static AdjustmentResult belowReserved() {
        return new AdjustmentResult(AdjustmentOutcome.BELOW_RESERVED, null);
    }
}
