package com.mycplus.platform.inventory.web;

import com.mycplus.platform.inventory.support.InventoryTestConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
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
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks the generated Inventory Service document against the reviewed contract. It compares the
 * client-visible surface (paths, operations, responses, security) rather than descriptions or
 * schema prose; the checked-in file carries the reviewed wording.
 */
@SpringBootTest(properties = "springdoc.api-docs.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(InventoryTestConfiguration.class)
class InventoryOpenApiTest {

    private static final Set<String> METHODS =
            Set.of("get", "put", "post", "delete", "patch", "head", "options", "trace");
    private static final YAMLMapper YAML = YAMLMapper.builder().build();
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {
    };

    @Autowired
    private MockMvc mockMvc;

    @Test
    void generatedDocumentMatchesTheReviewedContract() throws Exception {
        MvcResult result = mockMvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        org.springframework.http.MediaType.parseMediaType("application/vnd.oai.openapi")))
                .andReturn();
        Map<String, Object> generated = YAML.readValue(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8), MAP);
        Map<String, Object> contract = YAML.readValue(contractPath().toFile(), MAP);

        assertThat(surface(generated)).isEqualTo(surface(contract));
        assertThat(map(map(contract.get("components")).get("securitySchemes")).keySet())
                .containsExactly("keycloak");
    }

    private static Map<String, Object> surface(Map<String, Object> document) {
        Map<String, Object> result = new TreeMap<>();
        Map<String, Object> info = map(document.get("info"));
        result.put("title", info.get("title"));
        result.put("version", info.get("version"));
        result.put("paths", paths(document));
        result.put("schemas", schemaNames(document));
        return result;
    }

    private static Map<String, Object> paths(Map<String, Object> document) {
        Map<String, Object> result = new TreeMap<>();
        for (Map.Entry<String, Object> path : map(document.get("paths")).entrySet()) {
            Map<String, Object> operations = new TreeMap<>();
            for (Map.Entry<String, Object> method : map(path.getValue()).entrySet()) {
                if (!METHODS.contains(method.getKey())) {
                    continue;
                }
                Map<String, Object> operation = map(method.getValue());
                Map<String, Object> view = new TreeMap<>();
                view.put("operationId", operation.get("operationId"));
                view.put("responses", new TreeSet<>(map(operation.get("responses")).keySet()));
                view.put("security", operation.get("security"));
                operations.put(method.getKey(), view);
            }
            result.put(path.getKey(), operations);
        }
        return result;
    }

    private static List<String> schemaNames(Map<String, Object> document) {
        return map(map(document.get("components")).get("schemas")).keySet().stream().sorted().toList();
    }

    private static Path contractPath() {
        Path current = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (current != null) {
            Path candidate = current.resolve("contracts/openapi/inventory-service.yaml");
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
            current = current.getParent();
        }
        throw new IllegalStateException(
                "contracts/openapi/inventory-service.yaml was not found above " + System.getProperty("user.dir"));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }
}
