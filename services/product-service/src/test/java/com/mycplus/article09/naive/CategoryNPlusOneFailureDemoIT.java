package com.mycplus.article09.naive;

import com.mycplus.platform.product.infrastructure.persistence.ProductEntity;
import com.mycplus.platform.product.infrastructure.persistence.ProductJpaRepository;
import com.mycplus.platform.product.support.QueryCatalogFixture;
import com.mycplus.platform.product.ProductServiceApplication;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mariadb.MariaDBContainer;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Shows the N+1 query problem with a real page of products.
 *
 * <p>Each product belongs to a different category. Hibernate loads a lazy category once per
 * persistence context, so a page of distinct categories issues one extra query per row. The
 * fixed adapter fetches the category in the page query; see CatalogPersistenceIT.
 */
@Tag("failure-demo")
@SpringBootTest(
        classes = ProductServiceApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("it")
@Testcontainers(disabledWithoutDocker = false)
class CategoryNPlusOneFailureDemoIT {

    @Container
    static final MariaDBContainer DATABASE = new MariaDBContainer("mariadb:12.3.4")
            .withDatabaseName("product_db")
            .withUsername("product_app")
            .withPassword("test-app-password")
            .withStartupTimeout(Duration.ofMinutes(3));

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ProductJpaRepository products;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void freshFixture() {
        QueryCatalogFixture.clean(jdbc);
        QueryCatalogFixture.insert(jdbc);
        statistics().clear();
    }

    @Test
    void lazyCategoryLoadsGrowWithThePageSize() {
        int small = naiveQueryCount(1, 2);
        int large = naiveQueryCount(1, 4);

        System.out.println("N_PLUS_ONE size=2 statements=" + small);
        System.out.println("N_PLUS_ONE size=4 statements=" + large);
        assertThat(small).isEqualTo(4);
        assertThat(large).isEqualTo(6);
    }

    private int naiveQueryCount(int page, int size) {
        statistics().clear();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> {
            Page<ProductEntity> result = products.findAll(PageRequest.of(
                    page,
                    size,
                    Sort.by("name").ascending().and(Sort.by("id").ascending())));
            for (ProductEntity product : result.getContent()) {
                assertThat(product.getCategory().getName()).isNotBlank();
            }
        });
        return (int) statistics().getPrepareStatementCount();
    }

    private Statistics statistics() {
        return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }
}
