package com.mycplus.platform.product.web;

import org.slf4j.event.Level;
import org.springframework.http.HttpStatus;

import java.net.URI;

/**
 * Stable machine-readable error codes for the Product Service.
 *
 * <p>The code is the enum name. The problem type URI adds a kebab-case slug to
 * {@code urn:mycplus:problem:}. A URN identifies the problem without claiming that a public
 * documentation page exists. Changing a code or its URI is a breaking API change.
 *
 * <p>{@link #REQUEST_REJECTED} is a safety net for other standard MVC client errors and keeps
 * the original 4xx status. Every other entry has a fixed status.
 */
public enum ApiErrorCode {

    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "validation-failed", "Validation failed", Level.DEBUG),
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "invalid-request", "Invalid request", Level.DEBUG),
    UNKNOWN_CATEGORY(HttpStatus.BAD_REQUEST, "unknown-category", "Unknown category", Level.DEBUG),
    INVALID_PRODUCT(HttpStatus.BAD_REQUEST, "invalid-product", "Invalid product", Level.DEBUG),
    PRODUCT_NOT_FOUND(HttpStatus.NOT_FOUND, "product-not-found", "Product not found", Level.DEBUG),
    ROUTE_NOT_FOUND(HttpStatus.NOT_FOUND, "route-not-found", "Route not found", Level.DEBUG),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "method-not-allowed", "Method not allowed", Level.DEBUG),
    NOT_ACCEPTABLE(HttpStatus.NOT_ACCEPTABLE, "not-acceptable", "Not acceptable", Level.DEBUG),
    SKU_CONFLICT(HttpStatus.CONFLICT, "sku-conflict", "SKU conflict", Level.INFO),
    PRODUCT_STATE_CONFLICT(
            HttpStatus.CONFLICT, "product-state-conflict", "Product state conflict", Level.INFO),
    PRODUCT_VERSION_CONFLICT(
            HttpStatus.CONFLICT, "product-version-conflict", "Product version conflict", Level.INFO),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "unauthenticated", "Authentication required", Level.DEBUG),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "access-denied", "Access denied", Level.DEBUG),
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
