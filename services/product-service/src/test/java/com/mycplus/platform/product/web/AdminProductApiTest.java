package com.mycplus.platform.product.web;

import com.jayway.jsonpath.JsonPath;
import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.support.CatalogTestConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(CatalogTestConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AdminProductApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void createsADraftWithAServerIdAndIgnoresClientSuppliedFields() throws Exception {
        String clientId = "11111111-1111-1111-1111-111111111111";
        MvcResult result = mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":"%s","sku":"DSK-API-01","name":"API Test Desk","price":"649.00","categoryId":"%s","status":"ACTIVE"}
                                """.formatted(clientId, CatalogFixtures.STANDING_DESKS)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.sku").value("DSK-API-01"))
                .andExpect(jsonPath("$.name").value("API Test Desk"))
                .andExpect(jsonPath("$.price").value("649.00"))
                .andExpect(jsonPath("$.categoryId").value(CatalogFixtures.STANDING_DESKS.toString()))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn();

        String id = idOf(result);
        assertThat(id).isNotEqualTo(clientId);
        assertThat(result.getResponse().getHeader("Location")).isEqualTo("/api/v1/admin/products/" + id);

        mockMvc.perform(get("/api/v1/admin/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"));
        mockMvc.perform(get("/api/v1/products/{id}", id))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidBodies")
    void rejectsInvalidProductBodies(String description, String body) throws Exception {
        mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    static Stream<Arguments> invalidBodies() {
        UUID category = CatalogFixtures.DESKS;
        return Stream.of(
                Arguments.of("blank sku", body("", "Desk", "10.00", category)),
                Arguments.of("lowercase sku", body("dsk-low-01", "Desk", "10.00", category)),
                Arguments.of("blank name", body("DSK-BLANK-01", "   ", "10.00", category)),
                Arguments.of("name over 120 characters",
                        body("DSK-LONG-01", "x".repeat(121), "10.00", category)),
                Arguments.of("price with three decimals",
                        body("DSK-PRICE-01", "Desk", "12.345", category)),
                Arguments.of("zero price", body("DSK-ZERO-01", "Desk", "0.00", category)),
                Arguments.of("numeric price", """
                        {"sku":"DSK-NUM-01","name":"Numeric Price Desk","price":649.00,"categoryId":"%s"}
                        """.formatted(category)),
                Arguments.of("missing category", """
                        {"sku":"DSK-MISS-01","name":"Missing Category Desk","price":"10.00"}
                        """),
                Arguments.of("control character in name", """
                        {"sku":"DSK-CTRL-01","name":"Desk\\u0007","price":"10.00","categoryId":"%s"}
                        """.formatted(category)),
                Arguments.of("malformed JSON", "{"));
    }

    @Test
    void rejectsAnUnknownCategory() throws Exception {
        mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("DSK-UNK-01", "Unknown Category Desk", "100.00", UUID.randomUUID())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsADuplicateSkuOnCreate() throws Exception {
        create("DSK-DUP-01", "First Desk", "100.00", CatalogFixtures.DESKS);

        mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("DSK-DUP-01", "Second Desk", "120.00", CatalogFixtures.DESKS)))
                .andExpect(status().isConflict());
    }

    @Test
    void updatesEditableFieldsAndPreservesIdAndStatus() throws Exception {
        String id = create("DSK-UPD-01", "Update Desk", "500.00", CatalogFixtures.DESKS);
        mockMvc.perform(post("/api/v1/admin/products/{id}/publish", id))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/admin/products/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(
                                "DSK-UPD-02", "Updated Desk", "525.50", CatalogFixtures.STANDING_DESKS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.sku").value("DSK-UPD-02"))
                .andExpect(jsonPath("$.name").value("Updated Desk"))
                .andExpect(jsonPath("$.price").value("525.50"))
                .andExpect(jsonPath("$.categoryId").value(CatalogFixtures.STANDING_DESKS.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/v1/admin/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("DSK-UPD-02"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        mockMvc.perform(get("/api/v1/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Desk"));
    }

    @Test
    void returnsNotFoundForMissingAdminProducts() throws Exception {
        UUID missing = UUID.randomUUID();
        mockMvc.perform(get("/api/v1/admin/products/{id}", missing))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/admin/products/{id}", missing)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("DSK-MISSING-01", "Missing Desk", "100.00", CatalogFixtures.DESKS)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/admin/products/{id}/publish", missing))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/admin/products/{id}/archive", missing))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsEditingAnArchivedProduct() throws Exception {
        String id = create("DSK-ARC-01", "Archived Desk", "200.00", CatalogFixtures.DESKS);
        mockMvc.perform(post("/api/v1/admin/products/{id}/archive", id))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/admin/products/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("DSK-ARC-02", "Edited Archive", "210.00", CatalogFixtures.DESKS)))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/v1/admin/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("DSK-ARC-01"))
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
    }

    @Test
    void rejectsASkuConflictOnUpdate() throws Exception {
        create("DSK-CON-01", "First Conflict Desk", "100.00", CatalogFixtures.DESKS);
        String second = create("DSK-CON-02", "Second Conflict Desk", "120.00", CatalogFixtures.DESKS);

        mockMvc.perform(put("/api/v1/admin/products/{id}", second)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("DSK-CON-01", "Renamed Conflict Desk", "150.00", CatalogFixtures.DESKS)))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/v1/admin/products/{id}", second))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("DSK-CON-02"));
    }

    @Test
    void publishesUnpublishesAndArchives() throws Exception {
        String id = create("DSK-LIFE-01", "Lifecycle Desk", "300.00", CatalogFixtures.DESKS);
        mockMvc.perform(get("/api/v1/products/{id}", id))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/admin/products/{id}/publish", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        mockMvc.perform(get("/api/v1/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(post("/api/v1/admin/products/{id}/unpublish", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"));
        mockMvc.perform(get("/api/v1/products/{id}", id))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/admin/products/{id}/archive", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
        mockMvc.perform(get("/api/v1/admin/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
        mockMvc.perform(get("/api/v1/products/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsIllegalAndRepeatedStatusActions() throws Exception {
        String id = create("DSK-ILL-01", "Illegal Actions Desk", "100.00", CatalogFixtures.DESKS);

        mockMvc.perform(post("/api/v1/admin/products/{id}/unpublish", id))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/admin/products/{id}/publish", id))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/admin/products/{id}/publish", id))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/admin/products/{id}/archive", id))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/admin/products/{id}/archive", id))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/admin/products/{id}/publish", id))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/admin/products/{id}/unpublish", id))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectsAnInvalidUuidInTheAdminPath() throws Exception {
        mockMvc.perform(get("/api/v1/admin/products/not-a-uuid"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/admin/products/not-a-uuid/publish"))
                .andExpect(status().isBadRequest());
    }

    private String create(String sku, String name, String price, UUID categoryId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(sku, name, price, categoryId)))
                .andExpect(status().isCreated())
                .andReturn();
        return idOf(result);
    }

    private static String idOf(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.read(body, "$.id");
    }

    private static String body(String sku, String name, String price, UUID categoryId) {
        return """
                {"sku":"%s","name":"%s","price":"%s","categoryId":"%s"}
                """.formatted(sku, name, price, categoryId);
    }
}
