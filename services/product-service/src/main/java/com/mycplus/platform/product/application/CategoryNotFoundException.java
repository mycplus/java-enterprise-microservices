package com.mycplus.platform.product.application;

import java.util.UUID;

public final class CategoryNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public CategoryNotFoundException(UUID id) {
        super("category " + id + " does not exist");
    }
}
