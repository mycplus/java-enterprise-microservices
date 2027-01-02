# Permission Matrix

Who may call which route, and what the answer is when they may not. The rules live in the three
`SecurityConfiguration` classes; `ProductSecurityTest`, `UserProfileSecurityTest`, `UserAddressApiTest`
and `InventorySecurityTest` check them.

## Routes

| Route | No token | `CUSTOMER` | `ADMIN` |
|---|---|---|---|
| `GET /api/v1/products/**`, `GET /api/v1/categories/**` | Yes | Yes | Yes |
| `GET /api/v1/inventory/*/availability` | Yes | Yes | Yes |
| `/api/v1/admin/**`, any method | 401 | 403 | Yes |
| `/api/v1/users/me/**`, any method | 401 | Own data only | 403 |
| `/actuator/health/**` | Yes | Yes | Yes |
| Swagger UI and `/v3/api-docs/**`, `local` profile only | Yes | Yes | Yes |
| Anything else | 401 | 403 | 403 |

- `ADMIN` does not include `CUSTOMER`. Someone who needs both gets both roles in Keycloak.
- A token that is sent is always checked. An expired token gets 401 even on the public product list or
  the inventory availability route, so a client that only reads should send no token.
- "Anything else" includes misspelled paths and closed Actuator endpoints. Under a prefix that has a rule, a
  path without a controller is a normal 404 `ROUTE_NOT_FOUND`.
- A write outside `/api/` without a token gets 403, because Spring Security's CSRF check answers first. No
  such route exists today.

## What makes a token valid

| Check | Rule |
|---|---|
| Signature | RS256, with a key from the realm's key set |
| Issuer | `http://localhost:8180/realms/mycplus` exactly |
| Audience | contains `mycplus-api`. An ID token does not have it, so it cannot be used as an access token |
| Time | `exp` and `nbf`, with 60 seconds of tolerance |
| Subject | present. User Service only, because it finds the profile by it |

Roles come only from `realm_access.roles`. Other claims, scopes and headers such as `X-User-Id` give nobody
a role. A token without roles is valid and gets 403.

## Whose data

User Service has no user id in any path or body. It takes the subject from the token, finds the profile, and
looks up addresses by profile and address id together. An address of another customer and an address that
never existed give the same 404 `ADDRESS_NOT_FOUND`.

Admin product routes are not limited by owner: any `ADMIN` may change any product.

Inventory has one public route, which returns only `productId` and `available`. Exact counts and every
stock change stay under `/api/v1/admin/inventory/**`; any `ADMIN` may change any stock row. Reserving
and releasing stock are application methods with no HTTP route yet, so no role can call them over HTTP.

## Reading a refusal

| Answer | Meaning |
|---|---|
| 401, `Bearer realm="mycplus"` | No token was sent |
| 401 with `error="invalid_token"` | The token was refused: expired, wrong issuer or audience, or a bad signature |
| 403 `ACCESS_DENIED` | The token is fine, the role is not |
| 503 `LOGIN_UNAVAILABLE` | The service could not load the keys from Keycloak, so it cannot check any token |

All four use the Problem Details format from [API Error Codes](../api/error-codes.md). A role that is added or
removed in Keycloak counts from the next access token. An access token lives five minutes.

Service-to-service tokens come in Article 13. See also the [threat model](threat-model.md).
