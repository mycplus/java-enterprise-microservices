package com.mycplus.platform.user.web;

import com.mycplus.platform.user.application.UserAccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The caller's profile. The subject comes from the signed token; there is no user id in the path.
 */
@RestController
@RequestMapping(path = "/api/v1/users/me", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "My profile", description = "The authenticated customer's own profile.")
public class UserController {

    private final UserAccountService service;

    public UserController(UserAccountService service) {
        this.service = service;
    }

    @Operation(operationId = "getMyProfile", summary = "Read the caller's profile")
    @GetMapping
    public ProfileResponse get(@AuthenticationPrincipal Jwt jwt) {
        return UserWebMapper.toResponse(service.getProfile(jwt.getSubject()));
    }

    @Operation(operationId = "saveMyProfile", summary = "Create or update the caller's profile")
    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ProfileResponse save(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProfileRequest request) {
        return UserWebMapper.toResponse(service.saveProfile(jwt.getSubject(), request.email()));
    }
}
