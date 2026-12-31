# Testing Conventions

```bash
./mvnw -B -ntp verify                                  # unit, slice and MariaDB tests, plus coverage
./mvnw -B -ntp -Dgroups=failure-demo verify            # what goes wrong without the code from each article
./mvnw -B -ntp -Dtest=CatalogQueryServiceTest test     # one class
```

The coverage report is `services/product-service/target/site/jacoco/index.html`. CI attaches it to each run.
From Article 08 onward, `verify` needs Docker: the `*IT` tests and the MariaDB failure demos start
`mariadb:12.3.4` containers with Testcontainers. `./mvnw test` skips those and runs the rest. From
Article 09, the non-container tests use the `test` profile, which excludes the datasource, Hibernate,
JPA repository and Flyway auto-configuration; they need no database.

## Which kind of test

Use the first one in this list that runs the code you are worried about.

| Kind | Example | Good for |
|---|---|---|
| Domain test | `ProductTest` | One rule of one class |
| Service test with the in-memory catalog | `CatalogQueryServiceTest`, `CatalogAdminServiceStateTest` | Filters, sorting, paging, SKU rules: anything that depends on stored products |
| Service test with a mocked repository | `CatalogAdminServiceTest` | Failures that are hard to cause, and "nothing was saved" |
| Web slice | `ProductControllerWebTest`, `AdminProductControllerWebTest` | Paths, JSON, validation, status codes |
| Whole application | `CatalogApiIntegrationTest`, `ApiErrorContractTest`, `OpenApiContractTest` | Wiring, filters, the API contract |
| Database | `ProductSchemaIT` | Flyway from an empty MariaDB, constraints, indexes and the schema user |
| JPA adapter and queries | `CatalogPersistenceIT` | Mapping, transactions, version conflicts, paging, search, sort, query counts and the restart check |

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

## Database tests

`ProductSchemaIT`, `CatalogPersistenceIT` and the MariaDB failure demos run in the Failsafe phase of
`verify`. Testcontainers is a test library that starts a real Docker container for the test, waits for
it to be ready, gives the test a JDBC URL and removes it afterward. It is not an in-memory database:
Flyway, foreign keys, check constraints, unique indexes, Hibernate validation and the MariaDB error
codes are the real ones. The containers run `mariadb:12.3.4`; Docker is required.

The migration is applied with Flyway from an empty `product_db`. `ProductSchemaIT` inserts rows with
JDBC and expects specific SQL states and constraint names. `CatalogPersistenceIT` runs the application
with the `it` profile, so Flyway and `ddl-auto=validate` run at startup, and exercises the JPA adapter
through the application services and MockMvc. It measures Hibernate prepared statements on the real
list endpoint. Every test class uses its own container and never the local Compose database or `.env`.

## Container checks

The root `Dockerfile` and `infra/compose/compose.yaml` are exercised outside Maven.
`docker compose --env-file .env -f infra/compose/compose.yaml config --quiet` checks the Compose file
and its `.env` substitutions. `docker compose ... up -d --wait --wait-timeout 300` builds the image and
waits for the service readiness check, which includes `product_db`. `HealthEndpointTest` covers the
probe endpoints in the test profile; the readiness behavior with the database up and down is observed
against the Compose stack. The `docker-build` CI job builds the image, runs the config check, starts
the stack, reads the product list and stops it. It pushes nothing.

## Time and test data

`CatalogAdminService` reads a `Clock`, and `Product` gets the time as an argument. Nothing in `domain` or
`application` asks the system for the time. Tests use `MutableClock`, which only moves when a test moves it.

The builders in `support` start with valid values, so a test sets only what it is about. `ProductBuilder`
goes through `create`, `publish` and `archive` and can't build a product that the service would refuse. Write
broken JSON as text in the test.

`createdAt` and `updatedAt` are not part of the API. `categoryName` is part of every product response
through the `ProductWithCategory` read model. The JPA `version` column is not part of the domain or the
API; a stale update becomes `PRODUCT_VERSION_CONFLICT`, and the tests inspect the column in SQL.

## Coverage

There is no minimum, and please don't add one. Read the report to find rules without a test. A covered
line can still be wrong: every line of `CatalogQueryService.search` stays covered when its filter is deleted.

## Failure demos

A demo with a deliberately wrong class lives in a test package such as `com.mycplus.article07.naive`,
has the tag `failure-demo` and passes. The shared-table demo in `com.mycplus.article08.naive` and the
N+1 demo in `com.mycplus.article09.naive` are `*IT` classes because they start MariaDB, so run
`-Dgroups=failure-demo verify`; `-Dgroups=failure-demo test` reaches only the nine non-container demos.
A demo never goes into `src/main`. The Article 10 startup failure is a Compose experiment with an empty
MariaDB, not a JUnit tag.
