# Article 07: Source Manifest

*Unit Testing Spring Boot Applications: JUnit, Mockito and MockMvc*

The article uses the tag `article-07`. The commit, pull request, Release and article address are added
here on `main` once they exist, because a tag cannot contain its own hash.

| Item | Value |
|---|---|
| Branch | `article/07-unit-testing` |
| Compared with | `article-06` |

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
