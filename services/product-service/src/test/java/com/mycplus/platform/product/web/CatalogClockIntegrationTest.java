package com.mycplus.platform.product.web;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.application.CatalogAdminService;
import com.mycplus.platform.product.application.CatalogRepository;
import com.mycplus.platform.product.domain.Product;
import com.mycplus.platform.product.support.CatalogTestConfiguration;
import com.mycplus.platform.product.support.MutableClock;
import com.mycplus.platform.product.support.ProductDetailsBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks that the assembled application takes its time from the injected clock. The test clock
 * replaces the system clock here.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(CatalogTestConfiguration.class)
class CatalogClockIntegrationTest {

    @Autowired
    private CatalogAdminService adminService;

    @Autowired
    private CatalogRepository repository;

    @Autowired
    private MutableClock clock;

    @BeforeEach
    void resetClock() {
        clock.set(MutableClock.T0);
    }

    @Test
    void createStampsBothInstantsFromTheInjectedClock() {
        Product created = adminService.create(ProductDetailsBuilder.aProductDetails()
                .withSku(uniqueSku("DSK-CLOCK-"))
                .withName("Clock Desk")
                .build()).product();

        assertThat(created.createdAt()).isEqualTo(MutableClock.T0);
        assertThat(created.updatedAt()).isEqualTo(MutableClock.T0);
        assertThat(repository.findProductById(created.id())).get()
                .extracting(Product::createdAt, Product::updatedAt)
                .containsExactly(MutableClock.T0, MutableClock.T0);
    }

    @Test
    void publishAndUpdateKeepCreationTimeAndAdvanceUpdateTime() {
        Product created = adminService.create(ProductDetailsBuilder.aProductDetails()
                .withSku(uniqueSku("DSK-CLOCK-"))
                .withName("Clock Lifecycle Desk")
                .build()).product();
        clock.set(MutableClock.T1);

        Product published = adminService.publish(created.id()).product();
        assertThat(published.createdAt()).isEqualTo(MutableClock.T0);
        assertThat(published.updatedAt()).isEqualTo(MutableClock.T1);

        clock.set(MutableClock.T2);
        Product updated = adminService.update(published.id(), ProductDetailsBuilder.aProductDetails()
                .withSku(uniqueSku("DSK-CLOCK-"))
                .withName("Clock Updated Desk")
                .withPrice("250.00")
                .withCategoryId(CatalogFixtures.STANDING_DESKS)
                .build()).product();
        assertThat(updated.createdAt()).isEqualTo(MutableClock.T0);
        assertThat(updated.updatedAt()).isEqualTo(MutableClock.T2);
        assertThat(repository.findProductById(created.id())).get()
                .extracting(Product::createdAt, Product::updatedAt)
                .containsExactly(MutableClock.T0, MutableClock.T2);
    }

    private static String uniqueSku(String prefix) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8)
                .toUpperCase(Locale.ROOT);
        return prefix + suffix;
    }
}
