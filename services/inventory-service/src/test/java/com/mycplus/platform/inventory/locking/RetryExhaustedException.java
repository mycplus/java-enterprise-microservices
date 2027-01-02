package com.mycplus.platform.inventory.locking;

/** The optimistic approach ran out of retries before it could reserve or reject an order. */
public class RetryExhaustedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public RetryExhaustedException(String message, Throwable cause) {
        super(message, cause);
    }
}
