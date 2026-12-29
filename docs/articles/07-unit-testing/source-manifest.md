# Article 07: Source Manifest

*Unit Testing Spring Boot Applications: JUnit, Mockito and MockMvc*

The [published article](https://www.mycplus.com/programming/java/spring-boot-unit-testing-junit-mockito/) links to the tag `article-07`.

| Item | Value |
|---|---|
| Tag | [`article-07`](https://github.com/mycplus/java-enterprise-microservices/tree/article-07), annotated, object `7c7f7a1e44ca5dda8157aee6992a59718a97b694` |
| Commit | `ff44f01888cf356b5ef1477fe35300c0b3ab903b` |
| Tree | `2e7b9ee5e4c551e952baee981e0aeae259297bce` |
| Merged | [Pull request 18](https://github.com/mycplus/java-enterprise-microservices/pull/18), 2026-12-29 17:31:00 UTC |
| Release | [article-07](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-07) |
| Branch | `article/07-unit-testing` |
| Changes | [Since `article-06`](https://github.com/mycplus/java-enterprise-microservices/compare/article-06...article-07) |

## Code shown in the article

| Subject | File | Lines |
|---|---|---|
| The line to delete | `services/product-service/src/main/java/com/mycplus/platform/product/application/CatalogQueryService.java` | 48 to 53 |
| A service test with the in-memory catalog | `services/product-service/src/test/java/com/mycplus/platform/product/application/CatalogQueryServiceTest.java` | 57 to 68 |
| A service test with Mockito | `services/product-service/src/test/java/com/mycplus/platform/product/application/CatalogAdminServiceTest.java` | 78 to 91 |
| A controller slice | `services/product-service/src/test/java/com/mycplus/platform/product/web/ProductControllerWebTest.java` | 44 to 54 |
| Bad parameters, checked with that slice | `services/product-service/src/test/java/com/mycplus/platform/product/web/ProductControllerWebTest.java` | 126 to 142 |
| Moving the clock in a test | `services/product-service/src/test/java/com/mycplus/platform/product/application/CatalogAdminServiceStateTest.java` | 47 to 52 |

## Tests

`./mvnw -B -ntp verify` runs 234 tests, 46 more than at `article-06`, and writes a JaCoCo report. Two large
classes that sent every request through the whole application became service tests and web slices.

```bash
./mvnw -B -ntp -Dgroups=failure-demo test
```

This runs nine tests. The two in `FilteredSearchFailureDemoTest` are new.

There is still no database or login. Containers and tests between services come with Article 14.
