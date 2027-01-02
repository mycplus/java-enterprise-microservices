package com.mycplus.platform.inventory.web;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/** Public advisory answer: whether at least one unit is available. Counts are admin-only. */
public record AvailabilityResponse(
        @Schema(example = "00000000-0000-0000-0000-000000000001")
        UUID productId,
        @Schema(example = "true")
        boolean available) {
}
