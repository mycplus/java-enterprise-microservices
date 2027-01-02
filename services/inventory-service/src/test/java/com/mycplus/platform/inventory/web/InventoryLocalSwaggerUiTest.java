package com.mycplus.platform.inventory.web;

import com.mycplus.platform.inventory.support.InventoryTestConfiguration;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
@Import(InventoryTestConfiguration.class)
class InventoryLocalSwaggerUiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void servesSwaggerUiWithPkceSettingsOnlyInTheLocalProfile() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));

        MvcResult config = mockMvc.perform(get("/v3/api-docs/swagger-config"))
                .andExpect(status().isOk())
                .andReturn();
        String body = config.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(body).contains("http://localhost:8082/swagger-ui/oauth2-redirect.html");

        MvcResult initializer = mockMvc.perform(get("/swagger-ui/swagger-initializer.js"))
                .andExpect(status().isOk())
                .andReturn();
        String script = initializer.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(script)
                .contains("mycplus-swagger", "usePkceWithAuthorizationCodeGrant", "openid profile")
                .doesNotContain("clientSecret", "client_secret");
    }
}
