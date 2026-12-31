package com.mycplus.platform.product.web;

import com.jayway.jsonpath.JsonPath;
import com.mycplus.platform.product.support.CatalogTestConfiguration;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
@Import(CatalogTestConfiguration.class)
class LocalSwaggerUiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void servesTheOpenApiDocumentForTheLocalProfile() throws Exception {
        MvcResult result = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat((String) JsonPath.read(body, "$.openapi")).isEqualTo("3.1.0");
        assertThat((String) JsonPath.read(body, "$.info.title")).isEqualTo("Product Service API");
        assertThat((String) JsonPath.read(body, "$.info.version")).isEqualTo("1.1.0");
        assertThat((String) JsonPath.read(body, "$.paths['/api/v1/products'].get.operationId"))
                .isEqualTo("listProducts");
        assertThat((String) JsonPath.read(body, "$.paths['/api/v1/admin/products'].post.operationId"))
                .isEqualTo("createProduct");
        assertThat(body).doesNotContain("/actuator/health");
        assertThat(body).contains(
                "#/components/schemas/ProblemDetails",
                "#/components/responses/InternalError",
                "X-Correlation-ID",
                "\"operationId\":\"createProduct\"");

        mockMvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type",
                        org.hamcrest.Matchers.containsString("application/vnd.oai.openapi")));
    }

    @Test
    void redirectsSwaggerUiAndServesItsConfiguration() throws Exception {
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/swagger-ui/index.html"));

        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Swagger UI")));

        MvcResult config = mockMvc.perform(get("/v3/api-docs/swagger-config"))
                .andExpect(status().isOk())
                .andReturn();
        String body = config.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat((String) JsonPath.read(body, "$.url")).isEqualTo("/v3/api-docs");
        assertThat((String) JsonPath.read(body, "$.operationsSorter")).isEqualTo("alpha");
        assertThat((String) JsonPath.read(body, "$.tagsSorter")).isEqualTo("alpha");
    }
}
