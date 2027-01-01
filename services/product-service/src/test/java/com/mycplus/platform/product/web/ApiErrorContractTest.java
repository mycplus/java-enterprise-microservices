package com.mycplus.platform.product.web;

import com.jayway.jsonpath.JsonPath;
import com.mycplus.article06.support.ExplodingController;
import com.mycplus.article06.support.ValidatedErrorProbeController;
import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.support.CatalogTestConfiguration;
import com.mycplus.platform.product.support.PermissiveSecurityTestConfiguration;
import com.mycplus.platform.product.support.TestCatalog;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({
        CatalogTestConfiguration.class,
        ExplodingController.class,
        ValidatedErrorProbeController.class,
        PermissiveSecurityTestConfiguration.class})
class ApiErrorContractTest {

    private static final String INVALID_BODY_DETAIL =
            "The request body is missing, malformed, or has a value of the wrong type.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestCatalog catalog;

    @Test
    void validationFailuresUseTheDocumentedProblemShape() throws Exception {
        MvcResult result = expectProblem(
                post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sku":"bad sku","name":"","price":"not-a-price","categoryId":"%s"}
                                """.formatted(CatalogFixtures.DESKS)),
                ApiErrorCode.VALIDATION_FAILED,
                "One or more fields are invalid.",
                "/api/v1/admin/products");

        String body = bodyOf(result);
        List<Map<String, Object>> errors = JsonPath.read(body, "$.errors");
        assertThat(errors).isNotEmpty();
        assertThat(errors).allSatisfy(error -> assertThat(error).containsOnlyKeys("field", "message"));
        assertThat(errors).extracting(error -> error.get("field")).contains("sku", "name", "price");
        assertThat(errors).allSatisfy(error ->
                assertThat((String) error.get("message")).isNotBlank());
        List<Map<String, Object>> sorted = new ArrayList<>(errors);
        sorted.sort(Comparator.comparing((Map<String, Object> error) -> (String) error.get("field"))
                .thenComparing(error -> (String) error.get("message")));
        assertThat(errors).isEqualTo(sorted);
        assertThat(body).doesNotContain("bad sku", "not-a-price");
    }

    @Test
    void aRequestThatOnlyAcceptsHtmlIsRefusedBeforeAnythingIsSaved() throws Exception {
        String body = productBody("DSK-HTML-06", "HTML Desk", "10.00", CatalogFixtures.DESKS);
        expectProblem(
                post("/api/v1/admin/products")
                        .accept(MediaType.TEXT_HTML)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body),
                ApiErrorCode.NOT_ACCEPTABLE,
                "No acceptable response representation is available.",
                "/api/v1/admin/products");

        mockMvc.perform(post("/api/v1/admin/products").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
    }

    @Test
    void malformedBodiesAndWrongTypesReturnInvalidRequest() throws Exception {
        expectProblem(
                post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"),
                ApiErrorCode.INVALID_REQUEST,
                INVALID_BODY_DETAIL,
                "/api/v1/admin/products");

        expectProblem(
                post("/api/v1/admin/products").contentType(MediaType.APPLICATION_JSON),
                ApiErrorCode.INVALID_REQUEST,
                INVALID_BODY_DETAIL,
                "/api/v1/admin/products");

        MvcResult numericPrice = expectProblem(
                post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sku":"DSK-NUM-06","name":"Numeric Price Desk","price":649.00,"categoryId":"%s"}
                                """.formatted(CatalogFixtures.DESKS)),
                ApiErrorCode.INVALID_REQUEST,
                INVALID_BODY_DETAIL,
                "/api/v1/admin/products");
        assertThat(bodyOf(numericPrice)).doesNotContain("649.00", "DSK-NUM-06");
    }

    @Test
    void constrainedControllerParametersUseValidationFailed() throws Exception {
        MvcResult methodValidation = expectProblem(
                get("/api/v1/test/method-validation").param("count", "0"),
                ApiErrorCode.VALIDATION_FAILED,
                "One or more fields are invalid.",
                "/api/v1/test/method-validation");
        assertThat(JsonPath.<List<Map<String, Object>>>read(bodyOf(methodValidation), "$.errors"))
                .anySatisfy(error -> {
                    assertThat(error.get("field")).isEqualTo("count");
                    assertThat((String) error.get("message")).isNotBlank();
                });

        MvcResult validated = expectProblem(
                get("/api/v1/test/validated").param("count", "0"),
                ApiErrorCode.VALIDATION_FAILED,
                "One or more fields are invalid.",
                "/api/v1/test/validated");
        assertThat(JsonPath.<List<Map<String, Object>>>read(bodyOf(validated), "$.errors"))
                .anySatisfy(error -> {
                    assertThat(error.get("field")).isEqualTo("count");
                    assertThat((String) error.get("message")).isNotBlank();
                });
    }

    @Test
    void missingRequiredParametersReturnInvalidRequest() throws Exception {
        expectProblem(
                get("/api/v1/test/required-parameter"),
                ApiErrorCode.INVALID_REQUEST,
                "Required parameter 'q' is missing.",
                "/api/v1/test/required-parameter");
    }

    @Test
    void invalidQueryAndPathValuesReturnInvalidRequest() throws Exception {
        expectProblem(
                get("/api/v1/products").param("page", "-1"),
                ApiErrorCode.INVALID_REQUEST,
                "page must be zero or greater",
                "/api/v1/products");
        expectProblem(
                get("/api/v1/products").param("size", "6"),
                ApiErrorCode.INVALID_REQUEST,
                "size must be between 1 and 5",
                "/api/v1/products");
        expectProblem(
                get("/api/v1/products").param("sort", "stock"),
                ApiErrorCode.INVALID_REQUEST,
                "sort must be one of NAME_ASC, NAME_DESC, PRICE_ASC, PRICE_DESC",
                "/api/v1/products");
        expectProblem(
                get("/api/v1/products").param("search", "x".repeat(121)),
                ApiErrorCode.INVALID_REQUEST,
                "search must be at most 120 characters",
                "/api/v1/products");
        expectProblem(
                get("/api/v1/products").param("categoryId", "not-a-uuid"),
                ApiErrorCode.INVALID_REQUEST,
                "Parameter 'categoryId' has an invalid value.",
                "/api/v1/products");
        expectProblem(
                get("/api/v1/products").param("page", "many"),
                ApiErrorCode.INVALID_REQUEST,
                "Parameter 'page' has an invalid value.",
                "/api/v1/products");
        expectProblem(
                get("/api/v1/products/not-a-uuid"),
                ApiErrorCode.INVALID_REQUEST,
                "Parameter 'id' has an invalid value.",
                "/api/v1/products/not-a-uuid");
    }

    @Test
    void unknownCategoryAndInvalidProductUseTheirOwnCodes() throws Exception {
        UUID category = UUID.randomUUID();
        expectProblem(
                post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("DSK-UNK-06", "Unknown Category Desk", "100.00", category)),
                ApiErrorCode.UNKNOWN_CATEGORY,
                "category " + category + " does not exist",
                "/api/v1/admin/products");

        expectProblem(
                post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sku":"DSK-CTRL-06","name":"Desk\\u0007","price":"100.00","categoryId":"%s"}
                                """.formatted(CatalogFixtures.DESKS)),
                ApiErrorCode.INVALID_PRODUCT,
                "product name must not contain control characters",
                "/api/v1/admin/products");
    }

    @Test
    void missingProductsReturnNotFoundWithoutRevealingStatus() throws Exception {
        UUID missing = UUID.randomUUID();
        expectProblem(
                get("/api/v1/products/{id}", missing),
                ApiErrorCode.PRODUCT_NOT_FOUND,
                "product " + missing + " was not found",
                "/api/v1/products/" + missing);

        MvcResult draft = expectProblem(
                get("/api/v1/products/{id}", catalog.draftDesk().id()),
                ApiErrorCode.PRODUCT_NOT_FOUND,
                "product " + catalog.draftDesk().id() + " was not found",
                "/api/v1/products/" + catalog.draftDesk().id());
        assertThat(bodyOf(draft)).doesNotContain("DRAFT", "Corner Desk Draft", "DSK-CORNER-03");

        expectProblem(
                get("/api/v1/admin/products/{id}", missing),
                ApiErrorCode.PRODUCT_NOT_FOUND,
                "product " + missing + " was not found",
                "/api/v1/admin/products/" + missing);
    }

    @Test
    void duplicateSkuReturnsConflict() throws Exception {
        expectProblem(
                post("/api/v1/admin/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("DSK-CORNER-01", "Duplicate Desk", "100.00", CatalogFixtures.DESKS)),
                ApiErrorCode.SKU_CONFLICT,
                "SKU is already used by another product",
                "/api/v1/admin/products");
    }

    @Test
    void illegalStateChangesReturnConflict() throws Exception {
        UUID standing = catalog.standingDesk().id();
        expectProblem(
                post("/api/v1/admin/products/{id}/publish", standing),
                ApiErrorCode.PRODUCT_STATE_CONFLICT,
                "cannot change publication status from ACTIVE to ACTIVE",
                "/api/v1/admin/products/" + standing + "/publish");

        UUID archived = catalog.archivedChair().id();
        expectProblem(
                put("/api/v1/admin/products/{id}", archived)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody("DSK-ARC-06", "Edited Archive", "200.00", CatalogFixtures.DESKS)),
                ApiErrorCode.PRODUCT_STATE_CONFLICT,
                "an archived product cannot be edited",
                "/api/v1/admin/products/" + archived);

        UUID draft = catalog.draftDesk().id();
        expectProblem(
                post("/api/v1/admin/products/{id}/unpublish", draft),
                ApiErrorCode.PRODUCT_STATE_CONFLICT,
                "cannot change publication status from DRAFT to DRAFT",
                "/api/v1/admin/products/" + draft + "/unpublish");
    }

    @Test
    void unknownRoutesReturnRouteNotFound() throws Exception {
        expectProblem(
                get("/api/v1/nope"),
                ApiErrorCode.ROUTE_NOT_FOUND,
                "No endpoint matches this path.",
                "/api/v1/nope");
    }

    @Test
    void wrongMethodsReturnMethodNotAllowedWithAllow() throws Exception {
        MvcResult result = expectProblem(
                delete("/api/v1/products"),
                ApiErrorCode.METHOD_NOT_ALLOWED,
                "The HTTP method is not supported for this path.",
                "/api/v1/products");
        assertThat(result.getResponse().getHeader("Allow")).contains("GET");
    }

    @Test
    void unsupportedMediaTypesReturnProblemDetailsWithAccept() throws Exception {
        MvcResult result = expectProblem(
                post("/api/v1/admin/products")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("not json"),
                ApiErrorCode.UNSUPPORTED_MEDIA_TYPE,
                "The request Content-Type is not supported.",
                "/api/v1/admin/products");
        assertThat(result.getResponse().getHeader("Accept")).contains("application/json");
    }

    @Test
    void yamlIsForGeneratedDocsNotApiPayloads() throws Exception {
        expectProblem(
                get("/api/v1/products").accept(MediaType.valueOf("application/yaml")),
                ApiErrorCode.NOT_ACCEPTABLE,
                "No acceptable response representation is available.",
                "/api/v1/products");

        expectProblem(
                post("/api/v1/admin/products")
                        .contentType(MediaType.valueOf("application/yaml"))
                        .content("""
                                sku: DSK-YAML-06
                                name: YAML Desk
                                price: "10.00"
                                categoryId: "%s"
                                """.formatted(CatalogFixtures.DESKS)),
                ApiErrorCode.UNSUPPORTED_MEDIA_TYPE,
                "The request Content-Type is not supported.",
                "/api/v1/admin/products");
    }

    @Test
    void unacceptableRepresentationsReturnProblemDetails() throws Exception {
        expectProblem(
                get("/api/v1/products").accept(MediaType.APPLICATION_XML),
                ApiErrorCode.NOT_ACCEPTABLE,
                "No acceptable response representation is available.",
                "/api/v1/products");
    }

    @Test
    void successIsNeverLabeledAsAProblem() throws Exception {
        mockMvc.perform(get("/api/v1/products").header("Accept", "application/problem+json, application/json"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON));
        expectProblem(
                get("/api/v1/products").accept(MediaType.APPLICATION_PROBLEM_JSON),
                ApiErrorCode.NOT_ACCEPTABLE,
                "No acceptable response representation is available.",
                "/api/v1/products");
    }

    @Test
    void otherStandardClientErrorsKeepTheirStatusUnderRequestRejected() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/test/rejected"))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.type").value("urn:mycplus:problem:request-rejected"))
                .andExpect(jsonPath("$.title").value("Request rejected"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.detail").value("The request could not be processed."))
                .andExpect(jsonPath("$.instance").value("/api/v1/test/rejected"))
                .andExpect(jsonPath("$.code").value("REQUEST_REJECTED"))
                .andReturn();
        assertThat((String) JsonPath.read(bodyOf(result), "$.correlationId"))
                .isEqualTo(result.getResponse().getHeader("X-Correlation-ID"));
    }

    @Test
    void unexpectedFailuresReturnGenericInternalError() throws Exception {
        MvcResult result = expectProblem(
                get("/api/v1/test/explode"),
                ApiErrorCode.INTERNAL_ERROR,
                "An unexpected error occurred.",
                "/api/v1/test/explode");
        String body = bodyOf(result);
        assertThat(result.getResponse().getHeader("X-Correlation-ID")).isNotBlank();
        assertThat(body).doesNotContain(
                "IllegalStateException",
                "synthetic failure",
                "jdbc:mysql",
                "db.internal",
                "password",
                "not-a-real-secret",
                "at com.mycplus");
    }

    private MvcResult expectProblem(
            MockHttpServletRequestBuilder request, ApiErrorCode code, String detail, String instance)
            throws Exception {
        MvcResult result = mockMvc.perform(request)
                .andExpect(status().is(code.status().value()))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.type").value(code.type().toString()))
                .andExpect(jsonPath("$.title").value(code.title()))
                .andExpect(jsonPath("$.status").value(code.status().value()))
                .andExpect(jsonPath("$.detail").value(detail))
                .andExpect(jsonPath("$.instance").value(instance))
                .andExpect(jsonPath("$.code").value(code.code()))
                .andReturn();
        String body = bodyOf(result);
        assertThat((String) JsonPath.read(body, "$.correlationId"))
                .isEqualTo(result.getResponse().getHeader("X-Correlation-ID"));
        return result;
    }

    private static String bodyOf(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static String productBody(String sku, String name, String price, UUID categoryId) {
        return """
                {"sku":"%s","name":"%s","price":"%s","categoryId":"%s"}
                """.formatted(sku, name, price, categoryId);
    }
}
