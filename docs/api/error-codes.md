# API Error Codes

Product Service answers every error from Spring MVC with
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
| `UNSUPPORTED_MEDIA_TYPE` | 415 | DEBUG | The body is not `application/json`. `Accept` names the type that works |
| `REQUEST_REJECTED` | other 4xx | DEBUG | Any other client error Spring reports. No route uses it today |
| `INTERNAL_ERROR` | 500 | ERROR | Everything else |

The enum `ApiErrorCode` holds this list, and the contract has to contain the same codes.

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

## Errors in another format

Some requests never reach the handler:

- Tomcat refuses a malformed request, such as an invalid path, with its own HTML page.
- `TRACE` and a direct call to `/error` get Spring Boot's default body.

Article 11 adds login. Its 401 and 403 answers come from a filter, so they need their own step to use this
format.
