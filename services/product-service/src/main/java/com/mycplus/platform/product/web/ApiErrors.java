package com.mycplus.platform.product.web;

import com.mycplus.platform.product.application.CategoryNotFoundException;
import com.mycplus.platform.product.application.InvalidProductException;
import com.mycplus.platform.product.application.ProductNotFoundException;
import com.mycplus.platform.product.application.ProductStateException;
import com.mycplus.platform.product.application.SkuConflictException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.function.Supplier;

/**
 * Translates admin use-case failures into statuses. Article 06 replaces this with one handler.
 */
final class ApiErrors {

    private ApiErrors() {
    }

    static <T> T call(Supplier<T> action) {
        try {
            return action.get();
        } catch (ProductNotFoundException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, ex.getMessage(), ex);
        } catch (CategoryNotFoundException | InvalidProductException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        } catch (SkuConflictException | ProductStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage(), ex);
        }
    }
}
