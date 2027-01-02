package com.mycplus.platform.inventory.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration(proxyBeanMethods = false)
public class InventoryTestConfiguration {

    @Bean
    InMemoryInventoryRepository inMemoryInventoryRepository() {
        return new InMemoryInventoryRepository();
    }
}
