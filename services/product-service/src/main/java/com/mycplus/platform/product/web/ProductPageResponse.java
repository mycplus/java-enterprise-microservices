package com.mycplus.platform.product.web;

import java.util.List;

/**
 * A stable page envelope independent of the repository adapter.
 */
public record ProductPageResponse(
        List<ProductResponse> content,
        int page,
        int size,
        long totalElements,
        long totalPages) {

    public ProductPageResponse {
        content = List.copyOf(content);
    }
}
