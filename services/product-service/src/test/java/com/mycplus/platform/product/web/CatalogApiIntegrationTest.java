package com.mycplus.platform.product.web;

import com.jayway.jsonpath.JsonPath;
import com.mycplus.platform.product.support.CatalogTestConfiguration;
import com.mycplus.platform.product.support.PermissiveSecurityTestConfiguration;
import com.mycplus.platform.product.support.ProductRequestBuilder;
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
import java.util.Locale;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A small real-wiring path through the whole application. Writes use unique SKUs so this class
 * can share the cached test context without resetting the repository.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({CatalogTestConfiguration.class, PermissiveSecurityTestConfiguration.class})
class CatalogApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void createPublishAndArchiveAProductThroughTheRealApplication() throws Exception {
        String sku = uniqueSku("DSK-IT-");
        MvcResult created = mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ProductRequestBuilder.aProductRequest()
                                .withSku(sku)
                                .withName("Integration Desk")
                                .withPrice("300.00")
                                .json()))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.sku").value(sku))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.createdAt").doesNotExist())
                .andExpect(jsonPath("$.updatedAt").doesNotExist())
                .andReturn();
        String id = JsonPath.read(
                created.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.id");
        String location = created.getResponse().getHeader("Location");

        mockMvc.perform(get(location)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/products/{id}", id)).andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/admin/products/{id}/publish", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        mockMvc.perform(get("/api/v1/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Integration Desk"));

        mockMvc.perform(post("/api/v1/admin/products/{id}/archive", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
        mockMvc.perform(get("/api/v1/products/{id}", id)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/admin/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
    }

    @Test
    void duplicateSkuIsRejectedInTheRealApplication() throws Exception {
        String sku = uniqueSku("DSK-IT-DUP-");
        mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ProductRequestBuilder.aProductRequest()
                                .withSku(sku)
                                .withName("First Integration Desk")
                                .json()))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ProductRequestBuilder.aProductRequest()
                                .withSku(sku)
                                .withName("Second Integration Desk")
                                .json()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SKU_CONFLICT"));
    }

    @Test
    void searchUsesTheRealQueryServiceWithoutTouchingDrafts() throws Exception {
        mockMvc.perform(get("/api/v1/products").param("search", "DSK-CORNER-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].sku").value("DSK-CORNER-01"));

        mockMvc.perform(get("/api/v1/products").param("search", "DSK-CORNER-03"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    private static String uniqueSku(String prefix) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8)
                .toUpperCase(Locale.ROOT);
        return prefix + suffix;
    }
}
