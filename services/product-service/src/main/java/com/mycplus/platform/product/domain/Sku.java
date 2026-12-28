package com.mycplus.platform.product.domain;

import java.util.regex.Pattern;

/**
 * A stock keeping unit in canonical form: 3 to 24 uppercase ASCII letters, digits and
 * single hyphens between groups. Input is not repaired.
 */
public record Sku(String value) {

    private static final Pattern FORMAT = Pattern.compile("[A-Z0-9]+(?:-[A-Z0-9]+)*");

    public Sku {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("SKU must not be blank");
        }
        if (value.length() < 3 || value.length() > 24) {
            throw new IllegalArgumentException("SKU must be 3 to 24 characters");
        }
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    "SKU must use uppercase letters, digits and single hyphens between groups");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
