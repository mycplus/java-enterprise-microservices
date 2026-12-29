# Article 06: Source Manifest

*OpenAPI and Error Handling in Spring Boot: Swagger UI, Contracts and Problem Details*

The article uses the tag `article-06`. The commit, pull request, Release and article address are added
here on `main` once they exist, because a tag cannot contain its own hash.

| Item | Value |
|---|---|
| Branch | `article/06-openapi-error-handling` |
| Compared with | `article-05-v1.1` |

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
