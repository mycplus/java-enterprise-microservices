package com.mycplus.platform.product.application;

/**
 * The product changed after the use case loaded it, so the stale write was rejected.
 */
public final class ProductVersionConflictException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ProductVersionConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
