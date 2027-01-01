package com.mycplus.platform.user.domain;

import java.util.UUID;

/**
 * The application's view of one customer. The Keycloak subject is the only identity link.
 */
public record CustomerProfile(UUID id, String keycloakSubject, String email, UUID defaultAddressId) {
}
