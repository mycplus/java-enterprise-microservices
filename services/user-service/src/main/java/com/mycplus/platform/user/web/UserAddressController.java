package com.mycplus.platform.user.web;

import com.mycplus.platform.user.application.UserAccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/**
 * The caller's addresses. Every lookup is scoped by the profile behind the token subject, so a
 * foreign address gets the same 404 as an address that does not exist.
 */
@RestController
@RequestMapping(path = "/api/v1/users/me/addresses", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "My addresses", description = "The authenticated customer's own addresses.")
public class UserAddressController {

    private static final String BASE_PATH = "/api/v1/users/me/addresses/";

    private final UserAccountService service;

    public UserAddressController(UserAccountService service) {
        this.service = service;
    }

    @Operation(operationId = "listMyAddresses", summary = "List the caller's addresses")
    @GetMapping
    public List<AddressResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return service.listAddresses(jwt.getSubject()).stream()
                .map(UserWebMapper::toResponse)
                .toList();
    }

    @Operation(operationId = "createMyAddress", summary = "Create an address for the caller")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<AddressResponse> create(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AddressRequest request) {
        AddressResponse response = UserWebMapper.toResponse(
                service.createAddress(jwt.getSubject(), UserWebMapper.toInput(request)));
        return ResponseEntity.created(URI.create(BASE_PATH + response.id())).body(response);
    }

    @Operation(operationId = "getMyAddress", summary = "Read one of the caller's addresses")
    @GetMapping("/{addressId}")
    public AddressResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID addressId) {
        return UserWebMapper.toResponse(service.getAddress(jwt.getSubject(), addressId));
    }

    @Operation(operationId = "updateMyAddress", summary = "Update one of the caller's addresses")
    @PutMapping(path = "/{addressId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public AddressResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID addressId,
            @Valid @RequestBody AddressRequest request) {
        return UserWebMapper.toResponse(
                service.updateAddress(jwt.getSubject(), addressId, UserWebMapper.toInput(request)));
    }

    @Operation(operationId = "deleteMyAddress", summary = "Delete one of the caller's addresses")
    @DeleteMapping("/{addressId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID addressId) {
        service.deleteAddress(jwt.getSubject(), addressId);
    }
}
