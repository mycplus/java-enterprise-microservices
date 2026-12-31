package com.mycplus.platform.product.web;

import com.mycplus.platform.product.application.CatalogAdminService;
import com.mycplus.platform.product.application.ProductWithCategory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

/**
 * Admin product writes. These routes have no authentication until Article 11; use them locally only.
 */
@RestController
@RequestMapping(path = "/api/v1/admin/products", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Admin products", description = "Local-only product management. No login until Article 11.")
public class AdminProductController {

    private static final String BASE_PATH = "/api/v1/admin/products/";

    private final CatalogAdminService adminService;

    public AdminProductController(CatalogAdminService adminService) {
        this.adminService = adminService;
    }

    @Operation(operationId = "getAdminProduct", summary = "Get one product as an administrator")
    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable UUID id) {
        return CatalogWebMapper.toResponse(adminService.get(id));
    }

    @Operation(operationId = "createProduct", summary = "Create a draft product")
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        ProductWithCategory product = adminService.create(CatalogWebMapper.toDetails(request));
        return ResponseEntity.created(URI.create(BASE_PATH + product.product().id()))
                .body(CatalogWebMapper.toResponse(product));
    }

    @Operation(operationId = "updateProduct", summary = "Replace a product's editable fields")
    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ProductResponse update(@PathVariable UUID id, @Valid @RequestBody ProductRequest request) {
        ProductWithCategory product = adminService.update(id, CatalogWebMapper.toDetails(request));
        return CatalogWebMapper.toResponse(product);
    }

    @Operation(operationId = "publishProduct", summary = "Publish a draft product")
    @PostMapping("/{id}/publish")
    public ProductResponse publish(@PathVariable UUID id) {
        return CatalogWebMapper.toResponse(adminService.publish(id));
    }

    @Operation(operationId = "unpublishProduct", summary = "Unpublish an active product")
    @PostMapping("/{id}/unpublish")
    public ProductResponse unpublish(@PathVariable UUID id) {
        return CatalogWebMapper.toResponse(adminService.unpublish(id));
    }

    @Operation(operationId = "archiveProduct", summary = "Archive a product")
    @PostMapping("/{id}/archive")
    public ProductResponse archive(@PathVariable UUID id) {
        return CatalogWebMapper.toResponse(adminService.archive(id));
    }
}
