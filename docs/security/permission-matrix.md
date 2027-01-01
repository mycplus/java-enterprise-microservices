# Permission Matrix

This matrix defines who may call the Product Service and User Service HTTP APIs in Article 11 of the series. It covers the public catalog, customer profile and address operations, product administration, health, local API documentation and the default deny rules. The rules follow the security configuration and controllers in the repository.

## Scope and audience

The two services are OAuth 2.0 resource servers. They validate access tokens issued by Keycloak 26.8.4 and enforce a role per route. They also enforce ownership of the caller's profile and addresses. There is no API Gateway at this stage; clients call the loopback ports directly. Service-to-service tokens, the Gateway, TLS and host names, Vault, fine-grained OAuth scopes, MFA and social login, and Kubernetes are later work. Article references in this document point to later work; they do not claim that work here.

Both services are stateless and no login flow creates a session. The CSRF matcher requires a token only
for an unsafe request that carries a `JSESSIONID` cookie, and Spring Security exempts requests carrying a
bearer token from CSRF. No normal API call needs a CSRF token. An unsafe request with a session cookie and
no bearer token gets 403 `ACCESS_DENIED` before authorization; the default session-backed CSRF token
repository may create an HTTP session to store its token while rejecting that request. A cookie-free
unsafe request without a token still gets 401 from the resource-server entry point.

The admin login requirement is the recorded v1 exception in [API Versioning Rule](../api/versioning.md). Product Service's contract is 1.2.0; User Service's contract is 1.0.0. The full error catalog is in [API Error Codes](../api/error-codes.md).

## Identity provider settings

Keycloak 26.8.4 is the only issuer. The local Compose stack imports `infra/keycloak/mycplus-realm.json` with `start-dev --import-realm`.

| Setting | Value in this stage |
|---|---|
| Realm and roles | `mycplus`; realm roles `CUSTOMER` and `ADMIN` |
| Public issuer | `http://localhost:8180/realms/mycplus` |
| JWK set | Compose: `http://keycloak:8080/realms/mycplus/protocol/openid-connect/certs`. Local Maven default: `http://localhost:8180/realms/mycplus/protocol/openid-connect/certs`. Both services set `issuer-uri` and `jwk-set-uri` explicitly. |
| Client | `mycplus-swagger`; public client; Authorization Code flow with PKCE S256; no implicit flow, no direct access grants, no service account and no client secret |
| Redirect URIs | `http://localhost:8080/swagger-ui/oauth2-redirect.html` and `http://localhost:8081/swagger-ui/oauth2-redirect.html`, exact, no wildcards |
| Web origins | `http://localhost:8080` and `http://localhost:8081`, exact |
| Audience | `mycplus-api` is added to access tokens only. ID tokens do not receive it. |
| Access token lifetime | Not overridden in the realm file; Keycloak's default of 5 minutes applies |
| Demo users | `customer` with `CUSTOMER`; `admin` with `ADMIN`. Their passwords come from environment values; the realm file contains placeholders. |
| Keycloak bootstrap admin | Separate from the demo `admin` user. Configured only through `KC_BOOTSTRAP_ADMIN_USERNAME` and `KC_BOOTSTRAP_ADMIN_PASSWORD` in Compose; not in the realm file. |
| Registration and reset | Self-registration and password reset are disabled. The realm ships the two demo users. |
| Scopes | Swagger UI requests `openid` and `profile`. Services do not enforce `scope` or `scp`; fine-grained OAuth scopes are not part of this stage. |

Keycloak runs in development mode over HTTP for local use. Production needs TLS and proper host names, which arrive with the Gateway in Article 15. Use `localhost`, not `127.0.0.1`, for Swagger sign-in; the redirect URIs and web origins are exact. See [Data Ownership and Schemas](../architecture/data-ownership.md) for the User Service data boundary and the MariaDB compatibility note.

## Roles and route rules

- Authorities come only from `realm_access.roles` in the validated access token. `CUSTOMER` maps to `ROLE_CUSTOMER`, `ADMIN` maps to `ROLE_ADMIN`, and every other value is ignored. Missing or malformed `realm_access` produces no authorities. A `roles`, `scope` or `scp` claim, a request header or a request body field never grants a role.
- Product Service permits anonymous health checks and GET requests for the public catalog. It requires `ADMIN` for every `/api/v1/admin/**` request. Health and the local Swagger paths are permitted; every other request is denied.
- User Service permits anonymous health checks and the local Swagger paths. It requires `CUSTOMER` for `/api/v1/users/me` and `/api/v1/users/me/**`. Every other request is denied.
- Route checks are independent and there is no role hierarchy. `ADMIN` does not imply `CUSTOMER`: an ADMIN-only token gets 403 on `/api/v1/users/me`. A person who needs both route families needs both realm roles.
- A path that matches no rule is denied by the catch-all, anonymously with 401 and with any valid token with 403. The public catalog rule is GET only; another method on those paths matches no permit rule and falls to the catch-all.
- Swagger and OpenAPI paths are permitted in every profile, but springdoc is enabled only in the local profile. Outside the local profile they return 404 `ROUTE_NOT_FOUND`.

## Permission matrix

`Yes` means the request is allowed, with no bearer token for `Anonymous` or with an accepted token otherwise. `No (401)` means there is no bearer token or the bearer token was rejected. `No (403)` means the token was accepted but lacks the required role. "Own" is scoped by the token subject. The `Future SERVICE` column is a forward look: no service client or service token exists in Article 11; Article 13 adds service credentials for internal routes. A token for another audience fails the audience check with 401.

| Action or resource | Anonymous | CUSTOMER | ADMIN | Future SERVICE |
|---|---|---|---|---|
| `GET /api/v1/products` (list, search, filter and page; `ACTIVE` products only) | Yes | Yes | Yes | Not yet; no service client in this stage |
| `GET /api/v1/products/{id}` (detail; `ACTIVE` only; other states get 404 `PRODUCT_NOT_FOUND`) | Yes | Yes | Yes | Not yet; no service client in this stage |
| `GET /api/v1/categories` (category tree) | Yes | Yes | Yes | Not yet; no service client in this stage |
| `GET /api/v1/admin/products/{id}` (read any product state, including draft and archived) | No (401) | No (403) | Yes | No; admin routes use administrator tokens |
| `POST /api/v1/admin/products`, `PUT /api/v1/admin/products/{id}` (create and update) | No (401) | No (403) | Yes | No |
| `POST /api/v1/admin/products/{id}/publish`, `POST /api/v1/admin/products/{id}/unpublish`, `POST /api/v1/admin/products/{id}/archive` (state changes) | No (401) | No (403) | Yes | No |
| `GET /api/v1/users/me` | No (401) | Own profile only: 200, or 404 `PROFILE_NOT_FOUND` when no profile exists; never creates one | No (403 for an ADMIN-only token) | No; `/me` routes use customer tokens |
| `PUT /api/v1/users/me` (upsert) | No (401) | Own profile only: 200 and creates or updates | No (403 for an ADMIN-only token) | No |
| `GET /api/v1/users/me/addresses` | No (401) | Own addresses only: 200, or 404 `PROFILE_NOT_FOUND` when the caller has no profile | No (403 for an ADMIN-only token) | No |
| `POST /api/v1/users/me/addresses` | No (401) | Own profile only: 201 with `Location`; 404 `PROFILE_NOT_FOUND` when no profile exists; `default: true` sets the default pointer | No (403 for an ADMIN-only token) | No |
| `GET /api/v1/users/me/addresses/{addressId}` | No (401) | Own address only: 200; foreign or unknown address gets 404 `ADDRESS_NOT_FOUND` | No (403 for an ADMIN-only token) | No |
| `PUT /api/v1/users/me/addresses/{addressId}` (update only) | No (401) | Own address only: 200; foreign or unknown address gets 404 `ADDRESS_NOT_FOUND`; never creates | No (403 for an ADMIN-only token) | No |
| `DELETE /api/v1/users/me/addresses/{addressId}` | No (401) | Own address only: 204; foreign or unknown address gets 404 `ADDRESS_NOT_FOUND`; deleting the default clears the pointer | No (403 for an ADMIN-only token) | No |
| Swagger UI and OpenAPI documents (`/swagger-ui.html`, `/swagger-ui/**`, `/v3/api-docs`, `/v3/api-docs.yaml`, `/v3/api-docs/**`, `/webjars/**`) | Yes, local profile only | Yes, local profile only | Yes, local profile only | Not applicable |
| Health: `/actuator/health` and `/actuator/health/**` (liveness and readiness) | Yes, status only | Yes | Yes | Not applicable |
| Other actuator paths, for example `/actuator/env` | No (401) | No (403) | No (403) | No (403 for a valid token) |
| Unknown routes outside the rules above, for example `/api/v1/nope` | No (401) | No (403) | No (403) | No (403 for a valid token) |
| `/internal/**` (not implemented; the service-only API arrives in Article 13) | No (401) | No (403) | No (403) | Future only: a service token with its target audience and narrow scope (Article 13) |

Notes:

- Unknown routes outside the rules are denied before MVC: 401 anonymously, 403 with a valid token. A path that matches a role rule is authorized first; if no handler exists, MVC returns 404 `ROUTE_NOT_FOUND`. For example, an ADMIN request to an unmapped `/api/v1/admin/...` path is 404, while `/api/v1/nope` is denied by the catch-all.
- The Product Service public rule matches GET on `/api/v1/products/**` and `/api/v1/categories/**`; only the three public endpoints listed above have handlers. A GET under one of those permitted prefixes with no handler returns 404 `ROUTE_NOT_FOUND`.
- The `ADMIN` rule covers every path under `/api/v1/admin/**`, including future admin resources. Product Service has no admin handler other than the product routes listed above.
- Health shows status only (`show-details: never`). Only the health endpoint is exposed; actuator discovery is disabled.
- Swagger and OpenAPI are local-only. Outside the local profile springdoc is disabled, and the permitted documentation paths return 404 `ROUTE_NOT_FOUND`.
- A public product request for a draft or archived product gets the same 404 `PRODUCT_NOT_FOUND` as a missing product.

## Authentication checks

Both services set `issuer-uri` and `jwk-set-uri` explicitly. Startup does not call Keycloak discovery, and the token issuer is always the public URL even when the keys come from the internal Compose address. The decoder is pinned to RS256.

| Check | Product Service | User Service | Failure result |
|---|---|---|---|
| Algorithm and key | RS256 only; keys from the configured JWK set; the signature is verified before claims are trusted | Same | 401 |
| Issuer | Exact `http://localhost:8180/realms/mycplus` | Same | 401 |
| Audience | `aud` must contain `mycplus-api`; ID tokens do not carry it | Same | 401 |
| Timestamps | `exp` and `nbf` with 60 seconds of clock skew | Same | 401 when outside the skew |
| Subject | Not required; no decision uses `sub` | Nonblank `sub` required and used to find the profile | User Service: 401 |
| Realm roles | Only `CUSTOMER` and `ADMIN` from `realm_access.roles` become authorities; other values are ignored | Same | A valid token with no required role gets 403; missing or malformed roles yield no authorities |
| Route role | `ADMIN` for `/api/v1/admin/**`; public catalog and health need no role | `CUSTOMER` for `/api/v1/users/me/**` | 403 |
| Ownership | Not applicable; admin product access is role-wide | Subject maps to one profile; addresses are read by profile id and address id; the default pointer is changed only for an owned address | 404 `PROFILE_NOT_FOUND` or `ADDRESS_NOT_FOUND` |
| Scopes | Not checked | Not checked | No effect; audience, role and ownership decide |

The decoders use Spring Security's default validator chain, which also rejects a JWT whose `typ` header is present and is not `JWT`. Wrong-key and key-retrieval failures become an invalid bearer token (401) rather than a server error; the token is never logged.

## Status outcomes and error codes

401 and 403 are written by security handlers before MVC. Both services return `application/problem+json` with `type`, `title`, `status`, `detail`, `instance`, `code` and `correlationId`, and the response carries `X-Correlation-ID`. The body contains no token, claim, request header or exception text.

A missing token on a protected route produces this shape:

```json
{
  "type": "urn:mycplus:problem:unauthenticated",
  "title": "Authentication required",
  "status": 401,
  "detail": "A valid bearer token is required.",
  "instance": "/api/v1/users/me",
  "code": "UNAUTHENTICATED",
  "correlationId": "51b0f4c2-7f2f-4d65-8f0e-2a7c1a3b9d10"
}
```

The 401 response carries `WWW-Authenticate: Bearer realm="mycplus"` when no bearer token was supplied and `WWW-Authenticate: Bearer realm="mycplus", error="invalid_token"` when a bearer token was supplied and rejected. A 403 response carries no `WWW-Authenticate`.

| Code | Status | Services | When in this stage |
|---|---:|---|---|
| `UNAUTHENTICATED` | 401 | Both | No bearer token; malformed, expired beyond the skew, wrong issuer, wrong audience, wrong key or `alg:none` token; missing subject at User Service; invalid token on a public route |
| `ACCESS_DENIED` | 403 | Both | Valid token lacks the route role; ADMIN-only on `/me`; CUSTOMER on admin; valid token on an unmatched route or unexposed actuator |
| `PROFILE_NOT_FOUND` | 404 | User | GET `/me` or an address operation before the caller has a profile; PUT `/me` creates instead |
| `ADDRESS_NOT_FOUND` | 404 | User | GET, PUT or DELETE on an address that does not exist or belongs to another profile; the same answer in both cases |
| `VALIDATION_FAILED` | 400 | Both | A request field breaks a validation rule; `errors` lists the field and message pairs |
| `INVALID_REQUEST` | 400 | Both | Malformed JSON or a parameter or path id with the wrong shape, for example a non-UUID address id |
| `ROUTE_NOT_FOUND` | 404 | Both | A path permitted by security reaches MVC with no handler, for example documentation paths when springdoc is off or an unmapped path under a role rule |
| `PRODUCT_NOT_FOUND` | 404 | Product | Product missing; also a draft or archived product on a public route |

Other codes, including 405 `METHOD_NOT_ALLOWED`, 406 `NOT_ACCEPTABLE`, 409 conflicts, 415 `UNSUPPORTED_MEDIA_TYPE` and 500 `INTERNAL_ERROR`, are request, state or server outcomes rather than access decisions. The complete list is in [API Error Codes](../api/error-codes.md).

## How to read a denial

1. Start with the status and `code`, not with the `detail`. The response header and body carry the same `correlationId`; include it in a report.
2. `401 UNAUTHENTICATED`: the service has no accepted token. Use the challenge to tell a missing token (`Bearer realm="mycplus"`) from a rejected one (`error="invalid_token"`). For User Service, a token with a blank subject is also rejected. On a public route, remove the stale bearer token instead of retrying with it.
3. `403 ACCESS_DENIED`: the token was accepted, but its realm roles do not satisfy the route. Typical causes are a CUSTOMER token on `/api/v1/admin/**`, an ADMIN-only token on `/api/v1/users/me`, a token with no mapped role, or a valid token on an unmatched route. Role changes take effect on the next access token; an old token keeps its roles until it expires.
4. `404` after a valid role: at User Service this means the caller's own profile is absent (`PROFILE_NOT_FOUND`) or the address is absent or not owned (`ADDRESS_NOT_FOUND`). It is not confirmation about another user's data. For an address, foreign and unknown cases have the same status, code, title and detail pattern. At Product Service, 404 `PRODUCT_NOT_FOUND` on a public route hides draft and archived products.
5. `400` or `415`: the request shape, media type or identifier is invalid, not the login. Fix the request; a new token will not change the result.
6. Do not put an access token in an issue report. Use the correlation id and the request time.

## Bearer tokens on public routes

Public catalog reads, health and local documentation need no token, but they still validate a bearer token when one is present. The resource-server filter runs before authorization, so an invalid or expired `Authorization: Bearer ...` header on any route, including a public route, returns 401 `UNAUTHENTICATED` with `error="invalid_token"`. A valid token is accepted and the route stays public.

This is why an expired token gets 401 on `/api/v1/products` while an anonymous request to the same URL gets 200. A client that holds a stale token should omit the `Authorization` header for anonymous reads. Health with an expired token is also 401; without a token it is open.

## Identity, ownership and default addresses

- Identity comes only from the validated token `sub`. The User Service API has no user id, subject, profile id or role in a path or body; the only id in its paths is the caller's address id. `GET` never creates a profile. `PUT /api/v1/users/me` upserts by the unique `keycloak_subject` with one MariaDB `INSERT ... ON DUPLICATE KEY UPDATE` and returns 200. Two first writes cannot race a read-then-insert into a 500 or a duplicate row.
- Address queries are scoped by the caller's profile and the address id. `POST` creates only when the profile exists. `PUT` updates only and never creates. Foreign and unknown addresses both return 404 `ADDRESS_NOT_FOUND` with the detail pattern `address <addressId> was not found`; GET and DELETE behave the same way.
- `default: true` on create or update sets `default_address_id`. An omitted `default` on update keeps the current choice. `default: false` clears it only when that address is the current default. A foreign or unknown address cannot change the pointer because the ownership lookup returns 404 first. Deleting the default address clears the pointer in the same transaction. Only an owned address can be the default.
- User Service owns `customer_profile` and `customer_address` in `user_db`. The unique `keycloak_subject` links a profile to one Keycloak subject. The default-address foreign key proves the address row exists; the service transaction proves it belongs to the same profile. No password, role or Keycloak session is stored. Keycloak owns `keycloak_db`; no application service reads it. See [Data Ownership and Schemas](../architecture/data-ownership.md).
- An ADMIN-only token gets 403 on `/me`. An account that needs both route families carries both `CUSTOMER` and `ADMIN`.

## Runtime and compatibility

The stack is for local development. Keycloak runs `start-dev` over HTTP, and Compose publishes the service, Keycloak and MariaDB ports on `127.0.0.1`. Production needs TLS and proper host names (Article 15); service-to-service tokens (Article 13), Vault (Article 26) and Kubernetes (Article 25) are later. Access tokens use Keycloak's default 5-minute lifetime. Services do not introspect tokens or check revocation, so role and user changes apply when a new access token is issued; an existing token remains accepted until it expires, with up to 60 seconds of skew. No instant revocation is claimed.

Keycloak 26.8.4 lists MariaDB 11.8, 11.4, 10.11 and 10.6 as supported. The project uses MariaDB 12.3.4 locally. The owner accepted testing this combination for local development. It is not officially supported by Keycloak, and local use does not make it a supported configuration. Production should use a supported version unless the risk is accepted with evidence.

## Related documents

- [Threat Model](threat-model.md)
- [API Versioning Rule](../api/versioning.md)
- [API Error Codes](../api/error-codes.md)
- [Data Ownership and Schemas](../architecture/data-ownership.md)
- [Project README](../../README.md) for the local stack and Swagger sign-in
