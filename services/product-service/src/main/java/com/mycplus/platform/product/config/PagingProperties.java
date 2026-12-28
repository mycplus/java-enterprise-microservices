package com.mycplus.platform.product.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Paging defaults and the largest page a client may request.
 */
@ConfigurationProperties(prefix = "catalog.paging")
public record PagingProperties(int defaultPage, int defaultSize, int maxSize) {

    public PagingProperties {
        if (defaultPage < 0) {
            throw new IllegalArgumentException("catalog.paging.default-page must be zero or greater");
        }
        if (maxSize < 1) {
            throw new IllegalArgumentException("catalog.paging.max-size must be at least 1");
        }
        if (defaultSize < 1 || defaultSize > maxSize) {
            throw new IllegalArgumentException(
                    "catalog.paging.default-size must be between 1 and catalog.paging.max-size");
        }
    }
}
