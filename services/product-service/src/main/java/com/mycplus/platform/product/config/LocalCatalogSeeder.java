package com.mycplus.platform.product.config;

import com.mycplus.platform.product.application.CatalogRepository;
import com.mycplus.platform.product.infrastructure.SampleCatalog;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * Adds the twelve sample products once when the local profile starts against an empty product table.
 */
@Component
@Profile("local & !test")
class LocalCatalogSeeder implements ApplicationRunner {

    private final CatalogRepository repository;
    private final Clock clock;

    LocalCatalogSeeder(CatalogRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!repository.findAllProducts().isEmpty()) {
            return;
        }
        for (var product : SampleCatalog.products(clock.instant())) {
            repository.saveProduct(product);
        }
    }
}
