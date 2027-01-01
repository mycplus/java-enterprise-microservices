package com.mycplus.article06.naive;

import com.mycplus.platform.product.support.PermissiveSecurityTestConfiguration;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/**
 * Test-only slice of the application before Article 06: no global handler and no correlation
 * filter. It uses the real {@code ProductRequest} validation and a real Tomcat port, so Spring
 * Boot's default error response is the thing under test.
 */
@SpringBootApplication
@Import(PermissiveSecurityTestConfiguration.class)
public class NaiveErrorApplication {
}
