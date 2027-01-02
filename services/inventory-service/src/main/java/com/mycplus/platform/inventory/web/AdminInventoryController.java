package com.mycplus.platform.inventory.web;

import com.mycplus.platform.inventory.application.InventoryService;
import com.mycplus.platform.inventory.domain.InventoryItem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/**
 * Admin stock reads and writes. These routes require an access token with the ADMIN realm role.
 * Reservations are application methods; there is no HTTP route that reserves or releases stock.
 */
@RestController
@RequestMapping(path = "/api/v1/admin/inventory", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Admin inventory", description = "Stock management for callers with the ADMIN realm role.")
public class AdminInventoryController {

    private static final String BASE_PATH = "/api/v1/admin/inventory/";

    private final InventoryService service;

    public AdminInventoryController(InventoryService service) {
        this.service = service;
    }

    @Operation(operationId = "createInventoryItem", summary = "Set up stock for a product")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<InventoryItemResponse> create(@Valid @RequestBody StockRequest request) {
        InventoryItem item = service.createItem(request.productId(), request.onHand(), request.reason());
        return ResponseEntity.created(URI.create(BASE_PATH + item.productId()))
                .body(InventoryWebMapper.toResponse(item));
    }

    @Operation(operationId = "getInventoryItem", summary = "Read one product's exact stock counts")
    @GetMapping("/{productId}")
    public InventoryItemResponse get(@PathVariable UUID productId) {
        return InventoryWebMapper.toResponse(service.getItem(productId));
    }

    @Operation(operationId = "adjustInventoryStock", summary = "Adjust stock and record the reason")
    @PostMapping(path = "/{productId}/adjustments", consumes = MediaType.APPLICATION_JSON_VALUE)
    public InventoryItemResponse adjust(
            @PathVariable UUID productId, @Valid @RequestBody StockAdjustmentRequest request) {
        return InventoryWebMapper.toResponse(service.adjust(productId, request.delta(), request.reason()));
    }

    @Operation(operationId = "listLowStock", summary = "List products at or below the low-stock threshold")
    @GetMapping("/low-stock")
    public List<InventoryItemResponse> lowStock(@RequestParam(defaultValue = "5") int threshold) {
        if (threshold < 0 || threshold > InventoryService.MAX_ON_HAND) {
            throw new InvalidRequestException("threshold must be between 0 and 1000000.");
        }
        return service.lowStock(threshold).stream().map(InventoryWebMapper::toResponse).toList();
    }
}
