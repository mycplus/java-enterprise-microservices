# Testing Conventions

```bash
./mvnw -B -ntp verify                                  # everything, plus the coverage report
./mvnw -B -ntp -Dgroups=failure-demo test              # what goes wrong without the code from each article
./mvnw -B -ntp -Dtest=CatalogQueryServiceTest test     # one class
```

The coverage report is `services/product-service/target/site/jacoco/index.html`. CI attaches it to each run.

## Which kind of test

Use the first one in this list that runs the code you are worried about.

| Kind | Example | Good for |
|---|---|---|
| Domain test | `ProductTest` | One rule of one class |
| Service test with the in-memory catalog | `CatalogQueryServiceTest`, `CatalogAdminServiceStateTest` | Filters, sorting, paging, SKU rules: anything that depends on stored products |
| Service test with a mocked repository | `CatalogAdminServiceTest` | Failures that are hard to cause, and "nothing was saved" |
| Web slice | `ProductControllerWebTest`, `AdminProductControllerWebTest` | Paths, JSON, validation, status codes |
| Whole application | `CatalogApiIntegrationTest`, `ApiErrorContractTest`, `OpenApiContractTest` | Wiring, filters, the API contract |

A mock returns what the test told it to return. It can't show a mistake in the class it replaces.

## Mocks

- Mock the repository or a service. Build real `Product`, `Money` and `Sku` objects.
- Plain Mockito tests use `@ExtendWith(MockitoExtension.class)`. It fails a test that prepares an answer
  nobody asks for.
- Verify what the caller would notice, such as `saveProduct`. A lookup that the result already depends on
  needs no `verify`, and neither does the order of the calls.
- `@MockitoBean` replaces a bean in a slice. For a request that has to be refused early, add
  `verifyNoInteractions`.

## Web slices

A slice loads the named controllers, the error handler and the correlation filter. It does not load our
configuration classes, so import what changes the behavior of the API:

- `WebSliceTestConfiguration` brings the JSON settings. Without it, a price sent as a number is accepted.
- `@EnableConfigurationProperties(PagingProperties.class)` with the `test` profile brings the page limits.

`@WebMvcTest` and `@AutoConfigureMockMvc` are in `org.springframework.boot.webmvc.test.autoconfigure` since
Spring Boot 4. `@MockBean` no longer exists; `@MockitoBean` is part of Spring Framework.

Each different set of annotations starts another Spring context. Reuse an existing setup where you can.

## Time and test data

`CatalogAdminService` reads a `Clock`, and `Product` gets the time as an argument. Nothing in `domain` or
`application` asks the system for the time. Tests use `MutableClock`, which only moves when a test moves it.

The builders in `support` start with valid values, so a test sets only what it is about. `ProductBuilder`
goes through `create`, `publish` and `archive` and can't build a product that the service would refuse. Write
broken JSON as text in the test.

`createdAt` and `updatedAt` are not part of the API.

## Coverage

There is no minimum, and please don't add one. Read the report to find rules without a test. A covered
line can still be wrong: every line of `CatalogQueryService.search` stays covered when its filter is deleted.

## Failure demos

A demo with a deliberately wrong class lives in a test package such as `com.mycplus.article07.naive`, has the
tag `failure-demo` and passes. It never goes into `src/main`.
