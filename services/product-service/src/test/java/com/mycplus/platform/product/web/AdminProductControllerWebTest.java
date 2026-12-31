package com.mycplus.platform.product.web;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.application.CatalogAdminService;
import com.mycplus.platform.product.application.CategoryNotFoundException;
import com.mycplus.platform.product.application.InvalidProductException;
import com.mycplus.platform.product.application.ProductDetails;
import com.mycplus.platform.product.application.ProductNotFoundException;
import com.mycplus.platform.product.application.ProductStateException;
import com.mycplus.platform.product.application.ProductVersionConflictException;
import com.mycplus.platform.product.application.ProductWithCategory;
import com.mycplus.platform.product.application.SkuConflictException;
import com.mycplus.platform.product.config.WebSliceTestConfiguration;
import com.mycplus.platform.product.domain.Product;
import com.mycplus.platform.product.support.ProductBuilder;
import com.mycplus.platform.product.support.ProductRequestBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminProductController.class)
@ActiveProfiles("test")
@Import(WebSliceTestConfiguration.class)
class AdminProductControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogAdminService adminService;

    private static ProductWithCategory view(Product product, String categoryName) {
        return new ProductWithCategory(product, categoryName);
    }

    @Test
    void createsADraftAndReturnsTheLocationOfTheSavedProduct() throws Exception {
        Product created = ProductBuilder.aDraftProduct()
                .withSku("DSK-WEB-CREATE")
                .withName("Created Desk")
                .withPrice("549.00")
                .build();
        when(adminService.create(any(ProductDetails.class)))
                .thenReturn(view(created, "Standing Desks"));
        String body = """
                {"id":"11111111-1111-1111-1111-111111111111","sku":"DSK-WEB-CREATE","name":"Created Desk",
                 "price":"549.00","categoryId":"%s","status":"ACTIVE"}
                """.formatted(CatalogFixtures.STANDING_DESKS);

        mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/admin/products/" + created.id()))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(created.id().toString()))
                .andExpect(jsonPath("$.sku").value("DSK-WEB-CREATE"))
                .andExpect(jsonPath("$.name").value("Created Desk"))
                .andExpect(jsonPath("$.price").value("549.00"))
                .andExpect(jsonPath("$.categoryName").value("Standing Desks"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.createdAt").doesNotExist())
                .andExpect(jsonPath("$.updatedAt").doesNotExist());

        ArgumentCaptor<ProductDetails> details = ArgumentCaptor.forClass(ProductDetails.class);
        verify(adminService).create(details.capture());
        verifyNoMoreInteractions(adminService);
        assertThat(details.getValue().sku().value()).isEqualTo("DSK-WEB-CREATE");
        assertThat(details.getValue().name()).isEqualTo("Created Desk");
        assertThat(details.getValue().price().amount().toPlainString()).isEqualTo("549.00");
        assertThat(details.getValue().categoryId()).isEqualTo(CatalogFixtures.STANDING_DESKS);
    }

    @Test
    void getsAProductInAnyStatus() throws Exception {
        Product draft = ProductBuilder.aDraftProduct()
                .withSku("DSK-WEB-GET")
                .withName("Draft Desk")
                .build();
        when(adminService.get(draft.id())).thenReturn(view(draft, "Desks"));

        mockMvc.perform(get("/api/v1/admin/products/{id}", draft.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("DSK-WEB-GET"))
                .andExpect(jsonPath("$.categoryName").value("Desks"))
                .andExpect(jsonPath("$.status").value("DRAFT"));
        verify(adminService).get(draft.id());
        verifyNoMoreInteractions(adminService);
    }

    @Test
    void updatesAProductThroughTheAdminService() throws Exception {
        UUID id = UUID.randomUUID();
        Product updated = ProductBuilder.anActiveProduct()
                .withSku("DSK-WEB-UPDATE")
                .withName("Updated Desk")
                .withPrice("525.50")
                .build();
        when(adminService.update(eq(id), any(ProductDetails.class)))
                .thenReturn(view(updated, "Desks"));

        mockMvc.perform(put("/api/v1/admin/products/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ProductRequestBuilder.aProductRequest()
                                .withSku("DSK-WEB-UPDATE")
                                .withName("Updated Desk")
                                .withPrice("525.50")
                                .json()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(updated.id().toString()))
                .andExpect(jsonPath("$.name").value("Updated Desk"))
                .andExpect(jsonPath("$.price").value("525.50"))
                .andExpect(jsonPath("$.categoryName").value("Desks"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        ArgumentCaptor<ProductDetails> details = ArgumentCaptor.forClass(ProductDetails.class);
        verify(adminService).update(eq(id), details.capture());
        verifyNoMoreInteractions(adminService);
        assertThat(details.getValue().sku().value()).isEqualTo("DSK-WEB-UPDATE");
        assertThat(details.getValue().name()).isEqualTo("Updated Desk");
        assertThat(details.getValue().categoryId()).isEqualTo(CatalogFixtures.DESKS);
        assertThat(details.getValue().price().amount().toPlainString()).isEqualTo("525.50");
    }

    @Test
    void publishesUnpublishesAndArchivesThroughTheAdminService() throws Exception {
        UUID publishId = UUID.randomUUID();
        UUID unpublishId = UUID.randomUUID();
        UUID archiveId = UUID.randomUUID();
        when(adminService.publish(publishId)).thenReturn(
                view(ProductBuilder.anActiveProduct().withSku("DSK-WEB-PUBLISH").build(), "Desks"));
        when(adminService.unpublish(unpublishId)).thenReturn(
                view(ProductBuilder.aDraftProduct().withSku("DSK-WEB-UNPUBLISH").build(), "Desks"));
        when(adminService.archive(archiveId)).thenReturn(
                view(ProductBuilder.anArchivedProduct().withSku("DSK-WEB-ARCHIVE").build(), "Desks"));

        mockMvc.perform(post("/api/v1/admin/products/{id}/publish", publishId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        mockMvc.perform(post("/api/v1/admin/products/{id}/unpublish", unpublishId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"));
        mockMvc.perform(post("/api/v1/admin/products/{id}/archive", archiveId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));

        verify(adminService).publish(publishId);
        verify(adminService).unpublish(unpublishId);
        verify(adminService).archive(archiveId);
        verifyNoMoreInteractions(adminService);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidBodies")
    void rejectsInvalidBodiesBeforeCallingTheService(String name, String body, String expectedCode)
            throws Exception {
        mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.code").value(expectedCode));
        verifyNoInteractions(adminService);
    }

    static Stream<Arguments> invalidBodies() {
        return Stream.of(
                Arguments.of("blank sku",
                        ProductRequestBuilder.aProductRequest().withSku("").json(), "VALIDATION_FAILED"),
                Arguments.of("lowercase sku",
                        ProductRequestBuilder.aProductRequest().withSku("dsk-low-01").json(), "VALIDATION_FAILED"),
                Arguments.of("blank name",
                        ProductRequestBuilder.aProductRequest().withName("   ").json(), "VALIDATION_FAILED"),
                Arguments.of("name over 120 characters",
                        ProductRequestBuilder.aProductRequest().withName("x".repeat(121)).json(),
                        "VALIDATION_FAILED"),
                Arguments.of("price with three decimals",
                        ProductRequestBuilder.aProductRequest().withPrice("12.345").json(),
                        "VALIDATION_FAILED"),
                Arguments.of("zero price",
                        ProductRequestBuilder.aProductRequest().withPrice("0.00").json(),
                        "VALIDATION_FAILED"),
                Arguments.of("numeric price", """
                        {"sku":"DSK-WEB-NUM","name":"Numeric Price Desk","price":649.00,"categoryId":"%s"}
                        """.formatted(CatalogFixtures.DESKS), "INVALID_REQUEST"),
                Arguments.of("missing category", """
                        {"sku":"DSK-WEB-MISS","name":"Missing Category Desk","price":"10.00"}
                        """, "VALIDATION_FAILED"),
                Arguments.of("malformed JSON", "{", "INVALID_REQUEST"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("serviceFailures")
    void mapsServiceFailuresToTheDocumentedProblem(
            String name, Exception failure, int expectedStatus, String expectedCode,
            String expectedTitle, String expectedType, String expectedDetail) throws Exception {
        when(adminService.create(any(ProductDetails.class))).thenThrow(failure);

        mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson()))
                .andExpect(status().is(expectedStatus))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value(expectedCode))
                .andExpect(jsonPath("$.title").value(expectedTitle))
                .andExpect(jsonPath("$.type").value(expectedType))
                .andExpect(jsonPath("$.detail").value(expectedDetail))
                .andExpect(jsonPath("$.instance").value("/api/v1/admin/products"));
        verify(adminService).create(any(ProductDetails.class));
        verifyNoMoreInteractions(adminService);
    }

    static Stream<Arguments> serviceFailures() {
        UUID unknownCategory = UUID.fromString("12121212-1212-1212-1212-121212121212");
        return Stream.of(
                Arguments.of("unknown category",
                        new CategoryNotFoundException(unknownCategory),
                        400, "UNKNOWN_CATEGORY", "Unknown category",
                        "urn:mycplus:problem:unknown-category",
                        "category " + unknownCategory + " does not exist"),
                Arguments.of("invalid product",
                        new InvalidProductException(
                                "product name must not contain control characters",
                                new IllegalArgumentException("invalid name")),
                        400, "INVALID_PRODUCT", "Invalid product",
                        "urn:mycplus:problem:invalid-product",
                        "product name must not contain control characters"),
                Arguments.of("sku conflict",
                        new SkuConflictException(
                                "SKU is already used by another product",
                                new IllegalStateException("duplicate")),
                        409, "SKU_CONFLICT", "SKU conflict",
                        "urn:mycplus:problem:sku-conflict",
                        "SKU is already used by another product"),
                Arguments.of("state conflict",
                        new ProductStateException(
                                "an archived product cannot be edited",
                                new IllegalStateException("archived")),
                        409, "PRODUCT_STATE_CONFLICT", "Product state conflict",
                        "urn:mycplus:problem:product-state-conflict",
                        "an archived product cannot be edited"),
                Arguments.of("version conflict",
                        new ProductVersionConflictException(
                                "The product changed since it was loaded. Read it again and retry.",
                                new IllegalStateException("Record has changed since last read")),
                        409, "PRODUCT_VERSION_CONFLICT", "Product version conflict",
                        "urn:mycplus:problem:product-version-conflict",
                        "The product changed since it was loaded. Read it again and retry."));
    }

    @Test
    void returnsNotFoundWhenTheServiceCannotFindTheProduct() throws Exception {
        UUID missing = UUID.randomUUID();
        when(adminService.get(missing)).thenThrow(new ProductNotFoundException(missing));

        mockMvc.perform(get("/api/v1/admin/products/{id}", missing))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"))
                .andExpect(jsonPath("$.title").value("Product not found"))
                .andExpect(jsonPath("$.detail").value("product " + missing + " was not found"))
                .andExpect(jsonPath("$.instance").value("/api/v1/admin/products/" + missing));
        verify(adminService).get(missing);
        verifyNoMoreInteractions(adminService);
    }

    @Test
    void refusesAnUnacceptableAcceptHeaderBeforeCallingTheService() throws Exception {
        mockMvc.perform(post("/api/v1/admin/products")
                        .accept(MediaType.TEXT_HTML)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson()))
                .andExpect(status().isNotAcceptable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("NOT_ACCEPTABLE"))
                .andExpect(jsonPath("$.instance").value("/api/v1/admin/products"));
        verifyNoInteractions(adminService);
    }

    @Test
    void refusesAnUnsupportedContentTypeBeforeCallingTheService() throws Exception {
        mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("not json"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"))
                .andExpect(header().string("Accept",
                        org.hamcrest.Matchers.containsString("application/json")));
        verifyNoInteractions(adminService);
    }

    @Test
    void sanitizesUnexpectedServiceFailures() throws Exception {
        when(adminService.create(any(ProductDetails.class)))
                .thenThrow(new IllegalStateException("sensitive internal detail"));

        MvcResult result = mockMvc.perform(post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCreateJson()))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred."))
                .andExpect(jsonPath("$.instance").value("/api/v1/admin/products"))
                .andReturn();

        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(body).doesNotContain("sensitive internal detail", "IllegalStateException", "at com.mycplus");
        verify(adminService).create(any(ProductDetails.class));
    }

    @Test
    void rejectsAnInvalidAdminPathId() throws Exception {
        mockMvc.perform(get("/api/v1/admin/products/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        verifyNoInteractions(adminService);
    }

    private static String validCreateJson() {
        return ProductRequestBuilder.aProductRequest()
                .withSku("DSK-WEB-VALID")
                .withName("Valid Desk")
                .withPrice("100.00")
                .json();
    }
}
