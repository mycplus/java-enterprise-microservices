package com.mycplus.platform.product.config;

import com.mycplus.platform.product.application.CatalogAdminService;
import com.mycplus.platform.product.application.CatalogQueryService;
import com.mycplus.platform.product.application.CatalogRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Wires the framework-free catalog services around the active repository.
 */
@Configuration(proxyBeanMethods = false)
class CatalogConfiguration {

    @Bean
    Clock catalogClock() {
        return Clock.systemUTC();
    }

    @Bean
    CatalogQueryService catalogQueryService(CatalogRepository repository) {
        return new CatalogQueryService(repository);
    }

    @Bean
    CatalogAdminService catalogAdminService(CatalogRepository repository, Clock clock) {
        return new CatalogAdminService(repository, clock);
    }
}
