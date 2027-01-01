package com.mycplus.platform.product.config;

import com.mycplus.platform.product.support.PermissiveSecurityTestConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

/**
 * Gives controller slices the same Jackson string-coercion rules as the full application.
 */
@TestConfiguration(proxyBeanMethods = false)
@Import({JacksonConfiguration.class, PermissiveSecurityTestConfiguration.class})
public class WebSliceTestConfiguration {
}
