package com.mycplus.platform.product.config;

import com.mycplus.platform.product.application.CatalogAdminService;
import com.mycplus.platform.product.application.CatalogQueryService;
import com.mycplus.platform.product.application.CatalogRepository;
import com.mycplus.platform.product.infrastructure.InMemoryCatalogRepository;
import com.mycplus.platform.product.infrastructure.SampleCatalog;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.util.List;

/**
 * Wires the framework-free catalog services around the active repository.
 */
@Configuration(proxyBeanMethods = false)
class CatalogConfiguration {

    @Bean
    @Profile("local")
    CatalogRepository localCatalogRepository() {
        return SampleCatalog.repository();
    }

    @Bean
    @Profile("!local & !test")
    CatalogRepository catalogRepository() {
        return new InMemoryCatalogRepository(SampleCatalog.categories(), List.of());
    }

    @Bean
    CatalogQueryService catalogQueryService(CatalogRepository repository) {
        return new CatalogQueryService(repository);
    }

    @Bean
    CatalogAdminService catalogAdminService(CatalogRepository repository) {
        return new CatalogAdminService(repository);
    }
}
