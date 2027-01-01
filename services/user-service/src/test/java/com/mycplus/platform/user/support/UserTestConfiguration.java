package com.mycplus.platform.user.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration(proxyBeanMethods = false)
public class UserTestConfiguration {

    @Bean
    InMemoryUserRepository inMemoryUserRepository() {
        return new InMemoryUserRepository();
    }
}
