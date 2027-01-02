package com.mycplus.platform.inventory.web;

/**
 * One validation failure inside the {@code errors} extension of a Problem Details response.
 * Rejected values are never included.
 */
public record FieldViolation(String field, String message) {
}
