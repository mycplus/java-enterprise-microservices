package com.mycplus.platform.product.web;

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
        String status) {
}
