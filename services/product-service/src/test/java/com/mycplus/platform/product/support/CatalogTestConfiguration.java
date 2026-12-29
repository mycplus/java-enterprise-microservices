package com.mycplus.platform.product.support;

import com.mycplus.platform.product.application.CatalogRepository;
import com.mycplus.platform.product.infrastructure.InMemoryCatalogRepository;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
public class CatalogTestConfiguration {

    @Bean
    @Primary
    MutableClock testClock() {
        return new MutableClock(MutableClock.T0);
    }

    @Bean
    TestCatalog testCatalog() {
        return TestCatalog.standard();
    }

    @Bean
    CatalogRepository testCatalogRepository(TestCatalog catalog) {
        return new InMemoryCatalogRepository(catalog.categories(), catalog.products());
    }
}
