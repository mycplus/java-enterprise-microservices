package com.mycplus.platform.user.application;

import com.mycplus.platform.user.domain.CustomerAddress;
import com.mycplus.platform.user.domain.CustomerProfile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Profile and address use cases. The caller's subject comes from the validated JWT; no method
 * accepts a user id.
 */
@Service
public class UserAccountService {

    private final UserRepository repository;

    public UserAccountService(UserRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public CustomerProfile getProfile(String subject) {
        return repository.findProfileBySubject(subject).orElseThrow(ProfileNotFoundException::new);
    }

    @Transactional
    public CustomerProfile saveProfile(String subject, String email) {
        return repository.upsertProfile(subject, email.strip());
    }

    @Transactional(readOnly = true)
    public List<AddressView> listAddresses(String subject) {
        CustomerProfile profile = requireProfile(subject);
        return repository.findAddresses(profile.id()).stream()
                .map(address -> new AddressView(address, address.id().equals(profile.defaultAddressId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public AddressView getAddress(String subject, UUID addressId) {
        CustomerProfile profile = requireProfile(subject);
        CustomerAddress address = repository.findAddress(profile.id(), addressId)
                .orElseThrow(() -> new AddressNotFoundException(addressId));
        return new AddressView(address, address.id().equals(profile.defaultAddressId()));
    }

    @Transactional
    public AddressView createAddress(String subject, AddressInput input) {
        CustomerProfile profile = lockProfile(subject);
        UUID addressId = UUID.randomUUID();
        CustomerAddress address = address(addressId, profile.id(), input);
        repository.createAddress(address);
        boolean makeDefault = Boolean.TRUE.equals(input.defaultAddress());
        if (makeDefault) {
            repository.setDefaultAddress(profile.id(), addressId);
        }
        return new AddressView(address, makeDefault);
    }

    @Transactional
    public AddressView updateAddress(String subject, UUID addressId, AddressInput input) {
        CustomerProfile profile = lockProfile(subject);
        repository.findAddress(profile.id(), addressId)
                .orElseThrow(() -> new AddressNotFoundException(addressId));
        CustomerAddress updated = address(addressId, profile.id(), input);
        repository.updateAddress(updated);
        Boolean requested = input.defaultAddress();
        boolean isDefault;
        if (requested == null) {
            isDefault = addressId.equals(profile.defaultAddressId());
        }
        else if (requested) {
            repository.setDefaultAddress(profile.id(), addressId);
            isDefault = true;
        }
        else {
            repository.clearDefaultAddress(profile.id(), addressId);
            isDefault = false;
        }
        return new AddressView(updated, isDefault);
    }

    @Transactional
    public void deleteAddress(String subject, UUID addressId) {
        CustomerProfile profile = lockProfile(subject);
        if (!repository.deleteAddress(profile.id(), addressId)) {
            throw new AddressNotFoundException(addressId);
        }
    }

    /**
     * Address changes for one customer run one after another. Without the lock, two requests that
     * both set the default address deadlock in the database, and one of them fails.
     */
    private CustomerProfile lockProfile(String subject) {
        return repository.lockProfileBySubject(subject).orElseThrow(ProfileNotFoundException::new);
    }

    private CustomerProfile requireProfile(String subject) {
        return repository.findProfileBySubject(subject).orElseThrow(ProfileNotFoundException::new);
    }

    private static CustomerAddress address(UUID id, UUID profileId, AddressInput input) {
        return new CustomerAddress(
                id,
                profileId,
                required(input.recipient()),
                required(input.addressLine()),
                required(input.city()),
                optional(input.region()),
                optional(input.postalCode()),
                required(input.country()));
    }

    private static String required(String value) {
        return value == null ? null : value.strip();
    }

    private static String optional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.strip();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
