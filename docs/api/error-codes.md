# API Error Codes

Product Service and User Service answer every error with
[Problem Details (RFC 9457)](https://www.rfc-editor.org/rfc/rfc9457.html) and the content type
`application/problem+json`.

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
    {"field": "name", "message": "must not be blank"},
    {"field": "sku", "message": "must be uppercase letters and digits, in groups joined by hyphens"}
  ]
}
```

All members are always present, except `errors`, which comes only with `VALIDATION_FAILED`. `type` is the
code in lowercase after `urn:mycplus:problem:`. It is a name and not a web address. `instance` is the path
without the query string. A client should decide by `code`, and by the status when it does not know the code.

## Codes

| Code | Status | Log level | When |
|---|---:|---|---|
| `VALIDATION_FAILED` | 400 | DEBUG | A field of the request body breaks a rule |
| `INVALID_REQUEST` | 400 | DEBUG | The JSON can't be read, or a parameter is missing, has the wrong type or is outside its limits |
| `UNKNOWN_CATEGORY` | 400 | DEBUG | The body names a category that does not exist |
| `INVALID_PRODUCT` | 400 | DEBUG | The fields are fine one by one, but `Product` refuses them, for example a control character in the name |
| `PRODUCT_NOT_FOUND` | 404 | DEBUG | No such product. A draft or archived product gets the same answer on the public route |
| `ROUTE_NOT_FOUND` | 404 | DEBUG | No endpoint has this path |
| `METHOD_NOT_ALLOWED` | 405 | DEBUG | The path exists, but not with this method. `Allow` lists the methods that work |
| `NOT_ACCEPTABLE` | 406 | DEBUG | The client does not accept JSON |
| `SKU_CONFLICT` | 409 | INFO | Another product has this SKU |
| `PRODUCT_STATE_CONFLICT` | 409 | INFO | The product's status does not allow the change |
| `PRODUCT_VERSION_CONFLICT` | 409 | INFO | Another request changed the product after this one loaded it |
| `UNAUTHENTICATED` | 401 | DEBUG | Authentication is missing, or the bearer token is invalid or expired |
| `ACCESS_DENIED` | 403 | DEBUG | The token is valid but its role does not allow this operation |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | DEBUG | The body is not `application/json`. `Accept` names the type that works |
| `REQUEST_REJECTED` | other 4xx | DEBUG | Any other client error Spring reports. No route uses it today |
| `INTERNAL_ERROR` | 500 | ERROR | Everything else |

The enum `ApiErrorCode` holds this list, and the contract has to contain the same codes.

## User Service codes

User Service keeps the same error shape and adds these codes:

| Code | Status | Log level | When |
|---|---:|---|---|
| `UNAUTHENTICATED` | 401 | DEBUG | No bearer token, or the issuer, audience, signature, timestamp or subject is not accepted |
| `ACCESS_DENIED` | 403 | DEBUG | A valid token does not have the `CUSTOMER` role for `/api/v1/users/me/**` |
| `VALIDATION_FAILED` | 400 | DEBUG | A profile or address field breaks a rule |
| `INVALID_REQUEST` | 400 | DEBUG | The JSON cannot be read, or a path id is not a UUID |
| `PROFILE_NOT_FOUND` | 404 | DEBUG | The caller has no profile yet. A GET never creates one |
| `ADDRESS_NOT_FOUND` | 404 | DEBUG | The address does not exist for this caller, including an address owned by another customer |
| `ROUTE_NOT_FOUND` | 404 | DEBUG | No endpoint has this path (the security filter denies unknown paths before MVC) |
| `METHOD_NOT_ALLOWED` | 405 | DEBUG | The path exists, but not with this method |
| `NOT_ACCEPTABLE` | 406 | DEBUG | The client does not accept JSON |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | DEBUG | The body is not `application/json` |
| `REQUEST_REJECTED` | other 4xx | DEBUG | Any other client error Spring reports |
| `INTERNAL_ERROR` | 500 | ERROR | Everything else |

The two 404 codes do not disclose who owns a row. An address that belongs to another customer and an
address that never existed produce the same status, code, title and detail pattern:
`address <addressId> was not found`.

## What an error may say

- An error never repeats a value the client sent, except an id and the path.
- The detail of `INTERNAL_ERROR` is always "An unexpected error occurred." The exception goes to the
  server log with its message and stack trace, so do not put a password in an exception message.
- An application exception that becomes a 4xx answer needs a message written for the client.
- The log line has the code, status, path and correlation id. It has no body, header or parameter value.

## Correlation id

A client may send `X-Correlation-ID` with 1 to 64 letters, digits, dots, underscores, colons or hyphens. The
service creates a UUID when the header is missing or has other characters. The id is in the response
header, in the error body and in the log.

## Authentication and authorization errors

Requests rejected by Spring Security never reach a controller. Both services use an
`AuthenticationEntryPoint` and an `AccessDeniedHandler` that write the same Problem Details body,
with `type`, `title`, `status`, `detail`, `instance`, `code` and `correlationId`, and the
`X-Correlation-ID` response header. The body contains no token, claim, header value or exception
message.

- A missing token on a protected route is `401` with `WWW-Authenticate: Bearer realm="mycplus"` and
  code `UNAUTHENTICATED`.
- An invalid or expired bearer token is `401` with
  `WWW-Authenticate: Bearer realm="mycplus", error="invalid_token"`.
- A valid token whose role is not allowed is `403` with code `ACCESS_DENIED` (or `403` for another
  denied operation). No bearer challenge is sent for a role denial.
- A bearer token is validated before authorization. An invalid or expired token therefore gets `401`
  even on a public operation, while a request without a bearer token continues anonymously.
- Unknown paths and actuator endpoints that are not exposed are denied before MVC: an anonymous
  caller gets `401` and a caller with a valid token gets `403`. They do not get `ROUTE_NOT_FOUND`.
  A valid token lacking the required role likewise gets `403` before MVC.
- A role change in Keycloak takes effect when the next access token is issued. This project does not
  check token revocation or introspection, and it does not claim instant revocation.

Some requests still never reach the Problem Details filters or handler:

- Tomcat refuses a malformed request, such as an invalid path, with its own HTML page.
- `TRACE` and a direct call to `/error` get Spring Boot's default body.
