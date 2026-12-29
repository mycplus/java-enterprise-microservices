package com.mycplus.platform.product.web;

/**
 * A query rule the controller could not express as a typed request binding. The advice maps it
 * to {@link ApiErrorCode#INVALID_REQUEST}.
 */
final class InvalidRequestException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    InvalidRequestException(String message) {
        super(message);
    }
}
