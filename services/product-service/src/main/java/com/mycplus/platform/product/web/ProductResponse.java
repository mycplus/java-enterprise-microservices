package com.mycplus.platform.product.web;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/**
 * The product shape returned by public and admin endpoints.
 */
public record ProductResponse(
        UUID id,
        String sku,
        String name,
        String price,
        UUID categoryId,
        @Schema(description = "Category name. Always sent; optional in the contract so older clients can ignore it.")
        String categoryName,
        @Schema(description = "Publication status.", allowableValues = {"DRAFT", "ACTIVE", "ARCHIVED"})
        String status) {
}
