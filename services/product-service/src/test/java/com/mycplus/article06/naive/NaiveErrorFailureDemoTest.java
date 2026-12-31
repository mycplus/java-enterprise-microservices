package com.mycplus.article06.naive;

import com.mycplus.platform.product.CatalogFixtures;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("failure-demo")
@ActiveProfiles("test")
@SpringBootTest(
        classes = NaiveErrorApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class NaiveErrorFailureDemoTest {

    private final HttpClient client = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    @Test
    void jsonClientsGetBootDefaultErrorsWithoutTheContractFields() throws Exception {
        HttpResponse<String> validation = send(jsonPost(invalidProduct()));
        assertThat(validation.statusCode()).isEqualTo(400);
        assertThat(validation.headers().firstValue("Content-Type"))
                .hasValueSatisfying(value -> assertThat(value).startsWith("application/json"));
        assertThat(validation.headers().firstValue("X-Correlation-ID")).isEmpty();
        assertThat(validation.body())
                .contains("\"status\":400")
                .contains("\"error\":\"Bad Request\"")
                .contains("\"path\":\"/api/v1/naive/products\"")
                .doesNotContain("\"type\"")
                .doesNotContain("\"code\"")
                .doesNotContain("\"correlationId\"")
                .doesNotContain("\"errors\"")
                .doesNotContain("\"detail\"")
                .doesNotContain("must not be blank");

        HttpResponse<String> missing = send(jsonGet(
                "/api/v1/naive/products/" + UUID.randomUUID()));
        assertThat(missing.statusCode()).isEqualTo(404);
        assertThat(missing.headers().firstValue("Content-Type"))
                .hasValueSatisfying(value -> assertThat(value).startsWith("application/json"));
        assertThat(missing.body())
                .contains("\"status\":404")
                .contains("\"error\":\"Not Found\"")
                .doesNotContain("\"type\"")
                .doesNotContain("\"code\"")
                .doesNotContain("\"correlationId\"");

        HttpResponse<String> unknownRoute = send(jsonGet("/api/v1/naive/nope"));
        assertThat(unknownRoute.statusCode()).isEqualTo(404);
        assertThat(unknownRoute.headers().firstValue("Content-Type"))
                .hasValueSatisfying(value -> assertThat(value).startsWith("application/json"));
        assertThat(unknownRoute.body())
                .contains("\"error\":\"Not Found\"")
                .doesNotContain("\"type\"")
                .doesNotContain("\"code\"");
    }

    @Test
    void aBrowserAcceptHeaderGivesHtmlInsteadOfAProblemDetailsBody() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + port + "/api/v1/naive/products"))
                .header("Content-Type", "application/json")
                .header("Accept", "text/html")
                .POST(HttpRequest.BodyPublishers.ofString(invalidProduct(), StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.headers().firstValue("Content-Type"))
                .hasValueSatisfying(value -> assertThat(value).startsWith("text/html"));
        assertThat(response.headers().firstValue("X-Correlation-ID")).isEmpty();
        assertThat(response.body())
                .contains("Whitelabel Error Page")
                .doesNotContain("\"status\":400")
                .doesNotContain("\"code\"")
                .doesNotContain("application/problem+json");
    }

    private HttpRequest jsonPost(String body) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/naive/products"))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
    }

    private HttpRequest jsonGet(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Accept", "application/json")
                .GET()
                .build();
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static String invalidProduct() {
        return """
                {"sku":"bad sku value","name":"x","price":"abc","categoryId":"%s"}
                """.formatted(CatalogFixtures.DESKS);
    }
}
