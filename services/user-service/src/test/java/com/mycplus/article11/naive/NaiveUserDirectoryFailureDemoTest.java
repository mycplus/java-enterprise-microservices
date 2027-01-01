package com.mycplus.article11.naive;

import com.jayway.jsonpath.JsonPath;
import com.mycplus.platform.user.UserServiceApplication;
import com.mycplus.platform.user.support.SecurityTestConfiguration;
import com.mycplus.platform.user.support.TestJwtTokens;
import com.mycplus.platform.user.support.UserTestConfiguration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The naive directory accepts a path id and requires only an authenticated caller. Customer A's
 * valid token reads customer B's profile. The production API has no user id in its path, derives
 * the profile from the token subject, and scopes address reads by that profile.
 */
@Tag("failure-demo")
@SpringBootTest(
        classes = UserServiceApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import({
        UserTestConfiguration.class,
        SecurityTestConfiguration.class,
        NaiveUserDirectoryController.class,
        NaiveUserDirectoryFailureDemoTest.NaiveSecurityConfiguration.class
})
class NaiveUserDirectoryFailureDemoTest {

    @Value("${local.server.port}")
    private int port;

    @Test
    void customerAReadsCustomerBProfileWithAValidToken() throws Exception {
        String tokenA = TestJwtTokens.token("customer-a-subject", List.of("CUSTOMER"));
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port + "/users/" + NaiveUserDirectoryController.CUSTOMER_B))
                .header("Authorization", "Bearer " + tokenA)
                .GET()
                .build();
        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        assertThat((String) JsonPath.read(response.body(), "$.email"))
                .isEqualTo("customer-b@example.test");
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class NaiveSecurityConfiguration {

        @Bean
        @Order(Ordered.HIGHEST_PRECEDENCE)
        SecurityFilterChain naiveDirectory(HttpSecurity http) throws Exception {
            return http
                    .securityMatcher("/users/**")
                    .csrf(AbstractHttpConfigurer::disable)
                    .authorizeHttpRequests(authorize -> authorize.anyRequest().authenticated())
                    .oauth2ResourceServer(resourceServer -> resourceServer.jwt(Customizer.withDefaults()))
                    .build();
        }
    }
}
