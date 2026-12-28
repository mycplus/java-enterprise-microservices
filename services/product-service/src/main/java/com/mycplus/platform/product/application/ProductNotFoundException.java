package com.mycplus.platform.product.application;

import java.util.UUID;

public final class ProductNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ProductNotFoundException(UUID id) {
        super("product " + id + " was not found");
    }
}
