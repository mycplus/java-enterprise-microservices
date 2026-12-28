# Article 05: Source Manifest

*Building a REST API with Spring Boot: Controllers, DTOs, Validation and Dependency Injection*

The tag, merge commit, Release and published article address are added after they exist. The
reviewed state is the head of pull request 13 on 2026-12-29.

| Item | Value |
|---|---|
| Branch | `article/05-spring-boot-rest-api` |
| Base | `main` at `e50aea2342efa897c65f6b2540e8b0eda5488fde` |
| Pull request | https://github.com/mycplus/java-enterprise-microservices/pull/13 |
| Planned tag | `article-05` |
| Compared with | `article-04` |

## Code shown in the article

| Example | File and line range | What it shows |
|---|---|---|
| A whole product body accepts client fields | `services/product-service/src/test/java/com/mycplus/article05/naive/RequestBodyFailureDemoTest.java` lines 33 to 45 | A test-only endpoint returns the client's UUID and ACTIVE status |
| The write DTO | `services/product-service/src/main/java/com/mycplus/platform/product/web/ProductRequest.java` lines 14 to 31 | Four editable fields with Bean Validation constraints |
| Wiring the application | `services/product-service/src/main/java/com/mycplus/platform/product/config/CatalogConfiguration.java` lines 17 to 41 | Profile-scoped repository beans and framework-free services |
| Listing products | `services/product-service/src/main/java/com/mycplus/platform/product/web/ProductController.java` lines 31 to 54 | Defaults, bounds, search cap and query delegation |
| Sorting allowlist | `services/product-service/src/main/java/com/mycplus/platform/product/web/ProductController.java` lines 63 to 76 | Four transport names mapped to `ProductSort` |
| Response mapping | `services/product-service/src/main/java/com/mycplus/platform/product/web/CatalogWebMapper.java` lines 34 to 51 | Product and page DTO mapping without domain serialization |
| Create and update endpoints | `services/product-service/src/main/java/com/mycplus/platform/product/web/AdminProductController.java` lines 38 to 49 | `@Valid`, create Location, DTO mapping and application calls |
| Updating a product | `services/product-service/src/main/java/com/mycplus/platform/product/application/CatalogAdminService.java` lines 46 to 63 | Domain update, exception translation and category check |
| Paging and health configuration | `services/product-service/src/main/resources/application.yml` lines 6 to 22 | Paging limits, health-only exposure, probes and discovery disabled |

## Supporting code

- `ProductServiceApplication`, `PagingProperties`, `JacksonConfiguration` and `CatalogConfiguration` under
  `services/product-service/src/main/java/com/mycplus/platform/product`.
- `CatalogAdminService`, `ProductDetails` and five typed exceptions in the `application` package.
- `SampleCatalog` and the existing in-memory repository in `infrastructure`.
- Public and admin controllers, request and response records, `CatalogWebMapper` and `ApiErrors` in `web`.
- `CatalogTestConfiguration` and `TestCatalog` support fixtures.

## Tests

`./mvnw -B -ntp verify` runs 148 tests, 42 more than at `article-04`.

| Class | Coverage |
|---|---|
| `ProductApiTest` | Page shape, paging, category and search filters, sort allowlist, search cap, public detail, category tree and invalid parameters |
| `AdminProductApiTest` | Create, ignored id and status, invalid bodies, unknown category, SKU conflicts, update, archived edit, status actions and invalid UUIDs |
| `PagingConfigurationTest` | Default page, default size and maximum from configuration |
| `HealthEndpointTest` | Aggregate health, only health exposed |
| `RequestBodyFailureDemoTest` | The test-only whole-body binding failure, tagged `failure-demo` |

Two commands print more than a pass count:

```bash
./mvnw -B -ntp -Dgroups=failure-demo test
./mvnw -B -ntp -pl services/product-service spring-boot:run -Dspring-boot.run.profiles=local
```

The first runs five tests, including the four demos from Articles 03 and 04. The second starts the
local sample catalog on port 8080. `curl 'http://localhost:8080/api/v1/products?size=3&sort=PRICE_ASC'`
returns a page of active products, and `curl http://localhost:8080/actuator/health` returns
`{"status":"UP"}`.

Admin writes are unauthenticated until Article 11 and are for local use only. The in-memory catalog
has no database, thread safety or concurrency control. OpenAPI, Problem Details and the global
exception handler arrive in Article 06; test slices and Mockito in Article 07; persistence in
Articles 08 and 09; authentication in Article 11.
