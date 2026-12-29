# Article 05: Source Manifest

*Building a REST API with Spring Boot: Controllers, DTOs, Validation and Dependency Injection*

The [published article](https://www.mycplus.com/programming/java/spring-boot-rest-api/) links to the tag `article-05-v1.1`.

| Item | Value |
|---|---|
| Tag | [`article-05-v1.1`](https://github.com/mycplus/java-enterprise-microservices/tree/article-05-v1.1), annotated, object `02a7d74324ef3aaddeca23e8ee0d946c873cf207` |
| Commit | `6d228bb2fcf8005f91b3309e8457661b27790979`, from pull requests [13](https://github.com/mycplus/java-enterprise-microservices/pull/13) and [14](https://github.com/mycplus/java-enterprise-microservices/pull/14) |
| Release | [article-05-v1.1](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-05-v1.1) |
| Changes | [Since `article-04`](https://github.com/mycplus/java-enterprise-microservices/compare/article-04...article-05-v1.1) |

## The first tag

[`article-05`](https://github.com/mycplus/java-enterprise-microservices/tree/article-05) is commit
`eb882b2136bcc2982b31008a49f8cc0dcc2928d1`, merged with
[pull request 13](https://github.com/mycplus/java-enterprise-microservices/pull/13) on 2026-12-28 at
22:37:29 UTC. The service is the same in both tags. In the first one, a thread test can make
`./mvnw verify` run for more than 15 minutes on a computer with four or more cores.

## Code shown in the article

| Subject | File | Lines |
|---|---|---|
| A request that chooses its own id and status | `services/product-service/src/test/java/com/mycplus/article05/naive/RequestBodyFailureDemoTest.java` | 33 to 45 |
| The four fields a client may send | `services/product-service/src/main/java/com/mycplus/platform/product/web/ProductRequest.java` | 14 to 31 |
| Creating and replacing a product | `services/product-service/src/main/java/com/mycplus/platform/product/web/AdminProductController.java` | 38 to 49 |
| Wiring | `services/product-service/src/main/java/com/mycplus/platform/product/config/CatalogConfiguration.java` | 17 to 41 |
| Listing products | `services/product-service/src/main/java/com/mycplus/platform/product/web/ProductController.java` | 31 to 54 |
| Two saves at the same moment | `services/product-service/src/test/java/com/mycplus/platform/product/infrastructure/InMemoryCatalogConcurrencyTest.java` | 51 to 74 |
| Address and page limits | `services/product-service/src/main/resources/application.yml` | 4 to 12 |

## Tests

`./mvnw -B -ntp verify` runs 151 tests, 45 more than at `article-04`. The new ones send requests through
the whole application with MockMvc, except for the two that save from several threads.

```bash
./mvnw -B -ntp -Dgroups=failure-demo test
```

This runs five tests, and `RequestBodyFailureDemoTest` is the new one.

There is no login, database or fixed error format yet, so none of that is tested. Articles 06, 09 and 11
add them.
