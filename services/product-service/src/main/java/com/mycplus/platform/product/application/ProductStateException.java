package com.mycplus.platform.product.application;

public final class ProductStateException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ProductStateException(String message, Throwable cause) {
        super(message, cause);
    }
}
