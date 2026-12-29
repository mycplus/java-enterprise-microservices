# Article 06: Source Manifest

*OpenAPI and Error Handling in Spring Boot: Swagger UI, Contracts and Problem Details*

The article uses the planned tag `article-06`, which does not exist yet. The tag cannot contain its own
commit hash; the commit and Release are recorded on `main` after the Claude audit, merge and tag.

| Item | Value |
|---|---|
| Branch | `article/06-openapi-error-handling` |
| Pull request | [pull request 16](https://github.com/mycplus/java-enterprise-microservices/pull/16) |
| Base | `c13bbb9f38986bfbb479b9ed6ef67c3edcecede1` on `main`, 2026-12-29 |
| Planned tag | `article-06` (not created at DRAFT_READY) |
| Planned article URL | https://www.mycplus.com/programming/java/spring-boot-openapi-error-handling/ (404 at check) |
| Previous article | [Article 05](https://www.mycplus.com/programming/java/spring-boot-rest-api/) uses tag `article-05-v1.1` |

## Code shown in the article

| Subject | File | Lines |
|---|---|---|
| The `getProduct` contract slice | `contracts/openapi/product-service.yaml` | 92 to 114 |
| The shared Problem Details builder and response | `services/product-service/src/main/java/com/mycplus/platform/product/web/ApiExceptionHandler.java` | 269 to 294 |
| The correlation filter | `services/product-service/src/main/java/com/mycplus/platform/product/web/CorrelationIdFilter.java` | 36 to 56 |
| Contract comparison and one drift case | `services/product-service/src/test/java/com/mycplus/platform/product/contract/OpenApiContractTest.java` | 47 to 68 |

## Linked but not quoted in full

| Subject | File |
|---|---|
| Generated OpenAPI configuration and customizer | `services/product-service/src/main/java/com/mycplus/platform/product/config/OpenApiConfiguration.java` |
| Contract notes and comparison limits | `contracts/openapi/README.md` |
| Error catalog and log policy | `docs/api/error-codes.md` |
| API versioning rule | `docs/api/versioning.md` |
| Default-error failure demo | `services/product-service/src/test/java/com/mycplus/article06/naive/NaiveErrorFailureDemoTest.java` (lines 29 to 88) |

The terminal outputs in the opening and error sections come from the local run recorded in
`_work/article06-final-http.txt`; the output correlation IDs and timestamps vary per run. The default-error
JSON and HTML excerpts come from the Article 05 application captured before the handler changed, recorded
in `_work/article06-before-errors.txt`; the two failure-demo tests now pin the same behavior in a test-only
application.

## Tests

`./mvnw -B -ntp verify` runs 185 tests, 34 more than at `main` `c13bbb9`. The new tests are:

- `ApiErrorContractTest`: 17 tests for validation, an HTML `Accept` header, malformed bodies, invalid
  parameters, domain rejections, not found, conflict, unknown route, wrong method, unsupported media
  type, YAML exclusion, not acceptable, the fallback code, constrained method parameters, a missing
  required parameter and an unexpected failure without leaks.
- `ApiErrorLoggingTest`: 1 test for DEBUG, INFO and ERROR levels, logged correlation ID and the attached
  server-side throwable.
- `CorrelationIdTest`: 5 tests for supplied, missing, unsafe and oversized IDs, header/body equality and
  MDC restoration.
- `OpenApiDisabledTest`: 1 test that docs and Swagger UI are unavailable without the local profile.
- `LocalSwaggerUiTest`: 2 tests for the local OpenAPI document, Swagger redirect, UI page and config.
- `OpenApiContractTest`: 6 tests for the contract match and drift in paths/fields, status/media type,
  errors/headers, the code enum and a wrong shared error reference.
- `NaiveErrorFailureDemoTest`: 2 tests showing Boot's default JSON and HTML responses.

```bash
./mvnw -B -ntp -Dgroups=failure-demo test
```

This runs seven tests: the five existing demonstrations and the two new default-error tests.

There is no authentication, database or gateway at this point, and the comparison is structural rather than
full JSON Schema validation. Articles 08, 09, 11, 14, 15 and 21 add or deepen those areas. The independent
DeepSeek pre-audit review is not the Claude audit; no tag, Release or WordPress publication exists for
Article 06.
