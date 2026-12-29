package com.mycplus.platform.product.contract;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Projects two OpenAPI documents onto the part of the API that clients can rely on and reports
 * the differences. Descriptions, examples and server addresses are left out.
 */
final class OpenApiContractComparator {

    private static final Set<String> METHODS = Set.of(
            "get", "put", "post", "delete", "patch", "head", "options", "trace");
    private static final List<String> SCHEMA_SCALARS = List.of(
            "type", "format", "pattern", "minLength", "maxLength", "minimum", "maximum", "default");

    private OpenApiContractComparator() {
    }

    static List<String> differences(Map<String, Object> contract, Map<String, Object> generated) {
        List<String> differences = new ArrayList<>();
        compare("", project(contract), project(generated), differences);
        return differences;
    }

    private static Map<String, Object> project(Map<String, Object> document) {
        Map<String, Object> result = new TreeMap<>();
        result.put("openapi", document.get("openapi"));
        Map<String, Object> info = mapOrEmpty(document.get("info"));
        Map<String, Object> infoProjection = new TreeMap<>();
        infoProjection.put("title", info.get("title"));
        infoProjection.put("version", info.get("version"));
        result.put("info", infoProjection);
        result.put("tags", tagNames(document.get("tags")));

        Set<String> schemaRefs = new TreeSet<>();
        result.put("paths", paths(document, schemaRefs));
        result.put("schemas", schemas(document, schemaRefs));
        return result;
    }

    private static Map<String, Object> paths(Map<String, Object> document, Set<String> schemaRefs) {
        Map<String, Object> result = new TreeMap<>();
        for (Map.Entry<String, Object> path : mapOrEmpty(document.get("paths")).entrySet()) {
            Map<String, Object> pathItem = mapOrEmpty(path.getValue());
            Map<String, Object> operations = new TreeMap<>();
            for (String method : METHODS) {
                if (pathItem.get(method) != null) {
                    operations.put(method, operation(document, mapOrEmpty(pathItem.get(method)), schemaRefs));
                }
            }
            result.put(path.getKey(), operations);
        }
        return result;
    }

    private static Map<String, Object> operation(
            Map<String, Object> document, Map<String, Object> operation, Set<String> schemaRefs) {
        Map<String, Object> result = new TreeMap<>();
        result.put("operationId", operation.get("operationId"));
        result.put("tags", sortedStrings(operation.get("tags")));

        Map<String, Object> parameters = new TreeMap<>();
        for (Object rawParameter : listOrEmpty(operation.get("parameters"))) {
            Map<String, Object> parameter = resolveReference(document, mapOrEmpty(rawParameter));
            String key = parameter.get("in") + ":" + parameter.get("name");
            Map<String, Object> parameterProjection = new TreeMap<>();
            parameterProjection.put("required", Boolean.TRUE.equals(parameter.get("required")));
            parameterProjection.put("schema", normalizeSchema(parameter.get("schema"), schemaRefs));
            parameters.put(key, parameterProjection);
        }
        result.put("parameters", parameters);

        if (operation.get("requestBody") != null) {
            Map<String, Object> body = resolveReference(document, mapOrEmpty(operation.get("requestBody")));
            Map<String, Object> bodyProjection = new TreeMap<>();
            bodyProjection.put("required", Boolean.TRUE.equals(body.get("required")));
            bodyProjection.put("content", content(body.get("content"), schemaRefs));
            result.put("requestBody", bodyProjection);
        }
        else {
            result.put("requestBody", null);
        }

        Map<String, Object> responses = new TreeMap<>();
        for (Map.Entry<String, Object> rawResponse : mapOrEmpty(operation.get("responses")).entrySet()) {
            Map<String, Object> responseReference = mapOrEmpty(rawResponse.getValue());
            Map<String, Object> response = resolveReference(document, responseReference);
            Map<String, Object> responseProjection = new TreeMap<>();
            if (responseReference.get("$ref") != null) {
                responseProjection.put("ref", responseReference.get("$ref"));
            }

            Map<String, Object> headers = new TreeMap<>();
            for (Map.Entry<String, Object> rawHeader : mapOrEmpty(response.get("headers")).entrySet()) {
                Map<String, Object> header = resolveReference(document, mapOrEmpty(rawHeader.getValue()));
                Map<String, Object> headerProjection = new TreeMap<>();
                headerProjection.put("required", Boolean.TRUE.equals(header.get("required")));
                headerProjection.put("schema", normalizeSchema(header.get("schema"), schemaRefs));
                headers.put(rawHeader.getKey(), headerProjection);
            }
            responseProjection.put("headers", headers);
            responseProjection.put("content", content(response.get("content"), schemaRefs));
            responses.put(rawResponse.getKey(), responseProjection);
        }
        result.put("responses", responses);
        return result;
    }

    private static Map<String, Object> content(Object rawContent, Set<String> schemaRefs) {
        Map<String, Object> result = new TreeMap<>();
        for (Map.Entry<String, Object> mediaType : mapOrEmpty(rawContent).entrySet()) {
            Map<String, Object> media = mapOrEmpty(mediaType.getValue());
            result.put(mediaType.getKey(), normalizeSchema(media.get("schema"), schemaRefs));
        }
        return result;
    }

    private static Map<String, Object> schemas(Map<String, Object> document, Set<String> initialRefs) {
        Map<String, Object> sourceSchemas = mapOrEmpty(mapOrEmpty(document.get("components")).get("schemas"));
        Map<String, Object> result = new TreeMap<>();
        Deque<String> pending = new ArrayDeque<>(initialRefs);
        Set<String> seen = new HashSet<>();
        while (!pending.isEmpty()) {
            String name = pending.removeFirst();
            if (!seen.add(name)) {
                continue;
            }
            Set<String> nestedRefs = new TreeSet<>();
            result.put(name, normalizeSchema(sourceSchemas.get(name), nestedRefs));
            for (String nested : nestedRefs) {
                if (!seen.contains(nested)) {
                    pending.addLast(nested);
                }
            }
        }
        return result;
    }

    private static Map<String, Object> normalizeSchema(Object rawSchema, Set<String> schemaRefs) {
        if (!(rawSchema instanceof Map<?, ?>)) {
            return null;
        }
        Map<String, Object> schema = asMap(rawSchema);
        Map<String, Object> result = new TreeMap<>();
        if (schema.get("$ref") != null) {
            String ref = String.valueOf(schema.get("$ref"));
            if (ref.startsWith("#/components/schemas/")) {
                schemaRefs.add(ref.substring("#/components/schemas/".length()));
            }
            result.put("$ref", ref);
            return result;
        }
        for (String key : SCHEMA_SCALARS) {
            Object value = schema.get(key);
            // Bean Validation's @Size(max) also writes minLength 0, which limits nothing.
            if (value != null && !(key.equals("minLength") && value.equals(0))) {
                result.put(key, value);
            }
        }
        if (schema.get("properties") != null) {
            Map<String, Object> properties = new TreeMap<>();
            for (Map.Entry<String, Object> property : mapOrEmpty(schema.get("properties")).entrySet()) {
                properties.put(property.getKey(), normalizeSchema(property.getValue(), schemaRefs));
            }
            result.put("properties", properties);
        }
        if (schema.get("items") != null) {
            result.put("items", normalizeSchema(schema.get("items"), schemaRefs));
        }
        if (schema.get("required") instanceof List<?>) {
            List<String> required = sortedStrings(schema.get("required"));
            if (!required.isEmpty()) {
                result.put("required", required);
            }
        }
        if (schema.get("enum") instanceof List<?>) {
            result.put("enum", sortedStrings(schema.get("enum")));
        }
        if (schema.get("additionalProperties") != null) {
            Object additional = schema.get("additionalProperties");
            result.put("additionalProperties",
                    additional instanceof Map<?, ?> ? normalizeSchema(additional, schemaRefs) : additional);
        }
        return result;
    }

    private static Map<String, Object> resolveReference(
            Map<String, Object> document, Map<String, Object> value) {
        Object rawRef = value.get("$ref");
        if (rawRef == null) {
            return value;
        }
        String ref = String.valueOf(rawRef);
        if (!ref.startsWith("#/")) {
            throw new IllegalArgumentException("Unsupported reference " + ref);
        }
        Object current = document;
        for (String part : ref.substring(2).split("/")) {
            String segment = part.replace("~1", "/").replace("~0", "~");
            current = mapOrEmpty(current).get(segment);
            if (current == null) {
                return new TreeMap<>(Map.of("$unresolved", ref));
            }
        }
        return current instanceof Map<?, ?> ? asMap(current) : new TreeMap<>(Map.of("$unresolved", ref));
    }

    private static void compare(String path, Object expected, Object actual, List<String> differences) {
        if (expected instanceof Map<?, ?> && actual instanceof Map<?, ?>) {
            Map<String, Object> expectedMap = asMap(expected);
            Map<String, Object> actualMap = asMap(actual);
            Set<String> keys = new TreeSet<>(expectedMap.keySet());
            keys.addAll(actualMap.keySet());
            for (String key : keys) {
                String childPath = path.isEmpty() ? key : path + "." + key;
                if (!expectedMap.containsKey(key)) {
                    differences.add(childPath + " is unexpected in generated");
                }
                else if (!actualMap.containsKey(key)) {
                    differences.add(childPath + " is missing from generated");
                }
                else {
                    compare(childPath, expectedMap.get(key), actualMap.get(key), differences);
                }
            }
            return;
        }
        if (!Objects.equals(expected, actual)) {
            differences.add(path + " differs: expected " + expected + ", got " + actual);
        }
    }

    private static List<String> tagNames(Object rawTags) {
        List<String> names = new ArrayList<>();
        for (Object rawTag : listOrEmpty(rawTags)) {
            Map<String, Object> tag = mapOrEmpty(rawTag);
            if (tag.get("name") != null) {
                names.add(String.valueOf(tag.get("name")));
            }
        }
        Collections.sort(names);
        return names;
    }

    private static List<String> sortedStrings(Object rawValues) {
        List<String> values = new ArrayList<>();
        for (Object value : listOrEmpty(rawValues)) {
            values.add(String.valueOf(value));
        }
        Collections.sort(values);
        return values;
    }

    private static List<?> listOrEmpty(Object value) {
        return value instanceof List<?> list ? list : List.of();
    }

    private static Map<String, Object> mapOrEmpty(Object value) {
        return value instanceof Map<?, ?> ? asMap(value) : new TreeMap<>();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        return (Map<String, Object>) value;
    }
}
