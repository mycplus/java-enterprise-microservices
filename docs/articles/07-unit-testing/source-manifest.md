# Article 07: Source Manifest

*Unit Testing Spring Boot Applications: JUnit, Mockito and MockMvc*

The article uses the planned tag `article-07`, which does not exist yet. The tag cannot contain its own
commit hash; the commit and Release are recorded on `main` after the Claude audit, merge and tag.

| Item | Value |
|---|---|
| Branch | `article/07-unit-testing` |
| Pull request | [pull request 18](https://github.com/mycplus/java-enterprise-microservices/pull/18) |
| Base | `bd0ea6511ef8b0b3dd2500b00e3f5c04558f1ebe` on `main`, 2026-12-29 |
| Planned tag | `article-07` (not created at DRAFT_READY) |
| Planned article URL | https://www.mycplus.com/programming/java/spring-boot-unit-testing-junit-mockito/ (404 at check) |
| Previous article | [Article 06](https://www.mycplus.com/programming/java/spring-boot-openapi-error-handling/) uses tag `article-06` |

## Code shown in the article

| Subject | File | Lines |
|---|---|---|
| The active-status filter removed by the mutation | `services/product-service/src/main/java/com/mycplus/platform/product/application/CatalogQueryService.java` | 48 to 53 |
| A Mockito service test with a captor | `services/product-service/src/test/java/com/mycplus/platform/product/application/CatalogAdminServiceTest.java` | 60 to 81 |
| A Boot 4 controller slice | `services/product-service/src/test/java/com/mycplus/platform/product/web/ProductControllerWebTest.java` | 44 to 54 |
| Reading the clock once per create | `services/product-service/src/main/java/com/mycplus/platform/product/application/CatalogAdminService.java` | 38 to 53 |
| A builder using the real domain transitions | `services/product-service/src/test/java/com/mycplus/platform/product/support/ProductBuilder.java` | 83 to 92 |
| Real state exposes the missing filter | `services/product-service/src/test/java/com/mycplus/article07/naive/FilteredSearchFailureDemoTest.java` | 60 to 69 |

## Linked or named but not quoted in full

| Subject | File |
|---|---|
| Agent-facing conventions, commands and coverage notes | `docs/testing/README.md` |
| State-based admin service tests | `services/product-service/src/test/java/com/mycplus/platform/product/application/CatalogAdminServiceStateTest.java` |
| Production `Clock` bean and service wiring | `services/product-service/src/main/java/com/mycplus/platform/product/config/CatalogConfiguration.java` |
| Test clock at fixed instants | `services/product-service/src/test/java/com/mycplus/platform/product/support/MutableClock.java` |
| Admin controller slice | `services/product-service/src/test/java/com/mycplus/platform/product/web/AdminProductControllerWebTest.java` |
| Slice Jackson parity and paging binding | `services/product-service/src/test/java/com/mycplus/platform/product/config/WebSliceTestConfiguration.java`, `services/product-service/src/test/java/com/mycplus/platform/product/web/PagingConfigurationWebTest.java` |
| Paging configuration validation | `services/product-service/src/test/java/com/mycplus/platform/product/config/PagingPropertiesTest.java` |
| Real wiring and clock integration | `services/product-service/src/test/java/com/mycplus/platform/product/web/CatalogApiIntegrationTest.java`, `services/product-service/src/test/java/com/mycplus/platform/product/web/CatalogClockIntegrationTest.java` |
| Internal product timestamps | `services/product-service/src/main/java/com/mycplus/platform/product/domain/Product.java` |
| Builders and fixtures | `services/product-service/src/test/java/com/mycplus/platform/product/support/ProductDetailsBuilder.java`, `ProductRequestBuilder.java`, `ProductQueryBuilder.java`, `CatalogFixtures.java` |

## Tests

`./mvnw -B -ntp verify` runs 231 tests in 35 classes, 43 more than at `main` `bd0ea65`. The suite had
188 tests in 29 classes. `ProductTest` grew from 9 to 11 tests. The nine new classes add 80 tests:

- `CatalogAdminServiceTest`: 21 tests with Mockito. They cover create, update, get, four allowed and
  five illegal publication transitions, missing product, unknown category, invalid details, SKU
  conflict, null arguments, saved-object capture and no-save failures.
- `CatalogAdminServiceStateTest`: 7 tests over the real in-memory repository and test clock. They cover
  create and publish, update and timestamps, final archive and rejected actions, duplicate SKU, SKU
  reuse after rename, unknown category, missing product and repeated transitions.
- `ProductControllerWebTest`: 17 tests for defaults, explicit query values, all four sorts, invalid
  query values, search limits, active product and 404, invalid path id, category tree, correlation
  header and no timestamp fields.
- `AdminProductControllerWebTest`: 22 tests for create, get, update, three lifecycle actions, nine
  invalid bodies, four service-failure mappings, missing product, 406, 415, sanitized 500 and invalid
  path id.
- `PagingConfigurationWebTest`: 1 test for custom default page and size and the maximum.
- `PagingPropertiesTest`: 5 tests for valid page limits and four contradictory configurations.
- `CatalogApiIntegrationTest`: 3 full-context tests for create, publish and archive; duplicate SKU; and
  a scoped search that hides a draft.
- `CatalogClockIntegrationTest`: 2 full-context tests for create at `T0` and publish/update at
  `T1`/`T2`.
- `FilteredSearchFailureDemoTest`: 2 failure demos for the mocked and real repository cases.

Removed: `ProductApiTest` (18 tests), `AdminProductApiTest` (20 tests) and `PagingConfigurationTest`
(1 test). Their HTTP behavior moved to the slices, their service behavior to the Mockito and state
tests, and real wiring to the two integration tests. The retained Article 05 and 06 full-context
tests for errors, correlation, contracts, documentation, health and Tomcat remain.

The opening, coverage and mutation results come from local runs on the final branch. The defect was
applied only to a scratch copy and is not present in this commit.

```bash
./mvnw -B -ntp verify
./mvnw -B -ntp -Dgroups=failure-demo test
```

The build runs 231 tests with zero failures, errors or skips. The failure-demo group runs nine tests:
the seven existing demonstrations and the two new active-filter tests.

## Checkpoint evidence

Deleting the active-status filter from `CatalogQueryService.search` on a scratch copy gives:

- `CatalogQueryServiceTest`: 6 failures of 11 tests, all state-based search tests.
- `ProductControllerWebTest`: 17 tests, 0 failures, because the query service is mocked.
- `-Dgroups=failure-demo`: 1 failure of 9 tests, in `theRealRepositoryRevealsTheDraftTheMockHid`; the
  mocked repository demo stays green.

The removed full-context `ProductApiTest` failed 3 of its 18 tests under the same mutation. That
historical run is recorded in the Article 07 evidence package; the state-based service test is the
guard kept in this branch.

## Coverage

JaCoCo 0.8.16 runs report-only at `verify`, with no threshold and no exclusions. The report is at
`services/product-service/target/site/jacoco/index.html` with `jacoco.xml` and `jacoco.csv` beside it.
CI uploads the report in the `test-reports` artifact.

Final report: 92.97% lines (793 of 853), 86.65% branches (318 of 367), 97.10% methods (201 of 207) and
92.06% instructions (3908 of 4245), across 39 classes. The lowest line coverage is in the bootstrap
class (33.3%), `ProductDetails` (60.0%), `ApiExceptionHandler` (73.1%) and `Category` (87.5%).
Coverage is reported as a signal, not a gate.

## Repository records

`docs/testing/README.md` records the test levels, Boot 4 imports, slice rules, Mockito rules, clock,
builders, coverage practice and failure demos. It is linked from the root README, `CONTRIBUTING.md`
and the Product Service README. The root and service READMEs describe the internal timestamps and the
test commands. `docs/traceability.md` lists Article 07 under FR-19 for internal UTC instants; the API
and its contract do not change.

There is no authentication, database, container, WireMock server or gateway in this branch. Those
arrive in later articles. The independent DeepSeek pre-audit review is not the Claude audit; no tag,
Release or WordPress publication exists for Article 07.
