package com.mycplus.platform.product.web;

import com.mycplus.platform.product.application.CatalogAdminService;
import com.mycplus.platform.product.domain.Product;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

/**
 * Admin product writes. These routes have no authentication until Article 11; use them locally only.
 */
@RestController
@RequestMapping("/api/v1/admin/products")
public class AdminProductController {

    private static final String BASE_PATH = "/api/v1/admin/products/";

    private final CatalogAdminService adminService;

    public AdminProductController(CatalogAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable UUID id) {
        return CatalogWebMapper.toResponse(ApiErrors.call(() -> adminService.get(id)));
    }

    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        Product product = ApiErrors.call(() -> adminService.create(CatalogWebMapper.toDetails(request)));
        return ResponseEntity.created(URI.create(BASE_PATH + product.id()))
                .body(CatalogWebMapper.toResponse(product));
    }

    @PutMapping("/{id}")
    public ProductResponse update(@PathVariable UUID id, @Valid @RequestBody ProductRequest request) {
        Product product = ApiErrors.call(() -> adminService.update(id, CatalogWebMapper.toDetails(request)));
        return CatalogWebMapper.toResponse(product);
    }

    @PostMapping("/{id}/publish")
    public ProductResponse publish(@PathVariable UUID id) {
        return CatalogWebMapper.toResponse(ApiErrors.call(() -> adminService.publish(id)));
    }

    @PostMapping("/{id}/unpublish")
    public ProductResponse unpublish(@PathVariable UUID id) {
        return CatalogWebMapper.toResponse(ApiErrors.call(() -> adminService.unpublish(id)));
    }

    @PostMapping("/{id}/archive")
    public ProductResponse archive(@PathVariable UUID id) {
        return CatalogWebMapper.toResponse(ApiErrors.call(() -> adminService.archive(id)));
    }
}
