package com.mycplus.platform.user.support;

import com.mycplus.platform.user.application.UserRepository;
import com.mycplus.platform.user.domain.CustomerAddress;
import com.mycplus.platform.user.domain.CustomerProfile;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Small in-memory port for HTTP, slice and OpenAPI tests. The MariaDB tests exercise the real
 * adapter and the upsert; this fake keeps the security and payload tests fast.
 */
public class InMemoryUserRepository implements UserRepository {

    private final Map<String, CustomerProfile> profiles = new ConcurrentHashMap<>();
    private final Map<UUID, CustomerAddress> addresses = new ConcurrentHashMap<>();

    @Override
    public synchronized Optional<CustomerProfile> findProfileBySubject(String subject) {
        return Optional.ofNullable(profiles.get(subject));
    }

    @Override
    public synchronized CustomerProfile upsertProfile(String subject, String email) {
        CustomerProfile profile = profiles.get(subject);
        if (profile == null) {
            profile = new CustomerProfile(UUID.randomUUID(), subject, email, null);
        }
        else {
            profile = new CustomerProfile(profile.id(), subject, email, profile.defaultAddressId());
        }
        profiles.put(subject, profile);
        return profile;
    }

    @Override
    public synchronized void setDefaultAddress(UUID profileId, UUID addressId) {
        profiles.replaceAll((subject, profile) -> profile.id().equals(profileId)
                ? new CustomerProfile(profile.id(), subject, profile.email(), addressId)
                : profile);
    }

    @Override
    public synchronized void clearDefaultAddress(UUID profileId, UUID addressId) {
        profiles.replaceAll((subject, profile) -> profile.id().equals(profileId)
                && addressId.equals(profile.defaultAddressId())
                ? new CustomerProfile(profile.id(), subject, profile.email(), null)
                : profile);
    }

    @Override
    public synchronized List<CustomerAddress> findAddresses(UUID profileId) {
        return addresses.values().stream()
                .filter(address -> address.customerProfileId().equals(profileId))
                .sorted(Comparator.comparing(address -> address.id().toString()))
                .toList();
    }

    @Override
    public synchronized Optional<CustomerAddress> findAddress(UUID profileId, UUID addressId) {
        return Optional.ofNullable(addresses.get(addressId))
                .filter(address -> address.customerProfileId().equals(profileId));
    }

    @Override
    public synchronized Optional<CustomerAddress> findAddressForUpdate(UUID profileId, UUID addressId) {
        return findAddress(profileId, addressId);
    }

    @Override
    public synchronized CustomerAddress createAddress(CustomerAddress address) {
        addresses.put(address.id(), address);
        return address;
    }

    @Override
    public synchronized CustomerAddress updateAddress(CustomerAddress address) {
        addresses.put(address.id(), address);
        return address;
    }

    @Override
    public synchronized boolean deleteAddress(UUID profileId, UUID addressId) {
        CustomerAddress address = addresses.get(addressId);
        if (address == null || !address.customerProfileId().equals(profileId)) {
            return false;
        }
        if (addressId.equals(profileIdDefault(profileId))) {
            clearDefaultAddress(profileId, addressId);
        }
        addresses.remove(addressId);
        return true;
    }

    public synchronized int profileCount() {
        return profiles.size();
    }

    public synchronized int addressCount() {
        return addresses.size();
    }

    private UUID profileIdDefault(UUID profileId) {
        return profiles.values().stream()
                .filter(profile -> profile.id().equals(profileId))
                .map(CustomerProfile::defaultAddressId)
                .findFirst()
                .orElse(null);
    }
}
