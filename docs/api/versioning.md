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
is `1.0.0`; its Maven artifact version is `0.0.1-SNAPSHOT`.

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

## Changing the contract

1. Edit the contract first and review the change against this rule.
2. Update the controller, DTOs, advice, `ApiErrorCode` or OpenAPI customizer to match.
3. Update the error catalog, README or versioning note when behavior or taxonomy changes.
4. Run `./mvnw -B -ntp verify`. The `OpenApiContractTest` compares the generated `/v3/api-docs`
   with the checked-in contract and fails when they drift.
5. Update runtime error tests when a new failure path or code is added.

The generated `/v3/api-docs` and Swagger UI are the implementation view, not the source of truth.
The authored file in `contracts/openapi/` is the reviewed agreement. The comparison checks the
structural API surface; deeper contract and integration testing belongs to Article 14.

## Current scope

All current routes are `/api/v1`. There is no `/api/v2` route and no deprecation header or media
type versioning. Product Service is local only; its admin routes have no authentication until
Article 11. This rule does not claim a production gateway or a published external API.
