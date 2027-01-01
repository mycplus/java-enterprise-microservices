package com.mycplus.platform.user.web;

import com.jayway.jsonpath.JsonPath;
import com.mycplus.platform.user.support.InMemoryUserRepository;
import com.mycplus.platform.user.support.SecurityTestConfiguration;
import com.mycplus.platform.user.support.TestJwtTokens;
import com.mycplus.platform.user.support.UserTestConfiguration;
import org.junit.jupiter.api.Test;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({UserTestConfiguration.class, SecurityTestConfiguration.class})
class UserAddressApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InMemoryUserRepository repository;

    private static String newSubject() {
        return UUID.randomUUID().toString();
    }

    private String createProfile(String subject, String token) throws Exception {
        String email = "address-" + subject.substring(0, 8) + "@example.test";
        mockMvc.perform(put("/api/v1/users/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk());
        return email;
    }

    private static String addressJson(String recipient, Boolean defaultAddress) {
        String base = """
                {"recipient":"%s","addressLine":"1 Market Street","city":"Springfield",
                 "region":"IL","postalCode":"62701","country":"US"%s}
                """;
        return base.formatted(recipient,
                defaultAddress == null ? "" : ",\"default\":" + defaultAddress);
    }

    private MvcResult createAddress(String token, String body) throws Exception {
        return mockMvc.perform(post("/api/v1/users/me/addresses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn();
    }

    @Test
    void foreignAndUnknownAddressesGiveTheSame404() throws Exception {
        String subjectA = newSubject();
        String subjectB = newSubject();
        String tokenA = TestJwtTokens.token(subjectA, List.of("CUSTOMER"));
        String tokenB = TestJwtTokens.token(subjectB, List.of("CUSTOMER"));
        createProfile(subjectA, tokenA);
        createProfile(subjectB, tokenB);
        MvcResult created = createAddress(tokenA, addressJson("Casey Customer", false));
        String addressId = JsonPath.read(
                created.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.id");
        String location = created.getResponse().getHeader("Location");
        assertThat(location).isEqualTo("/api/v1/users/me/addresses/" + addressId);

        MvcResult foreign = mockMvc.perform(get("/api/v1/users/me/addresses/{id}", addressId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ADDRESS_NOT_FOUND"))
                .andExpect(jsonPath("$.title").value("Address not found"))
                .andExpect(jsonPath("$.detail").value("address " + addressId + " was not found"))
                .andReturn();
        UUID unknown = UUID.randomUUID();
        MvcResult missing = mockMvc.perform(get("/api/v1/users/me/addresses/{id}", unknown)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ADDRESS_NOT_FOUND"))
                .andExpect(jsonPath("$.title").value("Address not found"))
                .andExpect(jsonPath("$.detail").value("address " + unknown + " was not found"))
                .andReturn();
        assertThat(foreign.getResponse().getContentType())
                .isEqualTo(cachedType(missing));

        mockMvc.perform(put("/api/v1/users/me/addresses/{id}", addressId)
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressJson("Mallory Other", false)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ADDRESS_NOT_FOUND"));
        mockMvc.perform(delete("/api/v1/users/me/addresses/{id}", addressId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ADDRESS_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/users/me/addresses/{id}", addressId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipient").value("Casey Customer"));
    }

    @Test
    void defaultAddressIsOwnershipCheckedAndDeleteClearsIt() throws Exception {
        String subjectA = newSubject();
        String subjectB = newSubject();
        String tokenA = TestJwtTokens.token(subjectA, List.of("CUSTOMER"));
        String tokenB = TestJwtTokens.token(subjectB, List.of("CUSTOMER"));
        createProfile(subjectA, tokenA);
        createProfile(subjectB, tokenB);

        String firstId = JsonPath.read(createAddress(tokenA, addressJson("Casey Customer", false))
                .getResponse().getContentAsString(StandardCharsets.UTF_8), "$.id");

        mockMvc.perform(put("/api/v1/users/me/addresses/{id}", firstId)
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressJson("Casey Customer", true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.default").value(true));
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.defaultAddressId").value(firstId));

        mockMvc.perform(put("/api/v1/users/me/addresses/{id}", firstId)
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressJson("Casey Customer", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.default").value(true));
        mockMvc.perform(put("/api/v1/users/me/addresses/{id}", firstId)
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressJson("Casey Customer", false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.default").value(false));
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.defaultAddressId")
                        .value(org.hamcrest.Matchers.nullValue()));

        String secondId = JsonPath.read(createAddress(tokenA, addressJson("Casey Customer", true))
                .getResponse().getContentAsString(StandardCharsets.UTF_8), "$.id");
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.defaultAddressId").value(secondId));

        mockMvc.perform(put("/api/v1/users/me/addresses/{id}", secondId)
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressJson("Mallory Other", true)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.defaultAddressId")
                        .value(org.hamcrest.Matchers.nullValue()));

        mockMvc.perform(delete("/api/v1/users/me/addresses/{id}", secondId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.defaultAddressId")
                        .value(org.hamcrest.Matchers.nullValue()));
        mockMvc.perform(get("/api/v1/users/me/addresses/{id}", secondId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ADDRESS_NOT_FOUND"));
    }

    @Test
    void listContainsOnlyTheCallersAddressesAndMarksTheDefault() throws Exception {
        String subjectA = newSubject();
        String subjectB = newSubject();
        String tokenA = TestJwtTokens.token(subjectA, List.of("CUSTOMER"));
        String tokenB = TestJwtTokens.token(subjectB, List.of("CUSTOMER"));
        createProfile(subjectA, tokenA);
        createProfile(subjectB, tokenB);
        String aId = JsonPath.read(createAddress(tokenA, addressJson("Casey Customer", true))
                .getResponse().getContentAsString(StandardCharsets.UTF_8), "$.id");
        createAddress(tokenB, addressJson("Riley Customer", false));

        mockMvc.perform(get("/api/v1/users/me/addresses")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(aId))
                .andExpect(jsonPath("$[0].default").value(true));
        mockMvc.perform(get("/api/v1/users/me/addresses")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].recipient").value("Riley Customer"))
                .andExpect(jsonPath("$[0].default").value(false));
    }

    @Test
    void invalidAddressesAreRejectedWithFieldErrors() throws Exception {
        String subject = newSubject();
        String token = TestJwtTokens.token(subject, List.of("CUSTOMER"));
        createProfile(subject, token);

        mockMvc.perform(post("/api/v1/users/me/addresses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipient":"","addressLine":"1 Market Street","city":"Springfield",
                                 "country":"us"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[?(@.field == 'recipient')]").exists())
                .andExpect(jsonPath("$.errors[?(@.field == 'country')]").exists());
        mockMvc.perform(get("/api/v1/users/me/addresses/not-a-uuid")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void addressesCannotBeCreatedBeforeTheProfile() throws Exception {
        String subject = newSubject();
        String token = TestJwtTokens.token(subject, List.of("CUSTOMER"));
        int before = repository.addressCount();

        mockMvc.perform(post("/api/v1/users/me/addresses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressJson("Casey Customer", true)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROFILE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/users/me/addresses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROFILE_NOT_FOUND"));
        assertThat(repository.addressCount()).isEqualTo(before);
        assertThat(repository.findProfileBySubject(subject)).isEmpty();
    }

    private static String cachedType(MvcResult result) {
        return result.getResponse().getContentType();
    }
}
