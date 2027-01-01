package com.mycplus.platform.user.application;

import com.mycplus.platform.user.domain.CustomerAddress;
import com.mycplus.platform.user.domain.CustomerProfile;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository {

    Optional<CustomerProfile> findProfileBySubject(String subject);

    /** Reads the profile and keeps its row locked until the transaction ends. */
    Optional<CustomerProfile> lockProfileBySubject(String subject);

    CustomerProfile upsertProfile(String subject, String email);

    void setDefaultAddress(UUID profileId, UUID addressId);

    void clearDefaultAddress(UUID profileId, UUID addressId);

    List<CustomerAddress> findAddresses(UUID profileId);

    Optional<CustomerAddress> findAddress(UUID profileId, UUID addressId);

    CustomerAddress createAddress(CustomerAddress address);

    CustomerAddress updateAddress(CustomerAddress address);

    boolean deleteAddress(UUID profileId, UUID addressId);
}
