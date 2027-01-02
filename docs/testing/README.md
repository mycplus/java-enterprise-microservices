# Testing Conventions

```bash
./mvnw -B -ntp verify                                  # unit, slice, MariaDB and Keycloak tests, plus coverage
./mvnw -B -ntp -Dgroups=failure-demo verify            # what goes wrong without the code from each article
./mvnw -B -ntp -Dtest=CatalogQueryServiceTest test     # one class
```

The coverage reports are `services/product-service/target/site/jacoco/index.html`,
`services/user-service/target/site/jacoco/index.html` and
`services/inventory-service/target/site/jacoco/index.html`. CI attaches them to each run.
From Article 08 onward, `verify` needs Docker: the `*IT` tests and the MariaDB failure demos start
`mariadb:12.3.4` containers with Testcontainers. `./mvnw test` skips those and runs the rest. From
Article 09, the non-container tests use the `test` profile, which excludes the datasource, Hibernate,
JPA repository and Flyway auto-configuration; they need no database. From Article 11, `verify` also
starts one Keycloak 26.8.4 container for the real sign-in test. Article 12 adds three more MariaDB
containers: the inventory schema and reservation rules, the stock race failure demos, and the locking
comparison.

## Which kind of test

Use the first one in this list that runs the code you are worried about.

| Kind | Example | Good for |
|---|---|---|
| Domain test | `ProductTest` | One rule of one class |
| Service test with the in-memory catalog | `CatalogQueryServiceTest`, `CatalogAdminServiceStateTest` | Filters, sorting, paging, SKU rules: anything that depends on stored products |
| Service test with a mocked repository | `CatalogAdminServiceTest` | Failures that are hard to cause, and "nothing was saved" |
| Web slice | `ProductControllerWebTest`, `AdminProductControllerWebTest` | Paths, JSON, validation, status codes |
| Whole application | `CatalogApiIntegrationTest`, `ApiErrorContractTest`, `OpenApiContractTest` | Wiring, filters, the API contract |
| Security rules | `ProductSecurityTest`, `UserProfileSecurityTest`, `UserAddressApiTest`, `InventorySecurityTest`, `JwksUnavailableTest` | Token validation, roles, ownership, Problem Details, forged headers |
| Real sign-in | `RealKeycloakAuthenticationIT` | A token issued by a real Keycloak for the checked-in realm |
| Database | `ProductSchemaIT` | Flyway from an empty MariaDB, constraints, indexes and the schema user |
| User database | `UserPersistenceIT`, `UserProfileUpsertIT` | `user_db` constraints, ownership, default pointers and simultaneous first PUTs |
| Inventory database and concurrency | `InventoryPersistenceIT`, `StockRaceFailureDemoIT` | `inventory_db` constraints, audit rows, reservation rules, duplicate orders, release idempotency and 16 orders racing for 8 units |
| Guarded, optimistic and pessimistic stock updates | `ReservationLockingIT` | The same race through all three approaches, Spring exception mapping, a pessimistic lock wait and the measured comparison |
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
- Security tests sign their own tokens (`TestJwtTokens`). `SecurityTestConfiguration` serves the matching
  public key over HTTP, the way Keycloak does, so the service runs its real token checks. Don't replace the
  `JwtDecoder` in a test: a copy of the checks keeps passing when someone deletes the real ones.
- `JwksUnavailableTest` points the service at a closed port and expects 503.

## Web slices

A slice loads the named controllers, the error handler and the correlation filter. It does not load our
configuration classes, so import what changes the behavior of the API:

- `WebSliceTestConfiguration` brings the JSON settings and the permissive test security
  configuration. Without the JSON settings, a price sent as a number is accepted.
- `@EnableConfigurationProperties(PagingProperties.class)` with the `test` profile brings the page limits.

The existing MVC and error-contract tests import `PermissiveSecurityTestConfiguration`. It ignores
requests through `WebSecurityCustomizer` instead of adding a second `SecurityFilterChain`, because
Spring Security 7 rejects a chain that matches every request and hides the production chain. The
dedicated security tests do not import it. `ProductSecurityTest` and the User Service tests use the
production rules and a test key source.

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

`UserPersistenceIT` and `UserProfileUpsertIT` run User Service against MariaDB. Both contain a race: four
requests that set the default address at the same moment, and two first `PUT /users/me` requests for the
same customer. Every request must succeed.

`InventoryPersistenceIT` runs Inventory Service against MariaDB. It checks the Flyway schema and the two
seed rows, the check constraints, every audit row, duplicate product merging, line order, expiry
storage, all-or-nothing reservations, duplicate orders, idempotent release and the concurrent race.
`StockRaceFailureDemoIT` uses a naive table without the check constraint to show both outcomes: error
1020 on MariaDB 12.3.4 with its default settings, and `reserved = 2` on `on_hand = 1` when snapshot
isolation is off. It also shows error 4025 from a check constraint, `UncategorizedSQLException` around
1020, and the 1213 deadlock when two orders update the same rows in opposite order. Rows sorted by
`product_id` avoid that deadlock.

`ReservationLockingIT` runs the guarded update and the two test-only approaches through the same race:
one popular product with 8 units and 16 orders, and 10 products with 3 units each and 16 orders of
three products, ten rounds each. The optimistic approach gets five attempts and retries both
`OptimisticLockingFailureException` and the 1020 inside `JpaSystemException`; the pessimistic approach
locks with `SELECT ... FOR UPDATE` in `product_id` order and never retries. The test asserts the
invariants every round and writes `services/inventory-service/target/article12-measurements.txt`.
Report those numbers with the machine they were measured on; the owner's computer and GitHub runners
have fewer cores than this workspace.
The two test-only versions change stock rows only; the comparison records their accepted orders after
the race so that the held-lines invariant can be checked the same way for all three. The production
guarded path stores its reservation in the transaction and retries the whole transaction up to three
attempts (two retries) if InnoDB reports a deadlock (1213).

`RealKeycloakAuthenticationIT` is the only test that starts Keycloak. It imports the checked-in realm with
test passwords and adds a client of its own, because `mycplus-swagger` refuses password login. Inventory
Service's real-token calls are covered by `infra/keycloak/check-login.py` in the Compose stack, because
the full stack already signs in for all three services.

## Container checks

The root `Dockerfile` and `infra/compose/compose.yaml` are exercised outside Maven.
`docker compose --env-file .env -f infra/compose/compose.yaml config --quiet` checks the Compose file
and its `.env` substitutions. `docker compose ... up -d --build --wait` builds all three service images
from the shared Dockerfile and waits for MariaDB, Keycloak, Product Service, User Service and Inventory
Service. The service readiness checks include `product_db`, `user_db` and `inventory_db`; they do not
include Keycloak. Keycloak's
own readiness check runs on management port 9000 inside its container. `HealthEndpointTest` covers the
Product Service probes in the test profile. The `docker-build` CI job builds all three images, runs the
config check, starts the whole stack, reads the product list, checks the three services' health,
Inventory's public availability and Keycloak discovery, and then runs `infra/keycloak/check-login.py`.
That script signs in both demo users the way Swagger UI does, calls all three services, sets up and
adjusts stock as `admin`, and confirms that a customer cannot. The job also searches the logs for
tokens, and pushes nothing.

## Time and test data

`CatalogAdminService` reads a `Clock`, and `Product` gets the time as an argument. Nothing in `domain` or
`application` asks the system for the time. Tests use `MutableClock`, which only moves when a test moves it.

The builders in `support` start with valid values, so a test sets only what it is about. `ProductBuilder`
goes through `create`, `publish` and `archive` and can't build a product that the service would refuse. Write
broken JSON as text in the test.

`createdAt` and `updatedAt` are not part of the API. `categoryName` is part of every product response
through the `ProductWithCategory` read model. The JPA `version` column is not part of the domain or the
API; a stale update becomes `PRODUCT_VERSION_CONFLICT`, and the tests inspect the column in SQL.
Inventory takes `occurred_at` from its `Clock` and `expires_at` from the caller; both are stored in UTC
and read back explicitly as UTC. Its `version` column exists for the optimistic comparison; the
production guarded statements do not touch it; the JPA read paths load the column, and nothing in
production writes it.

## Coverage

There is no minimum, and please don't add one. Read the report to find rules without a test. A covered
line can still be wrong: every line of `CatalogQueryService.search` stays covered when its filter is deleted.

## Failure demos

A demo with a deliberately wrong class lives in a test package such as `com.mycplus.article07.naive`,
has the tag `failure-demo` and passes. The shared-table demo in `com.mycplus.article08.naive` and the
N+1 demo in `com.mycplus.article09.naive` are `*IT` classes because they start MariaDB, so run
`-Dgroups=failure-demo verify`; `-Dgroups=failure-demo test` runs the non-container demos only.
A demo never goes into `src/main`. The startup race from Article 10 needs two containers and is not a
JUnit test.

Article 11 adds `NaiveUserDirectoryFailureDemoTest` with a test-only `/users/{id}` controller and a
naive chain that asks only for an authenticated caller: customer A's valid token reads customer B's
profile. `SecurityDefaultsFailureDemoTest` shows that a decoder without the audience check accepts
a token for another application, and that Spring Security by itself ignores `realm_access.roles`. The production tests assert the fixed behavior.

Article 12 adds `StockRaceFailureDemoIT`. It creates a `naive_stock` table without the check constraint
and runs the naive read-check-write in two real transactions for ten rounds. On MariaDB 12.3.4 with its
default settings one round hits error 1020; with `innodb_snapshot_isolation=OFF` every round oversells.
The class also shows the 4025 check-constraint error, the Spring exception around 1020, and the 1213
deadlock from opposite row order. Do not assume the 1020 behavior on MySQL or an older MariaDB: with
the setting off, the same naive code oversells.
