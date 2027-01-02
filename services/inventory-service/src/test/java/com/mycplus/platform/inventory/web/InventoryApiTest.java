package com.mycplus.platform.inventory.web;

import com.jayway.jsonpath.JsonPath;
import com.mycplus.platform.inventory.application.InventoryService;
import com.mycplus.platform.inventory.domain.ReservationLine;
import com.mycplus.platform.inventory.support.InMemoryInventoryRepository;
import com.mycplus.platform.inventory.support.InventoryTestConfiguration;
import com.mycplus.platform.inventory.support.SecurityTestConfiguration;
import com.mycplus.platform.inventory.support.TestJwtTokens;
import org.junit.jupiter.api.BeforeEach;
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
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
class InventoryApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InMemoryInventoryRepository repository;

    @Autowired
    private InventoryService service;

    private final String admin = "Bearer " + TestJwtTokens.adminToken();

    @BeforeEach
    void clear() {
        repository.clear();
    }

    private static String stockJson(UUID productId, int onHand, String reason) {
        return "{\"productId\":\"" + productId + "\",\"onHand\":" + onHand
                + ",\"reason\":\"" + reason + "\"}";
    }

    private static String adjustmentJson(int delta, String reason) {
        return "{\"delta\":" + delta + ",\"reason\":\"" + reason + "\"}";
    }

    private MvcResult create(UUID productId, int onHand) throws Exception {
        return mockMvc.perform(post("/api/v1/admin/inventory")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(stockJson(productId, onHand, "Initial stock")))
                .andExpect(status().isCreated())
                .andReturn();
    }

    @Test
    void publicAvailabilityIsAdvisoryAndCarriesNoCounts() throws Exception {
        UUID unknown = UUID.randomUUID();
        mockMvc.perform(get("/api/v1/inventory/{productId}/availability", unknown))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.productId").value(unknown.toString()))
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.onHand").doesNotExist())
                .andExpect(jsonPath("$.reserved").doesNotExist());

        UUID productId = UUID.randomUUID();
        create(productId, 2);
        mockMvc.perform(get("/api/v1/inventory/{productId}/availability", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));

        UUID orderId = UUID.randomUUID();
        service.reserve(orderId, List.of(new ReservationLine(productId, 2)),
                Instant.now().plus(15, ChronoUnit.MINUTES));
        mockMvc.perform(get("/api/v1/inventory/{productId}/availability", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));

        mockMvc.perform(get("/api/v1/admin/inventory/{productId}", productId)
                        .header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onHand").value(2))
                .andExpect(jsonPath("$.reserved").value(2))
                .andExpect(jsonPath("$.available").value(0));

        service.release(orderId);
        mockMvc.perform(get("/api/v1/inventory/{productId}/availability", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void adminCreatesAndReadsStock() throws Exception {
        UUID productId = UUID.randomUUID();
        MvcResult created = mockMvc.perform(post("/api/v1/admin/inventory")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(stockJson(productId, 7, "  First delivery  ")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/admin/inventory/" + productId))
                .andExpect(jsonPath("$.productId").value(productId.toString()))
                .andExpect(jsonPath("$.onHand").value(7))
                .andExpect(jsonPath("$.reserved").value(0))
                .andExpect(jsonPath("$.available").value(7))
                .andReturn();
        assertThat(created.getResponse().getContentType())
                .isEqualTo(MediaType.APPLICATION_JSON_VALUE);

        mockMvc.perform(get("/api/v1/admin/inventory/{productId}", productId)
                        .header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onHand").value(7));

        mockMvc.perform(post("/api/v1/admin/inventory")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(stockJson(productId, 3, "Second delivery")))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INVENTORY_ITEM_EXISTS"))
                .andExpect(jsonPath("$.type").value("urn:mycplus:problem:inventory-item-exists"))
                .andExpect(jsonPath("$.title").value("Inventory item already exists"))
                .andExpect(jsonPath("$.detail").value("Stock already exists for this product."));

        mockMvc.perform(get("/api/v1/admin/inventory/{productId}", UUID.randomUUID())
                        .header("Authorization", admin))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INVENTORY_ITEM_NOT_FOUND"))
                .andExpect(jsonPath("$.type").value("urn:mycplus:problem:inventory-item-not-found"))
                .andExpect(jsonPath("$.title").value("Inventory item not found"))
                .andExpect(jsonPath("$.detail").value("No stock record exists for this product."));
    }

    @Test
    void adminAdjustsStockAndNeverGoesBelowReserved() throws Exception {
        UUID productId = UUID.randomUUID();
        create(productId, 5);

        mockMvc.perform(post("/api/v1/admin/inventory/{productId}/adjustments", productId)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adjustmentJson(-2, "Damaged in the warehouse")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onHand").value(3))
                .andExpect(jsonPath("$.reserved").value(0))
                .andExpect(jsonPath("$.available").value(3));

        service.reserve(UUID.randomUUID(), List.of(new ReservationLine(productId, 2)),
                Instant.now().plus(15, ChronoUnit.MINUTES));

        mockMvc.perform(post("/api/v1/admin/inventory/{productId}/adjustments", productId)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adjustmentJson(-2, "Recount")))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("STOCK_OUT_OF_RANGE"))
                .andExpect(jsonPath("$.type").value("urn:mycplus:problem:stock-out-of-range"))
                .andExpect(jsonPath("$.title").value("Stock out of range"))
                .andExpect(jsonPath("$.detail").value("The adjustment would leave on hand below reserved stock or above 1000000."));

        mockMvc.perform(post("/api/v1/admin/inventory/{productId}/adjustments", productId)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adjustmentJson(-1, "Count check")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onHand").value(2))
                .andExpect(jsonPath("$.reserved").value(2))
                .andExpect(jsonPath("$.available").value(0));

        mockMvc.perform(post("/api/v1/admin/inventory/{productId}/adjustments", productId)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adjustmentJson(0, "Counted, no change")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onHand").value(2));

        mockMvc.perform(post("/api/v1/admin/inventory/{productId}/adjustments", UUID.randomUUID())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adjustmentJson(1, "Delivery")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INVENTORY_ITEM_NOT_FOUND"));
    }

    @Test
    void lowStockIsSortedAndFilteredByThreshold() throws Exception {
        UUID low = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
        UUID empty = UUID.fromString("00000000-0000-0000-0000-0000000000a2");
        UUID middle = UUID.fromString("00000000-0000-0000-0000-0000000000a3");
        UUID plenty = UUID.fromString("00000000-0000-0000-0000-0000000000a4");
        create(low, 3);
        create(empty, 0);
        create(middle, 5);
        create(plenty, 10);

        mockMvc.perform(get("/api/v1/admin/inventory/low-stock").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].productId").value(empty.toString()))
                .andExpect(jsonPath("$[1].productId").value(low.toString()))
                .andExpect(jsonPath("$[2].productId").value(middle.toString()));

        mockMvc.perform(get("/api/v1/admin/inventory/low-stock").param("threshold", "0")
                        .header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].productId").value(empty.toString()));

        mockMvc.perform(get("/api/v1/admin/inventory/low-stock").param("threshold", "10")
                        .header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[3].productId").value(plenty.toString()));
    }

    @Test
    void invalidThresholdsAndValuesAreClientErrors() throws Exception {
        for (String threshold : List.of("-1", "1000001")) {
            mockMvc.perform(get("/api/v1/admin/inventory/low-stock").param("threshold", threshold)
                            .header("Authorization", admin))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                    .andExpect(jsonPath("$.detail").value("threshold must be between 0 and 1000000."));
        }
        mockMvc.perform(get("/api/v1/admin/inventory/low-stock").param("threshold", "many")
                        .header("Authorization", admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.detail").value("Parameter 'threshold' has an invalid value."));

        mockMvc.perform(get("/api/v1/inventory/not-a-uuid/availability"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.detail").value("Parameter 'productId' has an invalid value."));

        mockMvc.perform(get("/api/v1/admin/inventory/not-a-uuid").header("Authorization", admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void validationErrorsUseTheSharedProblemFormat() throws Exception {
        UUID productId = UUID.randomUUID();
        mockMvc.perform(post("/api/v1/admin/inventory")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"" + productId + "\",\"onHand\":-1,\"reason\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.detail").value("One or more fields are invalid."))
                .andExpect(jsonPath("$.instance").value("/api/v1/admin/inventory"))
                .andExpect(jsonPath("$.errors[0].field").value("onHand"))
                .andExpect(jsonPath("$.errors[1].field").value("reason"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty())
                .andExpect(jsonPath("$.errors.length()").value(2));

        mockMvc.perform(post("/api/v1/admin/inventory")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.length()").value(3));

        mockMvc.perform(post("/api/v1/admin/inventory")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"" + productId + "\",\"onHand\":\"many\",\"reason\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.detail")
                        .value("The request body is missing, malformed, or has a value of the wrong type."));

        mockMvc.perform(post("/api/v1/admin/inventory")
                        .header("Authorization", admin)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("not json"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));

        create(productId, 2);
        for (String invalid : List.of(
                "{\"delta\":1000001,\"reason\":\"Too many\"}",
                "{\"delta\":2,\"reason\":\"bad\\u0007reason\"}")) {
            mockMvc.perform(post("/api/v1/admin/inventory/{productId}/adjustments", productId)
                            .header("Authorization", admin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(invalid))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    void correlationIdentifierIsEchoedInSuccessAndErrorResponses() throws Exception {
        UUID productId = UUID.randomUUID();
        mockMvc.perform(post("/api/v1/admin/inventory")
                        .header("Authorization", admin)
                        .header("X-Correlation-ID", "article-12-check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(stockJson(productId, 2, "Initial stock")))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Correlation-ID", "article-12-check"));

        MvcResult error = mockMvc.perform(get("/api/v1/admin/inventory/{productId}", UUID.randomUUID())
                        .header("Authorization", admin)
                        .header("X-Correlation-ID", "article-12-error"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("X-Correlation-ID", "article-12-error"))
                .andReturn();
        String body = error.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat((String) JsonPath.read(body, "$.correlationId")).isEqualTo("article-12-error");

        MvcResult replaced = mockMvc.perform(get("/api/v1/inventory/{productId}/availability", productId)
                        .header("X-Correlation-ID", "bad value with spaces"))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(replaced.getResponse().getHeader("X-Correlation-ID"))
                .isNotEqualTo("bad value with spaces")
                .matches("[0-9a-f-]{36}");
    }

    @Test
    void routesMethodsAndRepresentationsAreChecked() throws Exception {
        UUID productId = UUID.randomUUID();
        create(productId, 1);

        mockMvc.perform(delete("/api/v1/admin/inventory/{productId}", productId)
                        .header("Authorization", admin))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));

        mockMvc.perform(get("/api/v1/admin/inventory/{productId}", UUID.randomUUID())
                        .header("Authorization", admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INVENTORY_ITEM_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/admin/inventory/{productId}/extra", productId)
                        .header("Authorization", admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ROUTE_NOT_FOUND"))
                .andExpect(jsonPath("$.detail").value("No endpoint matches this path."));

        mockMvc.perform(get("/api/v1/inventory/{productId}/availability", productId)
                        .accept(MediaType.TEXT_PLAIN))
                .andExpect(status().isNotAcceptable())
                .andExpect(jsonPath("$.code").value("NOT_ACCEPTABLE"));
    }
}
