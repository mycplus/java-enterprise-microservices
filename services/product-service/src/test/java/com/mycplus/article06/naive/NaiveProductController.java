package com.mycplus.article06.naive;

import com.mycplus.platform.product.web.ProductRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.UUID;

/**
 * The naive API used by the failure demo. It has no advice, correlation filter or error catalog.
 */
@RestController
@RequestMapping("/api/v1/naive/products")
public class NaiveProductController {

    @PostMapping
    public ResponseEntity<ProductRequest> create(@Valid @RequestBody ProductRequest request) {
        return ResponseEntity.created(URI.create("/api/v1/naive/products/" + UUID.randomUUID()))
                .body(request);
    }

    @GetMapping("/{id}")
    public ProductRequest get(@PathVariable UUID id) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "product not found");
    }
}
