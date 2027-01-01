package com.mycplus.platform.user.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface CustomerAddressJpaRepository extends JpaRepository<CustomerAddressEntity, UUID> {

    List<CustomerAddressEntity> findByCustomerProfileIdOrderByIdAsc(UUID customerProfileId);

    Optional<CustomerAddressEntity> findByIdAndCustomerProfileId(UUID id, UUID customerProfileId);
}
