package com.mycplus.platform.inventory.web;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/** Exact stock counts for an administrator. Never returned on a public route. */
public record InventoryItemResponse(
        @Schema(example = "00000000-0000-0000-0000-000000000001")
        UUID productId,
        @Schema(example = "5")
        int onHand,
        @Schema(example = "1")
        int reserved,
        @Schema(example = "4")
        int available) {
}
