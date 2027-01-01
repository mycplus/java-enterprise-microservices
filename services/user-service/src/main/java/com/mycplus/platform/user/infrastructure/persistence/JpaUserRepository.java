package com.mycplus.platform.user.infrastructure.persistence;

import com.mycplus.platform.user.application.UserRepository;
import com.mycplus.platform.user.domain.CustomerAddress;
import com.mycplus.platform.user.domain.CustomerProfile;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA adapter for profiles and addresses. The profile write is one MariaDB upsert so two first
 * PUTs for the same subject cannot race a read-then-insert.
 */
@Repository
@Profile("!test")
@Transactional(readOnly = true)
public class JpaUserRepository implements UserRepository {

    private static final String UPSERT_PROFILE = """
            INSERT INTO customer_profile (id, keycloak_subject, email, default_address_id)
            VALUES (?, ?, ?, NULL)
            ON DUPLICATE KEY UPDATE email = ?
            """;

    private final CustomerProfileJpaRepository profiles;
    private final CustomerAddressJpaRepository addresses;
    private final JdbcTemplate jdbc;

    public JpaUserRepository(
            CustomerProfileJpaRepository profiles,
            CustomerAddressJpaRepository addresses,
            JdbcTemplate jdbc) {
        this.profiles = profiles;
        this.addresses = addresses;
        this.jdbc = jdbc;
    }

    @Override
    public Optional<CustomerProfile> findProfileBySubject(String subject) {
        return profiles.findByKeycloakSubject(subject).map(JpaUserRepository::toDomain);
    }

    @Override
    @Transactional
    public CustomerProfile upsertProfile(String subject, String email) {
        UUID candidateId = UUID.randomUUID();
        jdbc.update(UPSERT_PROFILE, candidateId.toString(), subject, email, email);
        return profiles.findByKeycloakSubject(subject)
                .map(JpaUserRepository::toDomain)
                .orElseThrow(() -> new IllegalStateException("profile upsert did not return a row"));
    }

    @Override
    @Transactional
    public void setDefaultAddress(UUID profileId, UUID addressId) {
        CustomerProfileEntity profile = profiles.findById(profileId)
                .orElseThrow(() -> new IllegalStateException("profile does not exist"));
        profile.setDefaultAddressId(addressId);
        profiles.save(profile);
    }

    @Override
    @Transactional
    public void clearDefaultAddress(UUID profileId, UUID addressId) {
        profiles.findById(profileId).ifPresent(profile -> {
            if (addressId.equals(profile.getDefaultAddressId())) {
                profile.setDefaultAddressId(null);
                profiles.save(profile);
            }
        });
    }

    @Override
    public List<CustomerAddress> findAddresses(UUID profileId) {
        return addresses.findByCustomerProfileIdOrderByIdAsc(profileId).stream()
                .map(CustomerAddressEntity::toDomain)
                .toList();
    }

    @Override
    public Optional<CustomerAddress> findAddress(UUID profileId, UUID addressId) {
        return addresses.findByIdAndCustomerProfileId(addressId, profileId).map(CustomerAddressEntity::toDomain);
    }

    @Override
    public Optional<CustomerAddress> findAddressForUpdate(UUID profileId, UUID addressId) {
        return addresses.findOwnedForUpdate(addressId, profileId).map(CustomerAddressEntity::toDomain);
    }

    @Override
    @Transactional
    public CustomerAddress createAddress(CustomerAddress address) {
        CustomerAddressEntity entity = new CustomerAddressEntity(address);
        addresses.saveAndFlush(entity);
        return entity.toDomain();
    }

    @Override
    @Transactional
    public CustomerAddress updateAddress(CustomerAddress address) {
        CustomerAddressEntity entity = addresses.findByIdAndCustomerProfileId(address.id(), address.customerProfileId())
                .orElseThrow(() -> new IllegalStateException("address disappeared during update"));
        entity.updateFrom(address);
        addresses.saveAndFlush(entity);
        return entity.toDomain();
    }

    @Override
    @Transactional
    public boolean deleteAddress(UUID profileId, UUID addressId) {
        CustomerProfileEntity profile = profiles.findById(profileId).orElse(null);
        if (profile == null) {
            return false;
        }
        CustomerAddressEntity address = addresses.findOwnedForUpdate(addressId, profileId).orElse(null);
        if (address == null) {
            return false;
        }
        if (addressId.equals(profile.getDefaultAddressId())) {
            profile.setDefaultAddressId(null);
            profiles.save(profile);
        }
        addresses.delete(address);
        addresses.flush();
        return true;
    }

    private static CustomerProfile toDomain(CustomerProfileEntity entity) {
        return new CustomerProfile(
                entity.getId(),
                entity.getKeycloakSubject(),
                entity.getEmail(),
                entity.getDefaultAddressId());
    }
}
