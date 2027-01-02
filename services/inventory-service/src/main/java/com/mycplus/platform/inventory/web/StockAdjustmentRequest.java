package com.mycplus.platform.inventory.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Changes on_hand by a signed delta and records why. */
public record StockAdjustmentRequest(
        @Schema(example = "-2", minimum = "-1000000", maximum = "1000000")
        @NotNull
        @Min(-1_000_000)
        @Max(1_000_000)
        Integer delta,
        @Schema(example = "Damaged in the warehouse")
        @NotBlank
        @Size(max = 255)
        @Pattern(regexp = "^[^\\p{Cntrl}]+$", message = "must not contain control characters")
        String reason) {
}
