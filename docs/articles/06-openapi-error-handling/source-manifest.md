# Article 06: Source Manifest

*OpenAPI and Error Handling in Spring Boot: Swagger UI, Contracts and Problem Details*

The [published article](https://www.mycplus.com/programming/java/spring-boot-openapi-error-handling/) links to the tag `article-06`.

| Item | Value |
|---|---|
| Tag | [`article-06`](https://github.com/mycplus/java-enterprise-microservices/tree/article-06), annotated, object `bdc7474b8a5bbb6f4b7f084e4fdbb778ad34a506` |
| Commit | `618e4bef5b6e7d06b5fc9b6cdc84506a2e93174b` |
| Tree | `5240730c34959d8a1b0033f69d6cf00a2b671648` |
| Merged | [Pull request 16](https://github.com/mycplus/java-enterprise-microservices/pull/16), 2026-12-29 13:55:14 UTC |
| Release | [article-06](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-06) |
| Branch | `article/06-openapi-error-handling` |
| Changes | [Since `article-05-v1.1`](https://github.com/mycplus/java-enterprise-microservices/compare/article-05-v1.1...article-06) |

## Code shown in the article

| Subject | File | Lines |
|---|---|---|
| Documents off by default | `services/product-service/src/main/resources/application.yml` | 25 to 30 |
| Documents on in the local profile | `services/product-service/src/main/resources/application-local.yml` | 1 to 8 |
| Building an error body | `services/product-service/src/main/java/com/mycplus/platform/product/web/ApiExceptionHandler.java` | 301 to 310 |
| The correlation id | `services/product-service/src/main/java/com/mycplus/platform/product/web/CorrelationIdFilter.java` | 36 to 56 |
| One operation in the contract | `contracts/openapi/product-service.yaml` | 92 to 114 |
| Comparing code and contract | `services/product-service/src/test/java/com/mycplus/platform/product/contract/OpenApiContractTest.java` | 47 to 51 |

## Tests

`./mvnw -B -ntp verify` runs 188 tests, 37 more than at `article-05-v1.1`. Most of the new ones send a bad
request through the whole application and check the answer. `UnreadableParameterTest` uses the real server,
because MockMvc does not decode query strings.

```bash
./mvnw -B -ntp -Dgroups=failure-demo test
```

This runs seven tests. The two in `NaiveErrorFailureDemoTest` are new and show Spring Boot's default errors.

There is no login or database yet. Requests that Tomcat refuses before Spring sees them are described in
[API error codes](../../api/error-codes.md) and not tested.
