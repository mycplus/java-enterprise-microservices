package com.mycplus.platform.inventory.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
class InventoryConfiguration {

    /** Audit times are written in UTC. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
