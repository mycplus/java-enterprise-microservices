package com.mycplus.platform.product.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;

/**
 * Lets the existing MVC and error-contract tests keep testing their own subject without creating
 * a second filter chain that would make the production chain unreachable. The dedicated security
 * tests do not import this configuration; they use the production rules.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PermissiveSecurityTestConfiguration {

    @Bean
    WebSecurityCustomizer ignoreSecurityForBehaviourTests() {
        return web -> web.ignoring().requestMatchers("/**");
    }
}
