package com.mycplus.platform.user.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface CustomerAddressJpaRepository extends JpaRepository<CustomerAddressEntity, UUID> {

    List<CustomerAddressEntity> findByCustomerProfileIdOrderByIdAsc(UUID customerProfileId);

    Optional<CustomerAddressEntity> findByIdAndCustomerProfileId(UUID id, UUID customerProfileId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from CustomerAddressEntity a where a.id = :id and a.customerProfileId = :profileId")
    Optional<CustomerAddressEntity> findOwnedForUpdate(@Param("id") UUID id, @Param("profileId") UUID profileId);
}
