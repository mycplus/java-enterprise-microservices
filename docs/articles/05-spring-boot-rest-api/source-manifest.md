# Article 05: Source Manifest

*Building a REST API with Spring Boot: Controllers, DTOs, Validation and Dependency Injection*

The article uses the tag `article-05`. The commit, pull request, Release and article address are added
here on `main` once they exist, because a tag cannot contain its own hash.

| Item | Value |
|---|---|
| Branch | `article/05-spring-boot-rest-api` |
| Compared with | `article-04` |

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
