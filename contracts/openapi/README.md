# OpenAPI Contracts

Each service has one OpenAPI 3.1 file here, written by hand and reviewed like code. So far there is one,
[product-service.yaml](product-service.yaml).

The current contract is `1.1.0`. It adds the optional `categoryName` response field and the
`PRODUCT_VERSION_CONFLICT` error code to the v1 API.

The running service can also generate a document from its controllers. In the `local` profile it is at
`/v3/api-docs`, and Swagger UI at `/swagger-ui.html` displays it. The other profiles return 404 for both.
The file in this folder decides what is right. The generated document shows what the code does.

## What the test compares

`OpenApiContractTest` starts the service, reads the generated document and reports every difference from
the file:

- paths, methods, operation ids and tags
- parameters, request bodies, statuses, media types and headers
- schemas, with required fields, enums, patterns, limits and defaults

It ignores descriptions, examples and server addresses. It does not check real responses. The error tests
do that for errors and the API tests for products and categories.

The list of error statuses for each operation is written twice, in the file and in `OpenApiConfiguration`.
The test finds a difference between the two, but not an error status that both of them forgot.

Health checks, unknown paths and wrong methods do not belong to an operation, so they are not in the
file. [API error codes](../../docs/api/error-codes.md) covers the errors.

## Changing an API

1. Look up the change in the [versioning rule](../../docs/api/versioning.md).
2. Edit the contract, then the code. If an error code is new, add it to the
   [error codes](../../docs/api/error-codes.md) as well.
3. Run `./mvnw -B -ntp -Dtest=OpenApiContractTest test`. The message names each place that differs.
