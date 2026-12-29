# Testing Conventions

Product Service has one test suite for fast runs and a separate group of failure demos. This page
explains which kind of test answers which question, and which rules make the suite deterministic.

## Commands

Run from the repository root in a Linux shell:

```bash
./mvnw -B -ntp verify
./mvnw -B -ntp -Dgroups=failure-demo test
./mvnw -B -ntp -Dtest=CatalogQueryServiceTest test
./mvnw -B -ntp -Dtest=ProductControllerWebTest#rejectsInvalidQueryValuesBeforeCallingTheService test
```

`verify` runs the suite and writes a JaCoCo report to
`services/product-service/target/site/jacoco/index.html`. The report is produced at `verify`, not
at `test`. CI uploads it with the test reports in the `test-reports` artifact.

## Choose the smallest test that can fail

| Level | Example | It answers |
|---|---|---|
| Domain unit test | `ProductTest`, `CategoryTreeTest` | Does this value or rule hold in isolation? No Spring. |
| Service unit test | `CatalogAdminServiceTest` | Does the use case call its port correctly and translate failures? Collaborators are mocked. |
| State-based service test | `CatalogAdminServiceStateTest`, `CatalogQueryServiceTest` | Does the real use case over real state produce the right result? |
| Web slice | `ProductControllerWebTest`, `AdminProductControllerWebTest` | Does HTTP mapping, validation and error shaping work without the application behind it? |
| Full context | `CatalogApiIntegrationTest`, `ApiErrorContractTest`, `OpenApiContractTest` | Does the assembled application wire, serialize and route correctly? |
| Failure demo | `FilteredSearchFailureDemoTest` | What goes wrong with the naive version? Tagged `failure-demo` and run separately. |

A test that mocks the collaborator holding the rule cannot see a defect in that rule. Keep state
tests where the behavior is the result of several rules, and use mocks for boundaries and
interactions. Do not mock `Product`, `Money`, `Sku` or other value types; build real ones.

## Spring Boot 4 test imports

The project uses Boot 4.2.1. The old test annotations and imports are not on the classpath:

| Purpose | Import or annotation |
|---|---|
| Web slice | `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest` |
| Replace a bean in a slice | `org.springframework.test.context.bean.override.mockito.MockitoBean` |
| Full context with MockMvc | `@SpringBootTest` plus `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc` |
| JUnit Jupiter | `org.junit.jupiter.api.Test`, `org.junit.jupiter.params.ParameterizedTest` |
| Mockito with JUnit 6 | `org.mockito.junit.jupiter.MockitoExtension` |

`@MockBean` and `@SpyBean` were removed in Boot 4. Use `@MockitoBean` and `@MockitoSpyBean`.

## A web slice that matches the application

`ProductControllerWebTest` loads only the named controllers, the MVC infrastructure, the
correlation filter and the exception handler. It does not load `CatalogConfiguration`,
springdoc, Actuator or `PagingProperties` automatically. Three additions make the slice trustworthy:

- `@EnableConfigurationProperties(PagingProperties.class)` and `@ActiveProfiles("test")` bind the
  page limits the controller uses. A separate slice sets explicit properties to check custom values.
- `@Import(WebSliceTestConfiguration.class)` imports the production `JacksonConfiguration` into the
  slice. Without it, a numeric JSON price would be coerced instead of rejected.
- `@MockitoBean` replaces `CatalogQueryService` or `CatalogAdminService`. The test checks the
  request, response, status and headers, and verifies that invalid input never reaches the service.

MockMvc here is the slice client, not a full server. Full HTTP wiring, filters and contract tests
stay in the full-context tests from Articles 05 and 06.

## Mockito rules

- Put `@ExtendWith(MockitoExtension.class)` on plain Mockito tests. It enables strict stubbing, so an
  unused or mismatched stub fails the test.
- `@MockitoBean` does not use strict stubbing. Keep such tests focused on HTTP behavior and verify
  calls explicitly where the contract says no call should happen.
- Prefer `verify(service).create(captor.capture())` and assert the captured command when the exact
  arguments matter. Use `verifyNoInteractions` for a request rejected before the service call.
- Do not assert internal call order unless order is part of the behavior. `InOrder` is useful for
  the category check and save sequence in `CatalogAdminServiceTest`.
- A mock returning the expected answer proves little about filtering, sorting or pagination. Those
  need real state; see `CatalogQueryServiceTest` and `CatalogAdminServiceStateTest`.

## Pass time in

Production code takes a `java.time.Clock`: `CatalogConfiguration` supplies `Clock.systemUTC()`,
`CatalogAdminService` reads it once per operation, and `Product` receives explicit `Instant` values.
The domain never calls `Instant.now()`. Tests use `MutableClock`, which starts at `T0` and moves only
when the test calls `set` or `advance`. There are no sleeps and no timing assumptions.

`CatalogFixtures.FIXED_TIME` is the shared default for builders and fixtures. Product `createdAt` and
`updatedAt` are internal fields for later persistence work; they are not in `ProductResponse`, the
OpenAPI contract or any error body. Do not add them to an API test without a contract change.

## Data builders and fixtures

Builders describe only the data a test cares about and start from valid defaults:

```java
Product draft = ProductBuilder.aDraftProduct()
        .withSku("DSK-TEST-01")
        .withName("Test Desk")
        .build();
Product active = ProductBuilder.anActiveProduct().withSku("DSK-TEST-01").build();
ProductDetails details = ProductDetailsBuilder.aProductDetails()
        .withSku("DSK-TEST-01")
        .build();
```

`ProductBuilder` goes through the real factory and transitions, so it cannot create a product the
domain would reject. It still generates a random id. Use `ProductRequestBuilder` for JSON request
bodies, `ProductQueryBuilder` for queries, and `CatalogFixtures` for the shared category forest and
named catalog rows with fixed ids.

## Names, parameters and assertions

Names state behavior and outcome: `searchReturnsOnlyActiveProductsSortedByName`,
`rejectsANumericPriceWithoutCallingTheService`. Each test should fail for one reason. Parameterized
tests cover transition matrices, invalid request bodies and invalid configuration. AssertJ should
show the differing value; avoid assertions that only check a non-null result.

## Coverage is a signal

JaCoCo 0.8.16 runs report-only at `verify`. There is no threshold and no exclusion list. Read the
report to find untested rules and error branches, not to raise a percentage. A test with weak
assertions still counts as covered lines. `ApiExceptionHandler`, `ProductDetails` and the bootstrap
class have the lowest line coverage; their uncovered branches are a place to look, not proof of a
defect. Do not add a gate without a measured baseline and owner approval.

## Break it on purpose

The failure demo and the mutation check use the same defect: delete the active-status filter from
`CatalogQueryService.search`. The mocked `ProductControllerWebTest` stays green because the mock
returns active products already. `CatalogQueryServiceTest` runs against real state and fails on
the draft it now exposes. Run the demo group to see the naive implementation, or edit the line
locally, run `CatalogQueryServiceTest`, and restore it before committing. A new failure demo belongs
in a test source package such as `com.mycplus.article07.naive`, never in `src/main`.

## Outside this suite

Testcontainers, WireMock, real database tests and cross-service contract tests arrive with Article
14. Do not add them early. The retained Article 05 and 06 full-context tests for error contract,
correlation, OpenAPI, health and Tomcat stay in place; Article 07 changes the surrounding suite, not
those guarantees.
