package com.mycplus.platform.user.security;

import com.jayway.jsonpath.JsonPath;
import com.mycplus.platform.user.support.UserTestConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * One real Keycloak container. It imports the checked-in realm with test-only passwords, creates
 * a test client inside the test (direct grants for test speed), and proves that a real customer
 * token reads its own profile while an admin-only token is forbidden there.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(UserTestConfiguration.class)
class RealKeycloakAuthenticationIT {

    private static final String ADMIN_USER = "admin";
    private static final String ADMIN_PASSWORD = "test-bootstrap-password";
    private static final String CUSTOMER_PASSWORD = "test-customer-password";
    private static final String DEMO_ADMIN_PASSWORD = "test-demo-admin-password";

    private static final Path REALM_FILE = realmFile();

    static final GenericContainer<?> KEYCLOAK = new GenericContainer<>("quay.io/keycloak/keycloak:26.8.4")
            .withExposedPorts(8080, 9000)
            .withEnv("KC_BOOTSTRAP_ADMIN_USERNAME", ADMIN_USER)
            .withEnv("KC_BOOTSTRAP_ADMIN_PASSWORD", ADMIN_PASSWORD)
            .withEnv("KC_HEALTH_ENABLED", "true")
            .withEnv("KC_METRICS_ENABLED", "true")
            .withEnv("DEMO_CUSTOMER_PASSWORD", CUSTOMER_PASSWORD)
            .withEnv("DEMO_ADMIN_PASSWORD", DEMO_ADMIN_PASSWORD)
            .withCopyToContainer(
                    Transferable.of(realmJson()),
                    "/opt/keycloak/data/import/mycplus-realm.json")
            .withCommand("start-dev", "--import-realm")
            .waitingFor(Wait.forHttp("/health/ready")
                    .forPort(9000)
                    .withStartupTimeout(Duration.ofMinutes(4)));

    static {
        KEYCLOAK.start();
    }

    @AfterAll
    static void stopKeycloak() {
        KEYCLOAK.stop();
    }

    @DynamicPropertySource
    static void keycloakProperties(DynamicPropertyRegistry registry) {
        String base = baseUrl();
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> base + "/realms/mycplus");
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri",
                () -> base + "/realms/mycplus/protocol/openid-connect/certs");
    }

    private final HttpClient client = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int applicationPort;

    @Test
    @SuppressWarnings("unchecked")
    void customerSignsInWithARealTokenAndAdminIsForbiddenOnMe() throws Exception {
        String adminToken = adminToken();

        HttpResponse<String> swaggerDirect = tokenRequest(
                "mycplus-swagger", "customer", CUSTOMER_PASSWORD);
        assertThat(swaggerDirect.statusCode()).isEqualTo(400);
        assertThat(swaggerDirect.body()).contains("unauthorized_client", "direct access grants");

        HttpResponse<String> clientRepresentation = get(
                baseUrl() + "/admin/realms/mycplus/clients?clientId=mycplus-swagger", adminToken);
        assertThat(clientRepresentation.statusCode()).isEqualTo(200);
        List<Map<String, Object>> clients = JsonPath.read(clientRepresentation.body(), "$");
        Map<String, Object> swaggerClient = clients.getFirst();
        assertThat(swaggerClient.get("publicClient")).isEqualTo(true);
        assertThat(swaggerClient.get("directAccessGrantsEnabled")).isEqualTo(false);
        // Keycloak stores the redirect URIs as a set and returns them in its own order.
        assertThat((List<String>) swaggerClient.get("redirectUris")).containsExactlyInAnyOrder(
                "http://localhost:8080/swagger-ui/oauth2-redirect.html",
                "http://localhost:8081/swagger-ui/oauth2-redirect.html",
                "http://localhost:8082/swagger-ui/oauth2-redirect.html");
        assertThat(((Map<String, Object>) swaggerClient.get("attributes"))
                .get("pkce.code.challenge.method")).isEqualTo("S256");

        assertThat(createTestClient(adminToken).statusCode()).isEqualTo(201);

        HttpResponse<String> customerTokenResponse =
                tokenRequest("mycplus-test", "customer", CUSTOMER_PASSWORD);
        assertThat(customerTokenResponse.statusCode()).as(customerTokenResponse.body()).isEqualTo(200);
        String customerToken = JsonPath.read(customerTokenResponse.body(), "$.access_token");
        assertTokenClaims(customerToken, "CUSTOMER");

        HttpResponse<String> adminTokenResponse =
                tokenRequest("mycplus-test", "admin", DEMO_ADMIN_PASSWORD);
        assertThat(adminTokenResponse.statusCode()).as(adminTokenResponse.body()).isEqualTo(200);
        String adminUserToken = JsonPath.read(adminTokenResponse.body(), "$.access_token");
        assertTokenClaims(adminUserToken, "ADMIN");

        String email = "real-keycloak-" + System.nanoTime() + "@example.test";
        HttpResponse<String> saved = send("PUT", "/api/v1/users/me", customerToken,
                "{\"email\":\"" + email + "\"}");
        assertThat(saved.statusCode()).as(saved.body()).isEqualTo(200);
        assertThat((String) JsonPath.read(saved.body(), "$.email")).isEqualTo(email);

        HttpResponse<String> read = send("GET", "/api/v1/users/me", customerToken, null);
        assertThat(read.statusCode()).as(read.body()).isEqualTo(200);
        assertThat((String) JsonPath.read(read.body(), "$.email")).isEqualTo(email);
        Object defaultAddressId = JsonPath.read(read.body(), "$.defaultAddressId");
        assertThat(defaultAddressId).isNull();

        HttpResponse<String> adminOnMe = send("GET", "/api/v1/users/me", adminUserToken, null);
        assertThat(adminOnMe.statusCode()).as(adminOnMe.body()).isEqualTo(403);
        assertThat((String) JsonPath.read(adminOnMe.body(), "$.code")).isEqualTo("ACCESS_DENIED");

        HttpResponse<String> anonymous = send("GET", "/api/v1/users/me", null, null);
        assertThat(anonymous.statusCode()).isEqualTo(401);
        assertThat(anonymous.headers().firstValue("WWW-Authenticate")).hasValue("Bearer realm=\"mycplus\"");
    }

    private HttpResponse<String> createTestClient(String adminToken) throws Exception {
        String json = """
                {
                  "clientId": "mycplus-test",
                  "enabled": true,
                  "protocol": "openid-connect",
                  "publicClient": true,
                  "standardFlowEnabled": false,
                  "directAccessGrantsEnabled": true,
                  "serviceAccountsEnabled": false,
                  "protocolMappers": [
                    {
                      "name": "mycplus-api audience",
                      "protocol": "openid-connect",
                      "protocolMapper": "oidc-audience-mapper",
                      "consentRequired": false,
                      "config": {
                        "included.custom.audience": "mycplus-api",
                        "access.token.claim": "true",
                        "id.token.claim": "false"
                      }
                    }
                  ]
                }
                """;
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + "/admin/realms/mycplus/clients"))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + adminToken)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private String adminToken() throws Exception {
        HttpResponse<String> response = formPost(
                baseUrl() + "/realms/master/protocol/openid-connect/token",
                Map.of(
                        "grant_type", "password",
                        "client_id", "admin-cli",
                        "username", ADMIN_USER,
                        "password", ADMIN_PASSWORD));
        assertThat(response.statusCode()).as("admin-cli token").isEqualTo(200);
        return JsonPath.read(response.body(), "$.access_token");
    }

    private HttpResponse<String> tokenRequest(String clientId, String username, String password)
            throws Exception {
        return formPost(
                baseUrl() + "/realms/mycplus/protocol/openid-connect/token",
                Map.of(
                        "grant_type", "password",
                        "client_id", clientId,
                        "username", username,
                        "password", password));
    }

    private HttpResponse<String> formPost(String url, Map<String, String> fields) throws Exception {
        Map<String, String> ordered = new LinkedHashMap<>(fields);
        String body = ordered.entrySet().stream()
                .map(entry -> encode(entry.getKey()) + "=" + encode(entry.getValue()))
                .collect(Collectors.joining("&"));
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> get(String url, String token) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> send(String method, String path, String token, String body)
            throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + applicationPort + path))
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json");
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        }
        else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    @SuppressWarnings("unchecked")
    private static void assertTokenClaims(String token, String role) {
        String payload = token.split("\\.")[1];
        String json = new String(Base64.getUrlDecoder().decode(payload), StandardCharsets.UTF_8);
        assertThat((String) JsonPath.read(json, "$.iss")).isEqualTo(baseUrl() + "/realms/mycplus");
        Object audience = JsonPath.read(json, "$.aud");
        if (audience instanceof List<?> values) {
            assertThat(values.stream().map(String::valueOf).toList()).contains("mycplus-api");
        }
        else {
            assertThat(audience).isEqualTo("mycplus-api");
        }
        assertThat((List<String>) JsonPath.read(json, "$.realm_access.roles")).contains(role);
    }

    private static String baseUrl() {
        return "http://localhost:" + KEYCLOAK.getMappedPort(8080);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static Path realmFile() {
        Path current = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (current != null) {
            Path candidate = current.resolve("infra/keycloak/mycplus-realm.json");
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("infra/keycloak/mycplus-realm.json was not found above "
                + System.getProperty("user.dir"));
    }

    private static String realmJson() {
        try {
            return Files.readString(REALM_FILE, StandardCharsets.UTF_8);
        }
        catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
