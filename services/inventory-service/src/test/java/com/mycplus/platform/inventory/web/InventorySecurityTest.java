package com.mycplus.platform.inventory.web;

import com.jayway.jsonpath.JsonPath;
import com.mycplus.platform.inventory.support.InMemoryInventoryRepository;
import com.mycplus.platform.inventory.support.InventoryTestConfiguration;
import com.mycplus.platform.inventory.support.SecurityTestConfiguration;
import com.mycplus.platform.inventory.support.TestJwtTokens;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({InventoryTestConfiguration.class, SecurityTestConfiguration.class})
class InventorySecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InMemoryInventoryRepository repository;

    private static String adminItemPath() {
        return "/api/v1/admin/inventory/" + UUID.randomUUID();
    }

    private static String stockBody(UUID productId, int onHand) {
        return "{\"productId\":\"" + productId + "\",\"onHand\":" + onHand + ",\"reason\":\"Security check\"}";
    }

    @Test
    void publicAvailabilityAndHealthNeedNoToken() throws Exception {
        UUID productId = UUID.randomUUID();
        repository.createItem(productId, 1, "Security check", java.time.Instant.now());
        mockMvc.perform(get("/api/v1/inventory/{productId}/availability", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));
        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk());
    }

    @Test
    void adminInventoryWithoutATokenIsAProblemDetails401() throws Exception {
        String path = adminItemPath();
        MvcResult result = mockMvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string("WWW-Authenticate", "Bearer realm=\"mycplus\""))
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.type").value("urn:mycplus:problem:unauthenticated"))
                .andExpect(jsonPath("$.title").value("Authentication required"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("A valid bearer token is required."))
                .andExpect(jsonPath("$.instance").value(path))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty())
                .andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(body).doesNotContain("Bearer ", "access_token", "eyJ");
        assertThat(result.getResponse().getHeader("X-Correlation-ID"))
                .isEqualTo(JsonPath.read(body, "$.correlationId"));
    }

    @Test
    void customerTokenGets403OnAdminRoutes() throws Exception {
        String path = adminItemPath();
        mockMvc.perform(get(path)
                        .header("Authorization", "Bearer " + TestJwtTokens.customerToken()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().doesNotExist("WWW-Authenticate"))
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.type").value("urn:mycplus:problem:access-denied"))
                .andExpect(jsonPath("$.title").value("Access denied"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").value("You do not have permission to perform this operation."))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.instance").value(path))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());

        mockMvc.perform(post("/api/v1/admin/inventory")
                        .header("Authorization", "Bearer " + TestJwtTokens.customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(stockBody(UUID.randomUUID(), 1)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void adminTokenCanReadAndWriteStock() throws Exception {
        UUID productId = UUID.randomUUID();
        mockMvc.perform(post("/api/v1/admin/inventory")
                        .header("Authorization", "Bearer " + TestJwtTokens.adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(stockBody(productId, 4)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.onHand").value(4));

        mockMvc.perform(get("/api/v1/admin/inventory/{productId}", productId)
                        .header("Authorization", "Bearer " + TestJwtTokens.adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onHand").value(4));

        mockMvc.perform(get("/api/v1/admin/inventory/low-stock")
                        .header("Authorization", "Bearer " + TestJwtTokens.adminToken()))
                .andExpect(status().isOk());
    }

    @Test
    void bothRolesCanUseAdminAndPublicRoutes() throws Exception {
        mockMvc.perform(get(adminItemPath())
                        .header("Authorization", "Bearer " + TestJwtTokens.bothRolesToken()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INVENTORY_ITEM_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/inventory/{productId}/availability", UUID.randomUUID())
                        .header("Authorization", "Bearer " + TestJwtTokens.bothRolesToken()))
                .andExpect(status().isOk());
    }

    @Test
    void aTokenWithoutRolesStillReadsPublicAvailability() throws Exception {
        String noRoles = TestJwtTokens.sign(TestJwtTokens.baseClaims().build());
        mockMvc.perform(get("/api/v1/inventory/{productId}/availability", UUID.randomUUID())
                        .header("Authorization", "Bearer " + noRoles))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));
        mockMvc.perform(get(adminItemPath())
                        .header("Authorization", "Bearer " + noRoles))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidTokens")
    void invalidTokensAreRejectedWith401(String name, String token) throws Exception {
        mockMvc.perform(get(adminItemPath())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string("WWW-Authenticate",
                        "Bearer realm=\"mycplus\", error=\"invalid_token\""))
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.type").value("urn:mycplus:problem:unauthenticated"))
                .andExpect(jsonPath("$.status").value(401));
    }

    static Stream<Arguments> invalidTokens() {
        return Stream.of(
                Arguments.of("malformed", "not-a-jwt"),
                Arguments.of("wrong issuer", TestJwtTokens.wrongIssuerToken()),
                Arguments.of("wrong audience", TestJwtTokens.wrongAudienceToken()),
                Arguments.of("wrong key", TestJwtTokens.wrongKeyToken()),
                Arguments.of("alg none", TestJwtTokens.algNoneToken()),
                Arguments.of("expired more than 60 seconds ago", TestJwtTokens.expiredToken()));
    }

    @Test
    void expiredTokenOnPublicAvailabilityIsStill401() throws Exception {
        mockMvc.perform(get("/api/v1/inventory/{productId}/availability", UUID.randomUUID())
                        .header("Authorization", "Bearer " + TestJwtTokens.expiredToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string("WWW-Authenticate",
                        "Bearer realm=\"mycplus\", error=\"invalid_token\""))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/inventory/{productId}/availability", UUID.randomUUID()))
                .andExpect(status().isOk());
    }

    @Test
    void writeWithoutATokenIs401AndStartsNoSession() throws Exception {
        for (String path : List.of("/api/v1/admin/inventory", "/api/v1/nope")) {
            mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                    .andExpect(result -> assertThat(result.getRequest().getSession(false)).isNull());
        }
        mockMvc.perform(post("/outside-the-api"))
                .andExpect(status().isForbidden())
                .andExpect(result -> assertThat(result.getRequest().getSession(false)).isNull());
    }

    @Test
    void forgedIdentityHeadersChangeNothing() throws Exception {
        String path = adminItemPath();
        mockMvc.perform(get(path)
                        .header("X-User-Id", "admin-user")
                        .header("X-Roles", "ADMIN"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(path)
                        .header("Authorization", "Bearer " + TestJwtTokens.customerToken())
                        .header("X-User-Id", "admin-user")
                        .header("X-Roles", "ADMIN"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(get(path)
                        .header("Authorization", "Bearer " + TestJwtTokens.adminToken())
                        .header("X-User-Id", TestJwtTokens.SUBJECT)
                        .header("X-Roles", "CUSTOMER"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INVENTORY_ITEM_NOT_FOUND"));
    }

    @Test
    void missingRoleClaimAndMalformedRealmAccessAre403Not500() throws Exception {
        String malformed = TestJwtTokens.sign(
                TestJwtTokens.baseClaims().claim("realm_access", "ADMIN").build());
        String unknownRole = TestJwtTokens.sign(
                TestJwtTokens.baseClaims().claim("realm_access", Map.of("roles", List.of("SUPERUSER"))).build());
        for (String token : List.of(malformed, unknownRole)) {
            mockMvc.perform(get(adminItemPath())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    @Test
    void unknownPathsAndUnexposedActuatorAreDeniedByDefault() throws Exception {
        mockMvc.perform(get("/api/v1/nope"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/nope")
                        .header("Authorization", "Bearer " + TestJwtTokens.customerToken()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(get("/api/v1/nope")
                        .header("Authorization", "Bearer " + TestJwtTokens.adminToken()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(get("/actuator/env"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void roleClaimOnTheTokenIsTheOnlyRoleSource() throws Exception {
        String forged = TestJwtTokens.sign(TestJwtTokens.baseClaims()
                .claim("realm_access", Map.of("roles", List.of("CUSTOMER")))
                .claim("roles", List.of("ADMIN"))
                .claim("scope", "openid ADMIN")
                .build());
        mockMvc.perform(get(adminItemPath())
                        .header("Authorization", "Bearer " + forged))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminPathsWithMissingRoleClaimButNoTokenStay401() throws Exception {
        mockMvc.perform(get("/api/v1/admin/inventory"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }
}
