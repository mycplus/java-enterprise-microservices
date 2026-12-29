package com.mycplus.platform.product.web;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * The four fields a client may set on a product. Identity, status and currency are absent.
 */
public record ProductRequest(
        @NotBlank
        @Size(min = 3, max = 24)
        @Pattern(regexp = "^[A-Z0-9]+(?:-[A-Z0-9]+)*$",
                message = "must be uppercase letters and digits, in groups joined by hyphens")
        String sku,

        @NotBlank
        @Size(max = 120)
        String name,

        @NotBlank
        @Pattern(regexp = "^[0-9]{1,17}(\\.[0-9]{1,2})?$",
                message = "must be an amount such as 649.00")
        @DecimalMin("0.01")
        String price,

        @NotNull
        UUID categoryId) {
}
