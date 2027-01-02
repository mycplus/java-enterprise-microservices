package com.mycplus.platform.inventory.web;

import com.mycplus.platform.inventory.application.InventoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Public, advisory stock availability. It says whether a product can be ordered, not how many
 * units exist. The reservation is the authoritative check.
 */
@RestController
@RequestMapping(path = "/api/v1/inventory", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Availability", description = "Public advisory stock availability.")
public class InventoryController {

    private final InventoryService service;

    public InventoryController(InventoryService service) {
        this.service = service;
    }

    @Operation(operationId = "getAvailability", summary = "Read whether a product has available stock")
    @GetMapping("/{productId}/availability")
    public AvailabilityResponse availability(@PathVariable UUID productId) {
        return InventoryWebMapper.toAvailability(productId, service.isAvailable(productId));
    }
}
