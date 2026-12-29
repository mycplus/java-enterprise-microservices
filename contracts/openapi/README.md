# OpenAPI Contracts

`contracts/openapi/` holds the authored OpenAPI 3.1 contracts for the platform's HTTP APIs.
`product-service.yaml` is the contract for the current Product Service API. Each later service
adds its own file before implementing its slice.

## Authored contract and generated view

The committed YAML file is the reviewed agreement. The running service generates a second view
from its controllers, annotations and `OpenApiConfiguration`:

- `/v3/api-docs` returns the generated OpenAPI 3.1 JSON.
- `/v3/api-docs.yaml` returns the same document as YAML for documentation and tooling. It is not an
  API payload format.
- `/swagger-ui.html` redirects to the Swagger UI, which loads `/v3/api-docs`.

Only the `local` profile enables the generated document and Swagger UI. The default and `test`
profiles return 404 for both. Swagger UI is a local development aid; admin routes have no
authentication until Article 11.

The generated document is not the source of truth. `OpenApiConfiguration` adds the reviewed title,
version, Problem Details schema, shared error responses, the per-operation error list, correlation
headers and the create `Location` header. `ProblemDetails.code` is populated from the runtime
`ApiErrorCode` enum. The contract and generated document are compared in
`OpenApiContractTest`.

API request and response payloads use `application/json` only. Spring MVC would otherwise register
a YAML message converter because Jackson YAML support is on the classpath; `ApiMediaTypeConfiguration`
removes it. A request asking for `application/yaml` on an API route gets 406, and a YAML request body
gets 415. Both are documented error responses; runtime tests cover them.

## What the contract contains

The Product Service contract has eight paths and nine operations. It defines:

- Products, Categories and Admin products tags;
- unique operationIds, path and query parameters, and request/response media types;
- request and success response schemas for the four existing DTOs;
- an optional `X-Correlation-ID` request header with the same safe pattern as the filter;
- a required `X-Correlation-ID` response header on every success and error response;
- a required `Location` response header on create;
- shared `BadRequest`, `NotFound`, `Conflict`, `UnsupportedMediaType`, `NotAcceptable` and
  `InternalError` responses using `application/problem+json` and `ProblemDetails`;
- only the error statuses that each operation can return.

The `ProblemDetails` schema requires `type`, `title`, `status`, `detail`, `instance`, `code` and
`correlationId`. Its optional `errors` array holds field and message pairs. Its `code` enum lists
the current error catalog, including route, method and fallback codes that are not operation
responses. Wrong methods and unknown paths are documented in the info description, the contract
README and [the error catalog](../../docs/api/error-codes.md), not attached to an operation they do
not belong to.

Actuator health is excluded from the API contract. `/actuator/health` is an operational endpoint
with its own success representation.

## Comparison scope and limits

`OpenApiContractTest` fetches the running application's generated `/v3/api-docs` and projects both
documents onto the API surface:

- OpenAPI version, info title and info version;
- exact paths and methods, operationIds and operation tags;
- parameters by name and location, including required flags, type, format and enum;
- request body required flag, media types and schema structure;
- response statuses, media types, schema structure and header names, required flags and schema
  types;
- referenced component schemas, including required lists, properties, items, `$ref`s, enums and the
  full `ProblemDetails.code` enum.

It resolves shared response, parameter and header references before comparing. Schema references
are compared by component name; recursive schemas are not expanded indefinitely.

It deliberately ignores descriptions, summaries, examples, server URLs, schema length and range
constraints, operation order and tag order. It does not validate live response bodies against JSON
Schema. Runtime error tests cover the error envelope, statuses, codes, media types, correlation IDs
and leak checks; the existing API tests cover success bodies. Deeper contract testing, consumer
driven contracts and integration fixtures belong to Article 14.

The comparator also proves it can fail. Separate tests mutate paths, request fields, success
statuses, media types, error responses, response headers and the error-code enum and assert that
the difference is reported.

## Changing an API

1. Edit the contract first and check the change against
   [the versioning rule](../../docs/api/versioning.md).
2. Update the controllers, DTOs, advice, `ApiErrorCode` or `OpenApiConfiguration` as needed.
3. Update the error catalog and README when a code, path or behavior changes.
4. Run the comparing test and the full build from the repository root:

   ```bash
   ./mvnw -B -ntp -Dtest=OpenApiContractTest test
   ./mvnw -B -ntp verify
   ```

5. Repeat the contract comparison in a clean clone before handoff.

The comparison runs in the `test` profile. Its context enables the generated document with a test
property and keeps Swagger UI disabled. A developer can inspect the generated document locally:

```bash
./mvnw -B -ntp -pl services/product-service spring-boot:run -Dspring-boot.run.profiles=local
curl http://localhost:8080/v3/api-docs
curl -i 'http://localhost:8080/api/v1/products?size=101'
```

The second curl shows the documented `INVALID_REQUEST` Problem Details body for the bad page size.

## Files

- [product-service.yaml](product-service.yaml): the current Product Service contract.
- [Error codes](../../docs/api/error-codes.md): complete current catalog, envelope and log policy.
- [API versioning](../../docs/api/versioning.md): additive and breaking change rules.

No generated client is committed. No security scheme is declared because the admin routes are
still open and local only until Article 11.
