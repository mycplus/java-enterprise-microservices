# API Versioning Rule

This rule applies to the HTTP APIs in the platform. Product Service is the first service with a
published contract; the same rule applies when later services add theirs.

## Path major version

The major version is a path segment: `/api/v1/products`, `/api/v1/admin/products`. Headers, query
parameters and media types do not select the major version. A path major is visible in logs,
caches, routing rules and generated documentation, and it does not depend on content negotiation.

The contract version in `info.version` is semantic and aligned to the path major:

| Change | Path | Contract `info.version` | Contract file |
|---|---|---|---|
| Additive change within v1 | stays `/api/v1` | bump minor, for example `1.1.0` | update `product-service.yaml` |
| Documentation or example only | stays `/api/v1` | bump patch, for example `1.0.1` | update `product-service.yaml` |
| Breaking change | `/api/v2` | `2.0.0` | add `product-service-v2.yaml`; keep the v1 file while v1 is served |

The contract version is separate from the Maven artifact version. Product Service's current contract
is `1.2.0`; its Maven artifact version is `0.0.1-SNAPSHOT`. Version `1.1.0` added the optional
`categoryName` response field and the `PRODUCT_VERSION_CONFLICT` error code. MariaDB sorts the names,
so accented names can move in the list: Éclair comes before Zebra. The contract never promised an exact
alphabet, so that stayed in v1.

Version `1.2.0` documents the login added in Article 11. Admin product routes require an access token
with the `ADMIN` realm role, and their `401` and `403` responses use the shared Problem Details format.
Public catalog reads remain anonymous. A supplied invalid or expired bearer token is rejected with
`401` even on a public operation, because the resource-server filter validates a bearer token before
authorization; an anonymous request still needs no token. The contract documents that `401` too. When the
keys cannot be loaded from Keycloak, a request with a token gets `503` and the code `LOGIN_UNAVAILABLE`.

User Service has its own contract, [`user-service.yaml`](../../contracts/openapi/user-service.yaml),
at version `1.0.0`. It requires `CUSTOMER` for its `/api/v1/users/me/**` operations and derives the
profile from the token subject.

Inventory Service has its own contract, [`inventory-service.yaml`](../../contracts/openapi/inventory-service.yaml),
at version `1.0.0`. `GET /api/v1/inventory/{productId}/availability` is anonymous and returns only
whether stock is available. The `/api/v1/admin/inventory/**` operations require `ADMIN`; exact counts
and the audit trail are admin-only. Reservations and releases have no HTTP route in this article, so
they are not part of the contract. The same Problem Details format, error `code` values, correlation
header and `LOGIN_UNAVAILABLE` response apply.

## Additive changes that stay in v1

- A new endpoint under `/api/v1`.
- A new optional request parameter whose default preserves current behavior.
- A new optional response field. Clients must ignore unknown response fields.
- A new value for a request-only enum, such as a new `sort` value, while existing values keep their
  behavior.
- A new error code whose HTTP status is already part of the operation's behavior and whose meaning
  does not change an existing code. Clients must treat `code` as an opaque value and handle
  unknown codes by HTTP status rather than an exhaustive switch.
- Clarifying descriptions, examples or documentation without changing behavior.

Additive changes update the contract and the generated documentation together. Additive changes do
not reuse or alter an existing `operationId`, error code or type URI.

## Breaking changes that need a new major version

- Removing or renaming a path, operation, parameter, response field or error code.
- Changing the type, format, requiredness or meaning of an existing field or parameter.
- Adding a new required request field or parameter, or making an optional one required.
- Changing an existing success status code or the default behavior of an optional parameter.
- Tightening validation so that input accepted by v1 becomes invalid.
- Adding a value to a response enum, such as `ProductResponse.status`, that v1 clients may not
  understand.
- Changing authentication or authorization requirements in a way that rejects requests v1 accepted.

### Approved exception: admin product routes in v1

The rule above makes a new login requirement a breaking change. The admin product routes are an
approved exception. The Product Service contract has said since Article 05 that those routes have no
authentication until Article 11, and the owner confirmed the exception for Article 11. They stay at
`/api/v1/admin/products` and the contract moves to `1.2.0`.

The exception is limited to the routes that announced the change in advance. Adding a login
requirement to a route that did not announce it still needs a new major version. Public catalog reads
stay anonymous. The `401` answer for a supplied but invalid or expired bearer token is a consequence
of validating that token, not a new requirement for anonymous clients.

When a breaking change is approved, create `/api/v2` and a new contract file named
`product-service-v2.yaml` (or the matching service name). Keep the v1 route and contract available
while clients migrate. The old contract stays as it was; it is not edited to describe v2 behavior.
The API Gateway, when it arrives in Article 15, routes each path major to the service that serves
it.

## Operation ids and error codes

`operationId` values are stable because a client may generate code from the contract. A renamed
operation needs a new major version or a new operation with the old one kept for migration.

Error `code` and `type` values, their HTTP statuses and their meanings are part of the contract.
The full catalog is in [error-codes.md](error-codes.md). Adding a new error code to an existing
operation is a minor change under the client rule above. Removing a code, changing a type URI, or
changing a code's status or meaning is breaking.

[OpenAPI contracts](../../contracts/openapi/README.md) lists the steps for a change.
