package com.mycplus.platform.product.application;

import java.util.List;

/**
 * One page of a larger result.
 *
 * <p>{@code page} is zero-based. The content must contain the number of items implied by the
 * page, size and total, so an empty result has zero pages. A page beyond the end is valid only
 * with empty content.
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
        long offset = (long) page * size;
        int expected = offset >= totalElements
                ? 0
                : (int) Math.min(size, totalElements - offset);
        if (content.size() != expected) {
            throw new IllegalArgumentException(
                    "content must contain " + expected + " item(s) for page "
                            + page + " and size " + size);
        }
        content = List.copyOf(content);
    }

    public long totalPages() {
        return Math.ceilDiv(totalElements, (long) size);
    }
}
