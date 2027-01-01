package com.mycplus.platform.user.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "customer_profile")
public class CustomerProfileEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "keycloak_subject", nullable = false, length = 36)
    private String keycloakSubject;

    @Column(name = "email", nullable = false, length = 254)
    private String email;

    @Column(name = "default_address_id")
    private UUID defaultAddressId;

    protected CustomerProfileEntity() {
    }

    public CustomerProfileEntity(UUID id, String keycloakSubject, String email, UUID defaultAddressId) {
        this.id = id;
        this.keycloakSubject = keycloakSubject;
        this.email = email;
        this.defaultAddressId = defaultAddressId;
    }

    public UUID getId() {
        return id;
    }

    public String getKeycloakSubject() {
        return keycloakSubject;
    }

    public String getEmail() {
        return email;
    }

    public UUID getDefaultAddressId() {
        return defaultAddressId;
    }

    void setDefaultAddressId(UUID defaultAddressId) {
        this.defaultAddressId = defaultAddressId;
    }
}
