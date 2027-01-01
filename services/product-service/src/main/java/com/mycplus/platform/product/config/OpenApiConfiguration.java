package com.mycplus.platform.product.config;

import com.mycplus.platform.product.web.ApiErrorCode;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.OAuthFlows;
import io.swagger.v3.oas.models.security.Scopes;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The title, version and shared error contract that springdoc adds to the generated OpenAPI
 * document. The checked-in contract in {@code contracts/openapi/product-service.yaml} is the
 * reviewed source of truth; the generated document is the implementation view that drives
 * Swagger UI and is compared with it in tests.
 */
@Configuration(proxyBeanMethods = false)
@OpenAPIDefinition(info = @Info(
        title = "Product Service API",
        version = "1.2.0",
        description = "Read the public product catalog and manage products as an administrator. "
                + "Admin routes require an OAuth 2.0 access token with the ADMIN realm role. "
                + "Public catalog reads stay anonymous, but an invalid or expired bearer token "
                + "is rejected with 401 on any route. Errors use application/problem+json; "
                + "see docs/api/error-codes.md."))
class OpenApiConfiguration {

    private static final String PROBLEM_JSON = "application/problem+json";
    private static final String CORRELATION_HEADER = "X-Correlation-ID";

    private static final List<String> RESPONSE_SCHEMAS =
            List.of("ProductResponse", "ProductPageResponse", "CategoryNodeResponse");

    private static final Set<String> ADMIN_OPERATIONS = Set.of(
            "getAdminProduct",
            "createProduct",
            "updateProduct",
            "publishProduct",
            "unpublishProduct",
            "archiveProduct");

    private static final String KEYCLOAK_SCHEME = "keycloak";

    private static final Map<String, List<String>> OPERATION_ERRORS = Map.ofEntries(
            Map.entry("listProducts", List.of("400", "401", "406", "500", "503")),
            Map.entry("getProduct", List.of("400", "401", "404", "406", "500", "503")),
            Map.entry("listCategories", List.of("401", "406", "500", "503")),
            Map.entry("getAdminProduct", List.of("400", "401", "403", "404", "406", "500", "503")),
            Map.entry("createProduct", List.of("400", "401", "403", "406", "409", "415", "500", "503")),
            Map.entry("updateProduct", List.of("400", "401", "403", "404", "406", "409", "415", "500", "503")),
            Map.entry("publishProduct", List.of("400", "401", "403", "404", "406", "409", "500", "503")),
            Map.entry("unpublishProduct", List.of("400", "401", "403", "404", "406", "409", "500", "503")),
            Map.entry("archiveProduct", List.of("400", "401", "403", "404", "406", "409", "500", "503")));

    @Bean
    OpenApiCustomizer productServiceOpenApi() {
        return this::customize;
    }

    private void customize(OpenAPI openApi) {
        requireResponseFields(openApi);
        addProblemSchema(openApi);
        addSecurityScheme(openApi);
        addErrorResponses(openApi);
        for (PathItem pathItem : openApi.getPaths().values()) {
            for (Operation operation : pathItem.readOperations()) {
                customizeOperation(operation);
            }
        }
    }

    private static void customizeOperation(Operation operation) {
        String operationId = operation.getOperationId();
        ApiResponses responses = operation.getResponses();
        if (responses == null) {
            responses = new ApiResponses();
            operation.setResponses(responses);
        }
        for (ApiResponse response : responses.values()) {
            response.addHeaderObject(CORRELATION_HEADER, correlationHeader());
        }
        List<String> statuses = OPERATION_ERRORS.get(operationId);
        if (statuses == null) {
            throw new IllegalStateException("No documented errors for operation " + operationId);
        }
        for (String status : statuses) {
            responses.addApiResponse(
                    status, new ApiResponse().$ref("#/components/responses/" + responseName(status)));
        }
        if (ADMIN_OPERATIONS.contains(operationId)) {
            operation.setSecurity(List.of(
                    new SecurityRequirement().addList(KEYCLOAK_SCHEME, List.of("openid", "profile"))));
        }
        if ("createProduct".equals(operationId)) {
            ApiResponse created = responses.get("201");
            if (created == null) {
                throw new IllegalStateException("createProduct has no 201 response");
            }
            created.addHeaderObject("Location", new Header()
                    .description("Path of the created product.")
                    .required(true)
                    .schema(new StringSchema().format("uri")));
        }
        operation.addParametersItem(new Parameter()
                .name(CORRELATION_HEADER)
                .in("header")
                .required(false)
                .description("Optional caller-supplied correlation identifier; otherwise generated.")
                .schema(new StringSchema().pattern("^[A-Za-z0-9._:-]{1,64}$")));
    }

    private static String responseName(String status) {
        return switch (status) {
            case "400" -> "BadRequest";
            case "401" -> "Unauthorized";
            case "403" -> "Forbidden";
            case "404" -> "NotFound";
            case "406" -> "NotAcceptable";
            case "409" -> "Conflict";
            case "415" -> "UnsupportedMediaType";
            case "500" -> "InternalError";
            case "503" -> "LoginUnavailable";
            default -> throw new IllegalArgumentException("No shared response for status " + status);
        };
    }

    /**
     * Every response field is always sent, except {@code categoryName}, which stays optional in
     * the contract as an additive field for older clients.
     */
    private static void requireResponseFields(OpenAPI openApi) {
        for (String name : RESPONSE_SCHEMAS) {
            Schema<?> schema = openApi.getComponents().getSchemas().get(name);
            List<String> required = new ArrayList<>(schema.getProperties().keySet());
            if ("ProductResponse".equals(name)) {
                required.remove("categoryName");
            }
            schema.setRequired(List.copyOf(required));
        }
    }

    private static void addProblemSchema(OpenAPI openApi) {
        if (openApi.getComponents() == null) {
            openApi.setComponents(new Components());
        }
        openApi.getComponents().addSchemas("ProblemDetails", problemDetailsSchema());
    }

    private static void addSecurityScheme(OpenAPI openApi) {
        if (openApi.getComponents() == null) {
            openApi.setComponents(new Components());
        }
        openApi.getComponents().addSecuritySchemes(KEYCLOAK_SCHEME, new SecurityScheme()
                .type(SecurityScheme.Type.OAUTH2)
                .description("Keycloak public client mycplus-swagger. Authorization code with PKCE; "
                        + "the access token carries the mycplus-api audience and realm roles.")
                .flows(new OAuthFlows().authorizationCode(new OAuthFlow()
                        .authorizationUrl(
                                "http://localhost:8180/realms/mycplus/protocol/openid-connect/auth")
                        .tokenUrl(
                                "http://localhost:8180/realms/mycplus/protocol/openid-connect/token")
                        .scopes(new Scopes()
                                .addString("openid", "OpenID Connect")
                                .addString("profile", "Basic profile")))));
    }

    private static void addErrorResponses(OpenAPI openApi) {
        openApi.getComponents().addResponses("BadRequest", problemResponse(
                "The request is invalid. The code field identifies the failure."));
        openApi.getComponents().addResponses("Unauthorized", problemResponse(
                "Authentication is missing or the bearer token is invalid or expired.")
                .addHeaderObject("WWW-Authenticate", new Header()
                        .description("Bearer challenge.")
                        .required(true)
                        .schema(new StringSchema())));
        openApi.getComponents().addResponses("Forbidden", problemResponse(
                "The token is valid but does not grant access to this operation."));
        openApi.getComponents().addResponses("NotFound", problemResponse(
                "The product does not exist or is not visible."));
        openApi.getComponents().addResponses("Conflict", problemResponse(
                "The request conflicts with an existing SKU, the product's current state or "
                        + "another update to the same product."));
        openApi.getComponents().addResponses("UnsupportedMediaType", problemResponse(
                "The request Content-Type is not supported."));
        openApi.getComponents().addResponses("NotAcceptable", problemResponse(
                "No acceptable response representation is available."));
        openApi.getComponents().addResponses("InternalError", problemResponse(
                "An unexpected server error occurred. No internal details are returned."));
        openApi.getComponents().addResponses("LoginUnavailable", problemResponse(
                "The signing keys could not be loaded, so the token cannot be checked. Try again later."));
    }

    private static ApiResponse problemResponse(String description) {
        return new ApiResponse()
                .description(description)
                .content(new Content().addMediaType(PROBLEM_JSON,
                        new MediaType().schema(new Schema<>().$ref("#/components/schemas/ProblemDetails"))))
                .addHeaderObject(CORRELATION_HEADER, correlationHeader());
    }

    private static Header correlationHeader() {
        return new Header()
                .description("Correlation identifier, also present as correlationId in an error body.")
                .required(true)
                .schema(new StringSchema());
    }

    private static Schema<?> problemDetailsSchema() {
        ObjectSchema violation = new ObjectSchema();
        violation.setDescription("One field validation failure. Rejected values are never returned.");
        violation.addProperty("field", new StringSchema().description("Field path; global errors use _global."));
        violation.addProperty("message", new StringSchema().description("Human-readable validation message."));
        violation.setRequired(List.of("field", "message"));

        ArraySchema errors = new ArraySchema();
        errors.setDescription("Field validation failures, sorted by field and then message. "
                + "Present only for validation-failed responses.");
        errors.setItems(violation);

        StringSchema code = new StringSchema();
        code.setDescription("Stable machine-readable error code.");
        code.setEnum(Arrays.stream(ApiErrorCode.values()).map(ApiErrorCode::code).toList());

        ObjectSchema schema = new ObjectSchema();
        schema.setDescription("RFC 9457 Problem Details with stable code and correlationId extensions.");
        schema.addProperty("type", new StringSchema().format("uri")
                .description("Stable problem type URI: urn:mycplus:problem:<code-slug>."));
        schema.addProperty("title", new StringSchema().description("Short, stable summary for the problem type."));
        schema.addProperty("status", new IntegerSchema().format("int32").description("HTTP status code."));
        schema.addProperty("detail", new StringSchema()
                .description("Safe explanation for this occurrence; never an unexpected exception message."));
        schema.addProperty("instance", new StringSchema().format("uri").description("Request path for this occurrence."));
        schema.addProperty("code", code);
        schema.addProperty("correlationId", new StringSchema()
                .description("Same value as the X-Correlation-ID response header."));
        schema.addProperty("errors", errors);
        schema.setRequired(List.of("type", "title", "status", "detail", "instance", "code", "correlationId"));
        return schema;
    }
}
