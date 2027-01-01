package com.mycplus.platform.product.web;

import com.mycplus.platform.product.support.CatalogTestConfiguration;
import com.mycplus.platform.product.support.TestCatalog;
import com.mycplus.platform.product.support.TestJwtTokens;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The keys come from a closed port here, as if Keycloak were down. The service still starts. It
 * can't check the token, so it must neither accept it nor call it invalid.
 */
@SpringBootTest(properties =
        "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://127.0.0.1:1/realms/mycplus/protocol/openid-connect/certs")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(CatalogTestConfiguration.class)
class JwksUnavailableTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestCatalog catalog;

    @Test
    void keycloakDownGives503AndTheCatalogStillWorks() throws Exception {
        mockMvc.perform(get("/api/v1/admin/products/" + catalog.cornerDesk().id())
                        .header("Authorization", "Bearer " + TestJwtTokens.adminToken()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().doesNotExist("WWW-Authenticate"))
                .andExpect(jsonPath("$.code").value("LOGIN_UNAVAILABLE"))
                .andExpect(jsonPath("$.detail").value("The token cannot be checked right now. Try again later."));
        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isOk());
    }
}
