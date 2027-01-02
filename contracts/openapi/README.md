# OpenAPI Contracts

Each service has one OpenAPI 3.1 file here, written by hand and reviewed like code. There are three:
[product-service.yaml](product-service.yaml), [user-service.yaml](user-service.yaml) and
[inventory-service.yaml](inventory-service.yaml).

The Product Service contract is `1.2.0`. It adds the login introduced in Article 11: admin product
operations require an OAuth 2.0 access token with the `ADMIN` realm role, public operations stay
anonymous, and `401` and `403` are part of the error contract. The User Service contract is `1.0.0`;
its operations require `CUSTOMER`, and it uses the same Problem Details and security scheme shape.
The Inventory Service contract is `1.0.0`. Its public availability route is anonymous and answers only
`productId` and `available`; admin stock routes require `ADMIN`; the same Problem Details, correlation
header and `LOGIN_UNAVAILABLE` response are part of the contract. Reservations are application methods,
so they have no operation in the file.
The admin-route exception to the version rule is recorded in
[API versioning](../../docs/api/versioning.md).

Each running service can also generate a document from its controllers. In the `local` profile it is at
`/v3/api-docs`, and Swagger UI at `/swagger-ui.html` displays it. The other profiles return 404 for both.
The file in this folder decides what is right. The generated document shows what the code does.

## What the test compares

`OpenApiContractTest` starts Product Service, reads the generated document and reports every difference
from the file:

- paths, methods, operation ids and tags
- parameters, request bodies, statuses, media types and headers
- schemas, with required fields, enums, patterns, limits and defaults

It ignores descriptions, examples and server addresses. The Swagger test checks the OAuth 2.0 scheme
and the admin security requirement in the generated document. `UserOpenApiTest` compares the User
Service paths, operation ids, statuses, security requirements and schema names with its contract; it
does not compare schema prose. `InventoryOpenApiTest` does the same for Inventory Service. None of these
tests checks real responses. The error tests do that for errors and the API tests for products,
categories, profiles, addresses and stock.

The list of error statuses for each operation is written twice, in the file and in `OpenApiConfiguration`.
The test finds a difference between the two, but not an error status that both of them forgot.

Health checks, unknown paths and wrong methods do not belong to an operation, so they are not in the
file. [API error codes](../../docs/api/error-codes.md) covers the errors.

## Changing an API

1. Look up the change in the [versioning rule](../../docs/api/versioning.md).
2. Edit the contract, then the code. If an error code is new, add it to the
   [error codes](../../docs/api/error-codes.md) as well.
3. Run `./mvnw -B -ntp -Dtest=OpenApiContractTest,UserOpenApiTest,InventoryOpenApiTest test`. The
   message names each place that differs.
