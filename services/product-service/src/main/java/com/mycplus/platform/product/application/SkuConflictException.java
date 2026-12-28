package com.mycplus.platform.product.application;

public final class SkuConflictException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public SkuConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
