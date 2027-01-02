package com.mycplus.platform.inventory.web;

import org.slf4j.event.Level;
import org.springframework.http.HttpStatus;

import java.net.URI;

/**
 * Stable machine-readable error codes for the Inventory Service.
 *
 * <p>The code is the enum name. The problem type URI adds a kebab-case slug to
 * {@code urn:mycplus:problem:}. Changing a code or its URI is a breaking API change.
 * Reservation failures are not here: reservations have no HTTP route in this article.
 */
public enum ApiErrorCode {

    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "validation-failed", "Validation failed", Level.DEBUG),
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "invalid-request", "Invalid request", Level.DEBUG),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "unauthenticated", "Authentication required", Level.DEBUG),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "access-denied", "Access denied", Level.DEBUG),
    INVENTORY_ITEM_NOT_FOUND(
            HttpStatus.NOT_FOUND, "inventory-item-not-found", "Inventory item not found", Level.DEBUG),
    ROUTE_NOT_FOUND(HttpStatus.NOT_FOUND, "route-not-found", "Route not found", Level.DEBUG),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "method-not-allowed", "Method not allowed", Level.DEBUG),
    NOT_ACCEPTABLE(HttpStatus.NOT_ACCEPTABLE, "not-acceptable", "Not acceptable", Level.DEBUG),
    INVENTORY_ITEM_EXISTS(
            HttpStatus.CONFLICT, "inventory-item-exists", "Inventory item already exists", Level.INFO),
    STOCK_BELOW_RESERVED(
            HttpStatus.CONFLICT, "stock-below-reserved", "Stock below reserved", Level.INFO),
    LOGIN_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "login-unavailable", "Login unavailable", Level.WARN),
    UNSUPPORTED_MEDIA_TYPE(
            HttpStatus.UNSUPPORTED_MEDIA_TYPE,
            "unsupported-media-type",
            "Unsupported media type",
            Level.DEBUG),
    REQUEST_REJECTED(null, "request-rejected", "Request rejected", Level.DEBUG),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "internal-error", "Internal server error", Level.ERROR);

    private static final String TYPE_PREFIX = "urn:mycplus:problem:";

    private final HttpStatus status;
    private final String slug;
    private final String title;
    private final Level logLevel;

    ApiErrorCode(HttpStatus status, String slug, String title, Level logLevel) {
        this.status = status;
        this.slug = slug;
        this.title = title;
        this.logLevel = logLevel;
    }

    public String code() {
        return name();
    }

    public HttpStatus status() {
        return status;
    }

    public String slug() {
        return slug;
    }

    public String title() {
        return title;
    }

    public Level logLevel() {
        return logLevel;
    }

    public URI type() {
        return URI.create(TYPE_PREFIX + slug);
    }
}
