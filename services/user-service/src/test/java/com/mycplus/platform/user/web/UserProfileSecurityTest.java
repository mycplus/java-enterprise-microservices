package com.mycplus.platform.user.web;

import com.mycplus.platform.user.support.InMemoryUserRepository;
import com.mycplus.platform.user.support.SecurityTestConfiguration;
import com.mycplus.platform.user.support.TestJwtTokens;
import com.mycplus.platform.user.support.UserTestConfiguration;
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
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({UserTestConfiguration.class, SecurityTestConfiguration.class})
class UserProfileSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InMemoryUserRepository repository;

    private static String subject() {
        return UUID.randomUUID().toString();
    }

    private static String email(String subject) {
        return "user-" + subject.substring(0, 8) + "@example.test";
    }

    private static String profileJson(String email) {
        return "{\"email\":\"" + email + "\"}";
    }

    @Test
    void getBeforePutIs404AndNeverCreatesAProfile() throws Exception {
        String subject = subject();
        String token = TestJwtTokens.token(subject, List.of("CUSTOMER"));
        int before = repository.profileCount();

        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("PROFILE_NOT_FOUND"))
                .andExpect(jsonPath("$.title").value("Profile not found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("profile was not found"))
                .andExpect(jsonPath("$.instance").value("/api/v1/users/me"));
        mockMvc.perform(get("/api/v1/users/me/addresses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROFILE_NOT_FOUND"));

        assertThat(repository.profileCount()).isEqualTo(before);
        assertThat(repository.findProfileBySubject(subject)).isEmpty();
    }

    @Test
    void putCreatesAndUpdatesOnlyTheCallersProfile() throws Exception {
        String subject = subject();
        String token = TestJwtTokens.token(subject, List.of("CUSTOMER"));
        String first = email(subject);

        mockMvc.perform(put("/api/v1/users/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson(first)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(first))
                .andExpect(jsonPath("$.defaultAddressId")
                        .value(org.hamcrest.Matchers.nullValue()));

        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(first))
                .andExpect(jsonPath("$.defaultAddressId").value(org.hamcrest.Matchers.nullValue()));

        String second = "user-" + subject.substring(0, 8) + ".new@example.test";
        mockMvc.perform(put("/api/v1/users/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson(second)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(second));

        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(second));
    }

    @Test
    void adminOnlyTokenIsForbiddenOnMe() throws Exception {
        String subject = subject();
        String admin = TestJwtTokens.token(subject, List.of("ADMIN"));

        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().doesNotExist("WWW-Authenticate"))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.title").value("Access denied"));
        mockMvc.perform(put("/api/v1/users/me")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson(email(subject))))
                .andExpect(status().isForbidden());
        assertThat(repository.findProfileBySubject(subject)).isEmpty();
    }

    @Test
    void aSessionCookieWithoutABearerTokenIsRejectedByCsrfButBearerCallsStillWork() throws Exception {
        String subject = subject();
        String token = TestJwtTokens.token(subject, List.of("CUSTOMER"));
        String mail = email(subject);

        mockMvc.perform(put("/api/v1/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson(mail)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        mockMvc.perform(put("/api/v1/users/me")
                        .cookie(new Cookie("JSESSIONID", "test-session"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson(mail)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        assertThat(repository.findProfileBySubject(subject)).isEmpty();

        mockMvc.perform(put("/api/v1/users/me")
                        .cookie(new Cookie("JSESSIONID", "test-session"))
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson(mail)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(mail));

        mockMvc.perform(get("/api/v1/users/me")
                        .cookie(new Cookie("JSESSIONID", "test-session"))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(mail));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidTokens")
    void invalidTokensAre401WithAChallenge(String name, String token) throws Exception {
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string("WWW-Authenticate",
                        "Bearer realm=\"mycplus\", error=\"invalid_token\""))
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.type").value("urn:mycplus:problem:unauthenticated"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.instance").value("/api/v1/users/me"));
    }

    static Stream<Arguments> invalidTokens() {
        return Stream.of(
                Arguments.of("malformed", "not-a-jwt"),
                Arguments.of("expired more than 60 seconds ago", TestJwtTokens.expiredToken()),
                Arguments.of("wrong issuer", TestJwtTokens.wrongIssuerToken()),
                Arguments.of("wrong audience", TestJwtTokens.wrongAudienceToken()),
                Arguments.of("wrong key", TestJwtTokens.wrongKeyToken()),
                Arguments.of("alg none", TestJwtTokens.algNoneToken()),
                Arguments.of("missing subject", TestJwtTokens.missingSubjectToken()));
    }

    @Test
    void noTokenOnMeIs401WithTheBearerChallenge() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string("WWW-Authenticate", "Bearer realm=\"mycplus\""))
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.detail").value("A valid bearer token is required."))
                .andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(body).doesNotContain("Bearer", "access_token", "eyJ");
        assertThat(result.getResponse().getHeader("X-Correlation-ID"))
                .isEqualTo(com.jayway.jsonpath.JsonPath.read(body, "$.correlationId"));
    }

    @Test
    void expiredTokenEvenOnTheOpenHealthRouteIs401() throws Exception {
        mockMvc.perform(get("/actuator/health/readiness")
                        .header("Authorization", "Bearer " + TestJwtTokens.expiredToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk());
    }

    @Test
    void forgedHeadersDoNotChangeIdentityOrRole() throws Exception {
        String subject = subject();
        String other = subject();
        String token = TestJwtTokens.token(subject, List.of("CUSTOMER"));
        String ownEmail = email(subject);
        mockMvc.perform(put("/api/v1/users/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson(ownEmail)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + token)
                        .header("X-User-Id", other)
                        .header("X-Roles", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(ownEmail));

        mockMvc.perform(get("/api/v1/users/me")
                        .header("X-User-Id", other)
                        .header("X-Roles", "CUSTOMER"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void missingOrMalformedRealmRolesAre403Not500() throws Exception {
        String subject = subject();
        String noRoles = TestJwtTokens.token(subject, List.of());
        String malformed = TestJwtTokens.sign(TestJwtTokens.baseClaims()
                .subject(subject).claim("realm_access", "CUSTOMER").build());
        String unknown = TestJwtTokens.token(subject, List.of("SUPERUSER"));

        for (String token : List.of(noRoles, malformed, unknown)) {
            mockMvc.perform(get("/api/v1/users/me")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    @Test
    void unknownPathsAndUnexposedActuatorAreDeniedByDefault() throws Exception {
        String token = TestJwtTokens.customerToken();
        mockMvc.perform(get("/api/v1/nope"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/nope").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mockMvc.perform(get("/actuator/env"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidProfileRequestUsesValidationProblemDetails() throws Exception {
        String token = TestJwtTokens.token(subject(), List.of("CUSTOMER"));
        mockMvc.perform(put("/api/v1/users/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("email"));
        mockMvc.perform(put("/api/v1/users/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("email"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }
}
