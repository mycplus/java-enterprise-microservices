package com.mycplus.platform.inventory.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Sets up stock for a product that has no inventory item yet. */
public record StockRequest(
        @Schema(example = "00000000-0000-0000-0000-000000000002")
        @NotNull
        UUID productId,
        @Schema(example = "10", minimum = "0", maximum = "1000000")
        @NotNull
        @Min(0)
        @Max(1_000_000)
        Integer onHand,
        @Schema(example = "Initial stock")
        @NotBlank
        @Size(max = 255)
        @Pattern(regexp = "^[^\\p{Cntrl}]+$", message = "must not contain control characters")
        String reason) {
}
