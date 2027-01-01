package com.mycplus.platform.user.persistence;

import com.mycplus.platform.user.support.SecurityTestConfiguration;
import com.mycplus.platform.user.support.TestJwtTokens;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mariadb.MariaDBContainer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Real HTTP requests against the MariaDB adapter. Two first PUTs use the same subject at the same
 * moment; the database upsert must let both finish with 200 and leave one row.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("it")
@Import(SecurityTestConfiguration.class)
@Testcontainers(disabledWithoutDocker = false)
class UserProfileUpsertIT {

    @Container
    static final MariaDBContainer DATABASE = new MariaDBContainer("mariadb:12.3.4")
            .withDatabaseName("user_db")
            .withUsername("user_app")
            .withPassword("test-user-password")
            .withStartupTimeout(Duration.ofMinutes(3));

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
    }

    private final HttpClient client = HttpClient.newHttpClient();

    @Autowired
    private JdbcTemplate jdbc;

    @Value("${local.server.port}")
    private int port;

    @Test
    void getNeverCreatesAProfile() throws Exception {
        String subject = UUID.randomUUID().toString();
        String token = TestJwtTokens.token(subject, List.of("CUSTOMER"));
        HttpResponse<String> response = send("GET", token, null);
        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).contains("PROFILE_NOT_FOUND");
        Integer rows = jdbc.queryForObject(
                "select count(*) from customer_profile where keycloak_subject = ?", Integer.class, subject);
        assertThat(rows).isZero();
    }

    @Test
    void concurrentFirstPutsBothSucceedAndLeaveOneRow() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < 5; round++) {
                String subject = UUID.randomUUID().toString();
                String token = TestJwtTokens.token(subject, List.of("CUSTOMER"));
                String emailA = "first-" + round + "-" + subject.substring(0, 8) + "@example.test";
                String emailB = "second-" + round + "-" + subject.substring(0, 8) + "@example.test";
                CyclicBarrier start = new CyclicBarrier(2);

                Future<HttpResponse<String>> first = pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return send("PUT", token, "{\"email\":\"" + emailA + "\"}");
                });
                Future<HttpResponse<String>> second = pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return send("PUT", token, "{\"email\":\"" + emailB + "\"}");
                });
                HttpResponse<String> firstResponse = first.get(30, TimeUnit.SECONDS);
                HttpResponse<String> secondResponse = second.get(30, TimeUnit.SECONDS);

                assertThat(firstResponse.statusCode()).as(firstResponse.body()).isEqualTo(200);
                assertThat(secondResponse.statusCode()).as(secondResponse.body()).isEqualTo(200);
                Integer rows = jdbc.queryForObject(
                        "select count(*) from customer_profile where keycloak_subject = ?",
                        Integer.class, subject);
                assertThat(rows).as("profile rows for round " + round).isEqualTo(1);
                String storedEmail = jdbc.queryForObject(
                        "select email from customer_profile where keycloak_subject = ?",
                        String.class, subject);
                assertThat(storedEmail).isIn(emailA, emailB);
            }
        }
        finally {
            pool.shutdownNow();
        }
    }

    private HttpResponse<String> send(String method, String token, String body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/users/me"))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/json");
        if (body != null) {
            builder.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        }
        else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}
