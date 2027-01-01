package com.mycplus.platform.product.web;

import com.jayway.jsonpath.JsonPath;
import com.mycplus.platform.product.support.CatalogTestConfiguration;
import com.mycplus.platform.product.support.SecurityTestConfiguration;
import com.mycplus.platform.product.support.TestCatalog;
import com.mycplus.platform.product.support.TestJwtTokens;
import jakarta.servlet.http.Cookie;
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
@Import({CatalogTestConfiguration.class, SecurityTestConfiguration.class})
class ProductSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestCatalog catalog;

    private String adminProductPath() {
        return "/api/v1/admin/products/" + catalog.cornerDesk().id();
    }

    private String publicProductPath() {
        return "/api/v1/products/" + catalog.cornerDesk().id();
    }

    @Test
    void publicCatalogAndHealthNeedNoToken() throws Exception {
        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk());
        mockMvc.perform(get(publicProductPath()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk());
    }

    @Test
    void adminProductWithoutATokenIsAProblemDetails401() throws Exception {
        MvcResult result = mockMvc.perform(get(adminProductPath()))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string("WWW-Authenticate", "Bearer realm=\"mycplus\""))
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.type").value("urn:mycplus:problem:unauthenticated"))
                .andExpect(jsonPath("$.title").value("Authentication required"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("A valid bearer token is required."))
                .andExpect(jsonPath("$.instance").value(adminProductPath()))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty())
                .andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(body).doesNotContain("Bearer ", "access_token", "eyJ");
        assertThat(result.getResponse().getHeader("X-Correlation-ID"))
                .isEqualTo(JsonPath.read(body, "$.correlationId"));
    }

    @Test
    void customerTokenGets403OnAdminRoute() throws Exception {
        mockMvc.perform(get(adminProductPath())
                        .header("Authorization", "Bearer " + TestJwtTokens.customerToken()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().doesNotExist("WWW-Authenticate"))
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.type").value("urn:mycplus:problem:access-denied"))
                .andExpect(jsonPath("$.title").value("Access denied"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.instance").value(adminProductPath()))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());
    }

    @Test
    void adminTokenCanReadAndWriteAdminProducts() throws Exception {
        mockMvc.perform(get(adminProductPath())
                        .header("Authorization", "Bearer " + TestJwtTokens.adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(catalog.cornerDesk().id().toString()));

        mockMvc.perform(post("/api/v1/admin/products")
                        .header("Authorization", "Bearer " + TestJwtTokens.adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sku":"DSK-SEC-ADMIN","name":"Secure Admin Desk",
                                 "price":"699.00","categoryId":"00000000-0000-0000-0000-000000000001"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("DSK-SEC-ADMIN"))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void bothRolesCanUseTheAdminRoute() throws Exception {
        mockMvc.perform(get(adminProductPath())
                        .header("Authorization", "Bearer " + TestJwtTokens.bothRolesToken()))
                .andExpect(status().isOk());
    }

    @Test
    void aSessionCookieWithoutABearerTokenIsRejectedByCsrfButBearerCallsStillWork() throws Exception {
        mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sku":"DSK-CSRF-01","name":"CSRF Desk",
                                 "price":"100.00","categoryId":"00000000-0000-0000-0000-000000000001"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        mockMvc.perform(post("/api/v1/admin/products")
                        .cookie(new Cookie("JSESSIONID", "test-session"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sku":"DSK-CSRF-01","name":"CSRF Desk",
                                 "price":"100.00","categoryId":"00000000-0000-0000-0000-000000000001"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(post("/api/v1/admin/products")
                        .cookie(new Cookie("JSESSIONID", "test-session"))
                        .header("Authorization", "Bearer " + TestJwtTokens.adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sku":"DSK-CSRF-01","name":"CSRF Desk",
                                 "price":"100.00","categoryId":"00000000-0000-0000-0000-000000000001"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("DSK-CSRF-01"));

        mockMvc.perform(get(adminProductPath())
                        .cookie(new Cookie("JSESSIONID", "test-session"))
                        .header("Authorization", "Bearer " + TestJwtTokens.adminToken()))
                .andExpect(status().isOk());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidTokens")
    void invalidTokensAreRejectedWith401(String name, String token) throws Exception {
        mockMvc.perform(get(adminProductPath())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string("WWW-Authenticate",
                        "Bearer realm=\"mycplus\", error=\"invalid_token\""))
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.type").value("urn:mycplus:problem:unauthenticated"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.instance").value(adminProductPath()));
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
    void expiredTokenOnAPublicRouteIsStill401() throws Exception {
        mockMvc.perform(get(publicProductPath())
                        .header("Authorization", "Bearer " + TestJwtTokens.expiredToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string("WWW-Authenticate",
                        "Bearer realm=\"mycplus\", error=\"invalid_token\""))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get(publicProductPath()))
                .andExpect(status().isOk());
    }

    @Test
    void forgedIdentityHeadersChangeNothing() throws Exception {
        mockMvc.perform(get(adminProductPath())
                        .header("X-User-Id", "admin-user")
                        .header("X-Roles", "ADMIN"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get(adminProductPath())
                        .header("Authorization", "Bearer " + TestJwtTokens.customerToken())
                        .header("X-User-Id", "admin-user")
                        .header("X-Roles", "ADMIN"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get(adminProductPath())
                        .header("Authorization", "Bearer " + TestJwtTokens.adminToken())
                        .header("X-User-Id", TestJwtTokens.SUBJECT)
                        .header("X-Roles", "CUSTOMER"))
                .andExpect(status().isOk());
    }

    @Test
    void missingRoleClaimAndMalformedRealmAccessAre403Not500() throws Exception {
        String noRoles = TestJwtTokens.sign(TestJwtTokens.baseClaims().build());
        String malformed = TestJwtTokens.sign(
                TestJwtTokens.baseClaims().claim("realm_access", "ADMIN").build());
        String unknownRole = TestJwtTokens.sign(
                TestJwtTokens.baseClaims().claim("realm_access", Map.of("roles", List.of("SUPERUSER"))).build());

        for (String token : List.of(noRoles, malformed, unknownRole)) {
            mockMvc.perform(get(adminProductPath())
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
        mockMvc.perform(get("/actuator/env"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void roleClaimOnTheTokenIsTheOnlyRoleSource() throws Exception {
        // A customer token with an extra role claim outside realm_access still has only CUSTOMER.
        String forged = TestJwtTokens.sign(TestJwtTokens.baseClaims()
                .claim("realm_access", Map.of("roles", List.of("CUSTOMER")))
                .claim("roles", List.of("ADMIN"))
                .claim("scope", "openid ADMIN")
                .build());
        mockMvc.perform(get(adminProductPath())
                .header("Authorization", "Bearer " + forged))
                .andExpect(status().isForbidden());
    }
}
