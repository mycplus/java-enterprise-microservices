package com.mycplus.article06.naive;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Test-only slice of the application before Article 06: no global handler and no correlation
 * filter. It uses the real {@code ProductRequest} validation and a real Tomcat port, so Spring
 * Boot's default error response is the thing under test.
 */
@SpringBootApplication
public class NaiveErrorApplication {
}
