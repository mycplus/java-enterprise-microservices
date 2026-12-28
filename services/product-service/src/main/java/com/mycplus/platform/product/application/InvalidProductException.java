package com.mycplus.platform.product.application;

public final class InvalidProductException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidProductException(String message, Throwable cause) {
        super(message, cause);
    }
}
