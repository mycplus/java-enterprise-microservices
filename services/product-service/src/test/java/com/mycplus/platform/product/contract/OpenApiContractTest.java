package com.mycplus.platform.product.contract;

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
import tools.jackson.core.type.TypeReference;
import tools.jackson.dataformat.yaml.YAMLMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Compares the running application's generated OpenAPI document with the reviewed contract.
 *
 * <p>The test profile enables API docs for this context. Swagger UI stays disabled through the
 * base configuration. The comparison projection and its limits live in
 * {@link OpenApiContractComparator}.
 */
@SpringBootTest(properties = "springdoc.api-docs.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(CatalogTestConfiguration.class)
class OpenApiContractTest {

    private static final YAMLMapper YAML = YAMLMapper.builder().build();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    @Autowired
    private MockMvc mockMvc;

    @Test
    void generatedOpenApiDocumentMatchesTheCheckedInContract() throws Exception {
        List<String> differences = OpenApiContractComparator.differences(contract(), generated());
        assertThat(differences).as("contract differences").isEmpty();
    }

    @Test
    void comparisonDetectsAnAddedPathAndARenamedRequestField() throws Exception {
        Map<String, Object> generated = generated();
        Map<String, Object> paths = map(generated.get("paths"));
        paths.put("/api/v1/admin/products/{id}/restore",
                map(paths.get("/api/v1/admin/products/{id}/publish")));

        Map<String, Object> schemas = map(map(generated.get("components")).get("schemas"));
        Map<String, Object> properties = map(map(schemas.get("ProductRequest")).get("properties"));
        properties.put("stockKeepingUnit", properties.remove("sku"));

        List<String> differences = OpenApiContractComparator.differences(contract(), generated);
        assertThat(differences).anyMatch(value -> value.contains("paths") && value.contains("restore"));
        assertThat(differences).anyMatch(value ->
                value.contains("schemas.ProductRequest.properties") && value.contains("stockKeepingUnit"));
    }

    @Test
    void comparisonDetectsAChangedSuccessStatusAndMediaType() throws Exception {
        Map<String, Object> generated = generated();
        Map<String, Object> create = map(map(generated.get("paths")).get("/api/v1/admin/products"));
        Map<String, Object> responses = map(map(create.get("post")).get("responses"));
        responses.put("200", responses.remove("201"));

        Map<String, Object> list = map(map(generated.get("paths")).get("/api/v1/products"));
        Map<String, Object> listResponses = map(map(list.get("get")).get("responses"));
        Map<String, Object> content = map(map(listResponses.get("200")).get("content"));
        content.put("application/xml", content.remove("application/json"));

        List<String> differences = OpenApiContractComparator.differences(contract(), generated);
        assertThat(differences).anyMatch(value ->
                value.contains("/api/v1/admin/products.post.responses.200"));
        assertThat(differences).anyMatch(value ->
                value.contains("/api/v1/products.get.responses.200.content.application/xml"));
    }

    @Test
    void comparisonDetectsARemovedErrorResponseAndCorrelationHeader() throws Exception {
        Map<String, Object> generated = generated();
        Map<String, Object> update = map(map(generated.get("paths")).get("/api/v1/admin/products/{id}"));
        map(map(update.get("put")).get("responses")).remove("409");

        Map<String, Object> list = map(map(generated.get("paths")).get("/api/v1/products"));
        map(map(map(list.get("get")).get("responses")).get("200")).remove("headers");

        List<String> differences = OpenApiContractComparator.differences(contract(), generated);
        assertThat(differences).anyMatch(value ->
                value.contains("/api/v1/admin/products/{id}.put.responses.409"));
        assertThat(differences).anyMatch(value ->
                value.contains("/api/v1/products.get.responses.200.headers"));
    }

    @Test
    void comparisonDetectsATighterLimit() throws Exception {
        Map<String, Object> generated = generated();
        Map<String, Object> schemas = map(map(generated.get("components")).get("schemas"));
        map(map(map(schemas.get("ProductRequest")).get("properties")).get("name")).put("maxLength", 80);

        List<String> differences = OpenApiContractComparator.differences(contract(), generated);
        assertThat(differences)
                .containsExactly("schemas.ProductRequest.properties.name.maxLength differs: expected 120, got 80");
    }

    @Test
    void comparisonDetectsAChangedErrorCodeEnum() throws Exception {
        Map<String, Object> generated = generated();
        Map<String, Object> schemas = map(map(generated.get("components")).get("schemas"));
        Map<String, Object> problemCode = map(map(map(schemas.get("ProblemDetails")).get("properties")).get("code"));
        List<Object> values = new java.util.ArrayList<>(castList(problemCode.get("enum")));
        values.remove("INTERNAL_ERROR");
        problemCode.put("enum", values);

        List<String> differences = OpenApiContractComparator.differences(contract(), generated);
        assertThat(differences).anyMatch(value ->
                value.contains("ProblemDetails.properties.code.enum") && value.contains("INTERNAL_ERROR"));
    }

    @Test
    void comparisonDetectsAWrongSharedErrorReference() throws Exception {
        Map<String, Object> generated = generated();
        Map<String, Object> create = map(map(generated.get("paths")).get("/api/v1/admin/products"));
        Map<String, Object> responses = map(map(create.get("post")).get("responses"));
        map(responses.get("400")).put("$ref", "#/components/responses/InternalError");

        List<String> differences = OpenApiContractComparator.differences(contract(), generated);
        assertThat(differences).anyMatch(value ->
                value.contains("/api/v1/admin/products.post.responses.400.ref")
                        && value.contains("InternalError"));
    }

    private Map<String, Object> generated() throws Exception {
        MvcResult result = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();
        return YAML.readValue(result.getResponse().getContentAsString(StandardCharsets.UTF_8), MAP_TYPE);
    }

    private static Map<String, Object> contract() throws Exception {
        return YAML.readValue(contractPath().toFile(), MAP_TYPE);
    }

    private static Path contractPath() {
        Path current = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (current != null) {
            Path candidate = current.resolve("contracts/openapi/product-service.yaml");
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
            current = current.getParent();
        }
        throw new IllegalStateException(
                "contracts/openapi/product-service.yaml was not found above " + System.getProperty("user.dir"));
    }

    private static Map<String, Object> map(Object value) {
        return mapOrEmpty(value);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> mapOrEmpty(Object value) {
        return value instanceof Map<?, ?> ? (Map<String, Object>) value : new java.util.TreeMap<>();
    }

    @SuppressWarnings("unchecked")
    private static List<Object> castList(Object value) {
        return (List<Object>) value;
    }
}
