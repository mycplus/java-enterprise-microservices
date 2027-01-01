package com.mycplus.platform.user.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

interface CustomerProfileJpaRepository extends JpaRepository<CustomerProfileEntity, UUID> {

    Optional<CustomerProfileEntity> findByKeycloakSubject(String keycloakSubject);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from CustomerProfileEntity p where p.keycloakSubject = :subject")
    Optional<CustomerProfileEntity> lockByKeycloakSubject(@Param("subject") String subject);
}
