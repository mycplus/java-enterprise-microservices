package com.mycplus.platform.product.web;

import java.util.List;
import java.util.UUID;

/**
 * A category and its children. Order is the order supplied by the category tree.
 */
public record CategoryNodeResponse(
        UUID id,
        String name,
        List<CategoryNodeResponse> children) {

    public CategoryNodeResponse {
        children = List.copyOf(children);
    }
}
