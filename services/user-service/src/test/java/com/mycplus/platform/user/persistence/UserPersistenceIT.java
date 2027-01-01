package com.mycplus.platform.user.persistence;

import com.mycplus.platform.user.application.AddressInput;
import com.mycplus.platform.user.application.AddressNotFoundException;
import com.mycplus.platform.user.application.AddressView;
import com.mycplus.platform.user.application.ProfileNotFoundException;
import com.mycplus.platform.user.application.UserAccountService;
import com.mycplus.platform.user.domain.CustomerAddress;
import com.mycplus.platform.user.domain.CustomerProfile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mariadb.MariaDBContainer;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("it")
@Testcontainers(disabledWithoutDocker = false)
class UserPersistenceIT {

    @Container
    static final MariaDBContainer DATABASE = new MariaDBContainer("mariadb:12.3.4")
            .withDatabaseName("user_db")
            .withUsername("user_app")
            .withPassword("test-user-password")
            .withStartupTimeout(Duration.ofMinutes(3));

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
    }

    @Autowired
    private UserAccountService service;

    @Autowired
    private JdbcTemplate jdbc;

    @Value("${spring.jpa.hibernate.ddl-auto}")
    private String ddlAuto;

    private static String subject() {
        return UUID.randomUUID().toString();
    }

    private static AddressInput address(String recipient, Boolean makeDefault) {
        return new AddressInput(recipient, "1 Market Street", "Springfield", "IL", "62701", "US", makeDefault);
    }

    @Test
    void flywayCreatesAndHibernateValidatesTheUserSchema() {
        assertThat(ddlAuto).isEqualTo("validate");
        Integer tables = jdbc.queryForObject("""
                select count(*) from information_schema.tables
                where table_schema = 'user_db'
                  and table_name in ('customer_profile', 'customer_address', 'flyway_schema_history')
                """, Integer.class);
        assertThat(tables).isEqualTo(3);
        Integer migrations = jdbc.queryForObject(
                "select count(*) from user_db.flyway_schema_history where success = 1", Integer.class);
        assertThat(migrations).isEqualTo(1);
    }

    @Test
    void profileUpsertKeepsItsIdAndTheDefaultPointer() {
        String subject = subject();
        CustomerProfile first = service.saveProfile(subject, "first@example.test");
        CustomerProfile second = service.saveProfile(subject, "second@example.test");

        assertThat(second.id()).isEqualTo(first.id());
        assertThat(second.email()).isEqualTo("second@example.test");
        assertThat(second.defaultAddressId()).isNull();
        assertThat(service.getProfile(subject).email()).isEqualTo("second@example.test");
        assertThatThrownBy(() -> service.getProfile(subject()))
                .isInstanceOf(ProfileNotFoundException.class);
    }

    @Test
    void addressesAreOwnerScopedAndDefaultChangesFollowTheRules() {
        String subjectA = subject();
        String subjectB = subject();
        service.saveProfile(subjectA, "a@example.test");
        service.saveProfile(subjectB, "b@example.test");

        AddressView created = service.createAddress(subjectA, address("Casey Customer", false));
        UUID addressId = created.address().id();
        assertThat(created.defaultAddress()).isFalse();
        assertThat(service.getAddress(subjectA, addressId).address().recipient()).isEqualTo("Casey Customer");
        assertThatThrownBy(() -> service.getAddress(subjectB, addressId))
                .isInstanceOf(AddressNotFoundException.class);
        assertThatThrownBy(() -> service.updateAddress(subjectB, addressId, address("Mallory Other", true)))
                .isInstanceOf(AddressNotFoundException.class);
        assertThatThrownBy(() -> service.deleteAddress(subjectB, addressId))
                .isInstanceOf(AddressNotFoundException.class);

        AddressView madeDefault = service.updateAddress(subjectA, addressId, address("Casey Customer", true));
        assertThat(madeDefault.defaultAddress()).isTrue();
        assertThat(service.getProfile(subjectA).defaultAddressId()).isEqualTo(addressId);

        AddressView kept = service.updateAddress(subjectA, addressId, address("Casey Customer", null));
        assertThat(kept.defaultAddress()).isTrue();
        AddressView cleared = service.updateAddress(subjectA, addressId, address("Casey Customer", false));
        assertThat(cleared.defaultAddress()).isFalse();
        assertThat(service.getProfile(subjectA).defaultAddressId()).isNull();

        AddressView second = service.createAddress(subjectA, address("Casey Customer", true));
        assertThat(service.getProfile(subjectA).defaultAddressId()).isEqualTo(second.address().id());
        service.deleteAddress(subjectA, second.address().id());
        assertThat(service.getProfile(subjectA).defaultAddressId()).isNull();
        assertThatThrownBy(() -> service.getAddress(subjectA, second.address().id()))
                .isInstanceOf(AddressNotFoundException.class);
        assertThat(service.listAddresses(subjectA)).hasSize(1);

        assertThatThrownBy(() -> service.createAddress(subject(), address("No Profile", false)))
                .isInstanceOf(ProfileNotFoundException.class);
    }

    @Test
    void simultaneousDefaultAddressesAllSucceed() throws Exception {
        String subject = subject();
        service.saveProfile(subject, "casey@example.test");
        int requests = 4;
        try (ExecutorService pool = Executors.newFixedThreadPool(requests)) {
            for (int round = 0; round < 5; round++) {
                CyclicBarrier start = new CyclicBarrier(requests);
                List<Future<AddressView>> results = new ArrayList<>();
                for (int i = 0; i < requests; i++) {
                    results.add(pool.submit(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return service.createAddress(subject, address("Casey Customer", true));
                    }));
                }
                for (Future<AddressView> result : results) {
                    assertThat(result.get(30, TimeUnit.SECONDS).defaultAddress()).isTrue();
                }
            }
        }
        List<AddressView> saved = service.listAddresses(subject);
        assertThat(saved).hasSize(5 * requests);
        assertThat(saved).filteredOn(AddressView::defaultAddress).hasSize(1);
    }

    @Test
    void schemaRejectsDuplicateSubjectsAndInvalidAddressRows() {
        String subject = subject();
        UUID profileId = UUID.randomUUID();
        jdbc.update("""
                insert into customer_profile (id, keycloak_subject, email, default_address_id)
                values (?, ?, ?, null)
                """, profileId.toString(), subject, "schema@example.test");

        assertThatThrownBy(() -> jdbc.update("""
                insert into customer_profile (id, keycloak_subject, email, default_address_id)
                values (?, ?, ?, null)
                """, UUID.randomUUID().toString(), subject, "other@example.test"))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbc.update("""
                insert into customer_address (id, customer_profile_id, recipient, address_line,
                    city, region, postal_code, country)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID().toString(), profileId.toString(), "Casey", "1 Market Street",
                "Springfield", null, null, "us"))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbc.update("""
                insert into customer_address (id, customer_profile_id, recipient, address_line,
                    city, region, postal_code, country)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID().toString(), profileId.toString(), "   ", "1 Market Street",
                "Springfield", null, null, "US"))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbc.update("""
                insert into customer_address (id, customer_profile_id, recipient, address_line,
                    city, region, postal_code, country)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID().toString(), UUID.randomUUID().toString(), "Casey", "1 Market Street",
                "Springfield", null, null, "US"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
