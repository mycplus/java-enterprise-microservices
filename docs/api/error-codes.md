# API Error Codes

Product Service returns [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457.html) Problem Details for
failures handled by Spring MVC. This page is the complete error catalog and the shared rules for
Product Service. The reviewed contract is
[product-service.yaml](../../contracts/openapi/product-service.yaml); the generated local view is
`/v3/api-docs`, with Swagger UI at `/swagger-ui.html`.

The admin routes have no authentication until Article 11. Use them only on your own machine.
Swagger UI and the generated API document are available only in the `local` profile.

## Response shape

Every error uses `Content-Type: application/problem+json`, including when the request asks for a
different representation. RFC 9457 allows the standard members to be omitted; this API always sends
all five plus its extensions. The body is a flat JSON object:

| Member | Required | Meaning |
|---|---|---|
| `type` | yes | Stable problem type URI: `urn:mycplus:problem:<kebab-slug>`. A URN is used because no public documentation host exists for these types. |
| `title` | yes | Short, stable summary for the type. |
| `status` | yes | HTTP status code. |
| `detail` | yes | Safe explanation for this occurrence. Application messages are written for clients; unexpected failures use a fixed sentence. |
| `instance` | yes | Request path, without the query string. |
| `code` | yes | Stable uppercase machine code. The value is the enum name. |
| `correlationId` | yes | Same value as the `X-Correlation-ID` response header. |
| `errors` | no | Field failures. Present only for `VALIDATION_FAILED`. Each item has `field` and `message`. |

Example validation response, with the correlation ID matching the response header:

```json
{
  "type": "urn:mycplus:problem:validation-failed",
  "title": "Validation failed",
  "status": 400,
  "detail": "One or more fields are invalid.",
  "instance": "/api/v1/admin/products",
  "code": "VALIDATION_FAILED",
  "correlationId": "ad65173b-580a-4860-9805-5a049af90c96",
  "errors": [
    {"field": "sku", "message": "must match \"[A-Z0-9]+(?:-[A-Z0-9]+)*\""},
    {"field": "sku", "message": "must not be blank"},
    {"field": "sku", "message": "size must be between 3 and 24"}
  ]
}
```

JSON object member order is not meaningful. The `errors` items are deduplicated and sorted by
`field`, then `message`. Rejected values are never echoed. Global object errors use the field name
`_global`. No error body includes a Java exception class, stack trace, SQL, internal host name or
secret.

## Correlation ID

Send an optional `X-Correlation-ID` header on any request. A value is accepted when it matches
`[A-Za-z0-9._:-]{1,64}`. A missing, empty, oversized or unsafe value is replaced with a generated
UUID; the request is not rejected. The resolved value is returned on every response, including
successes, redirects and errors. For an error it is also the `correlationId` member, so a client
and an operator can quote the same value. The filter puts it in SLF4J MDC as `correlationId` for
the request. Log output format and redaction are owned by Article 21.

## Error catalog

The `ApiErrorCode` enum is the single runtime catalog. Its values also populate the
`ProblemDetails.code` enum in generated OpenAPI.

| Code | Status | Title | Type URI | Log level | Raised by |
|---|---:|---|---|---|---|
| `VALIDATION_FAILED` | 400 | Validation failed | `urn:mycplus:problem:validation-failed` | DEBUG | Bean Validation on an `@Valid` request body (`MethodArgumentNotValidException`), constrained controller parameters without `@Validated` (`HandlerMethodValidationException`), or a method on a `@Validated` controller (`ConstraintViolationException`). Detail is `One or more fields are invalid.` |
| `INVALID_REQUEST` | 400 | Invalid request | `urn:mycplus:problem:invalid-request` | DEBUG | Missing, malformed or wrong-type JSON; invalid UUID or numeric parameter; a controller paging, sort or search rule (`InvalidRequestException`); a missing required request parameter. Detail names the rule or parameter without echoing the rejected value. |
| `UNKNOWN_CATEGORY` | 400 | Unknown category | `urn:mycplus:problem:unknown-category` | DEBUG | `CategoryNotFoundException` from an admin create or update. Detail is the application message with the category id. |
| `INVALID_PRODUCT` | 400 | Invalid product | `urn:mycplus:problem:invalid-product` | DEBUG | `InvalidProductException` when a value passes the request DTO but the domain or mapper rejects it, such as a control character in a name. |
| `PRODUCT_NOT_FOUND` | 404 | Product not found | `urn:mycplus:problem:product-not-found` | DEBUG | `ProductNotFoundException` from a public read with no active product, or an admin operation on a missing id. The same detail is used for missing, draft and archived public reads: `product <id> was not found`. |
| `ROUTE_NOT_FOUND` | 404 | Route not found | `urn:mycplus:problem:route-not-found` | DEBUG | `NoResourceFoundException` or `NoHandlerFoundException` for an unmatched path. Detail is `No endpoint matches this path.` |
| `METHOD_NOT_ALLOWED` | 405 | Method not allowed | `urn:mycplus:problem:method-not-allowed` | DEBUG | `HttpRequestMethodNotSupportedException`. The `Allow` response header is preserved. |
| `NOT_ACCEPTABLE` | 406 | Not acceptable | `urn:mycplus:problem:not-acceptable` | DEBUG | `HttpMediaTypeNotAcceptableException` when no requested representation can be produced. The `Accept` response header lists representations the endpoint can produce. |
| `SKU_CONFLICT` | 409 | SKU conflict | `urn:mycplus:problem:sku-conflict` | INFO | `SkuConflictException` from the repository's unique-SKU rule. Detail is `SKU is already used by another product` and does not reveal the owning product. |
| `PRODUCT_STATE_CONFLICT` | 409 | Product state conflict | `urn:mycplus:problem:product-state-conflict` | INFO | `ProductStateException` for an archived edit or an illegal or repeated status action. Detail is the safe application message. |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | Unsupported media type | `urn:mycplus:problem:unsupported-media-type` | DEBUG | `HttpMediaTypeNotSupportedException`. The `Accept` response header lists accepted media types. |
| `REQUEST_REJECTED` | other 4xx | Request rejected | `urn:mycplus:problem:request-rejected` | DEBUG | Safety net for any other standard MVC client error that reaches the advice. It keeps the original 4xx status. No current operation is expected to use it. |
| `INTERNAL_ERROR` | 500 | Internal server error | `urn:mycplus:problem:internal-error` | ERROR | Any other exception. Detail is always `An unexpected error occurred.` The exception and stack trace are logged on the server only. |

The type URI is `urn:mycplus:problem:` plus the kebab-case slug shown in the table. The type and code
are one-to-one. Changing an existing code or type, or its meaning, is a breaking API change. See
[API versioning](versioning.md).

`METHOD_NOT_ALLOWED`, `ROUTE_NOT_FOUND` and `REQUEST_REJECTED` are not tied to a named operation in
the contract. Their codes are still listed in the `ProblemDetails.code` enum and they are covered by
runtime tests. Wrong methods and unknown paths are not failures of a named operation that would
have matched a different method or path. Unsupported media types are attached to the operations
that consume a request body.

## Validation errors

Validation failures use `VALIDATION_FAILED` and add an `errors` array:

- `MethodArgumentNotValidException` covers an `@Valid` request body. Field errors and object errors
  from the binding result are included.
- `HandlerMethodValidationException` covers constrained controller parameters, such as a
  `@RequestParam @Min(1) int count`, when the controller is not annotated with `@Validated`.
- `ConstraintViolationException` covers method validation through a `@Validated` controller.
- The `field` value is the request field name or dotted path. For method validation, the parameter
  name is used; the method prefix is removed for a `ConstraintViolationException`. Object-level or
  cross-parameter errors use `_global`.
- `message` is a short constraint message. Rejected values, argument values and stack details are
  excluded. The array is sorted and duplicate pairs are removed.

The request DTO remains the first validation guard; the domain is the final guard. A value that
passes the DTO and is rejected by the domain uses `INVALID_PRODUCT` instead.

## Runtime media types

API request and response payloads use `application/json` only. `/v3/api-docs.yaml` is a generated
document for readers and tooling, not an alternative representation of an API resource. The general
YAML HTTP message converter that arrives with Jackson YAML support is removed from Spring MVC by
`ApiMediaTypeConfiguration`, so an API route cannot silently accept or return an undocumented YAML
payload. A request that asks for `application/yaml` on an API route gets `NOT_ACCEPTABLE` (406); a
YAML request body gets `UNSUPPORTED_MEDIA_TYPE` (415). The generated YAML document endpoint still
works because springdoc returns its bytes directly.

## Logging policy

The advice logs the code, HTTP status, request path and correlation ID at the level in the table.
Client-caused errors are DEBUG, conflicts are INFO, and unexpected failures are ERROR with the
throwable attached. The log message for an unexpected failure does not include the exception
message; the stack trace is attached for an operator, and that throwable can contain the exception
message. The handler itself never logs request bodies, request headers or rejected values. Do not
put secrets in exception messages that can reach an ERROR log; log redaction and shipping are owned
by Article 21.

Applications must keep 4xx detail messages client-safe. A new application exception that maps to a
4xx code needs a message written for clients; an unexpected exception must fall through to
`INTERNAL_ERROR` with the fixed detail. The structured log format, log shipping and deeper
redaction rules are owned by Article 21.

## Boundaries

- This envelope covers failures that reach Spring MVC: controllers, application and domain
  exceptions, binding, validation, routing, HTTP method and media type errors, and unknown
  exceptions. A malformed HTTP request rejected by Tomcat, a connection failure, or an exception
  thrown before DispatcherServlet is outside this handler.
- `/actuator/health` is an operational success endpoint and is not part of the API contract. Its
  response shape is not Problem Details.
- The admin routes remain unauthenticated until Article 11. When security is added, authentication
  and authorization failures must use the same Problem Details envelope; that work is owned by
  Article 11.
- This page describes the Product Service catalog. Later services must add their own codes to their
  contracts and catalogs without changing existing meanings.

## Related documents

- [OpenAPI contract](../../contracts/openapi/product-service.yaml)
- [Contract notes](../../contracts/openapi/README.md)
- [API versioning rule](versioning.md)
- [RFC 9457: Problem Details for HTTP APIs](https://www.rfc-editor.org/rfc/rfc9457.html)
- [Spring Framework 7.1 error responses](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html)
