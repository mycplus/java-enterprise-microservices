package com.mycplus.platform.product.application;

import java.util.List;

/**
 * One page of a larger result.
 *
 * <p>{@code page} is zero-based. An empty result has zero pages, and a page beyond the end is empty.
 * The content may be shorter than the total suggests: a database counts and reads in two queries,
 * and a product can be archived between them.
 */
public record Page<T>(List<T> content, int page, int size, long totalElements) {

    public Page {
        if (content == null) {
            throw new IllegalArgumentException("content must not be null");
        }
        if (page < 0) {
            throw new IllegalArgumentException("page must not be negative");
        }
        if (size < 1) {
            throw new IllegalArgumentException("size must be at least 1");
        }
        if (totalElements < 0) {
            throw new IllegalArgumentException("totalElements must not be negative");
        }
        if (content.size() > size) {
            throw new IllegalArgumentException("content must not hold more than " + size + " items");
        }
        content = List.copyOf(content);
    }

    public long totalPages() {
        return Math.ceilDiv(totalElements, (long) size);
    }
}
