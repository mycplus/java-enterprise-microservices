# Testing Conventions

```bash
./mvnw -B -ntp verify                                  # unit, slice, MariaDB and Keycloak tests, plus coverage
./mvnw -B -ntp -Dgroups=failure-demo verify            # what goes wrong without the code from each article
./mvnw -B -ntp -Dtest=CatalogQueryServiceTest test     # one class
```

The coverage reports are `services/product-service/target/site/jacoco/index.html` and
`services/user-service/target/site/jacoco/index.html`. CI attaches them to each run.
From Article 08 onward, `verify` needs Docker: the `*IT` tests and the MariaDB failure demos start
`mariadb:12.3.4` containers with Testcontainers. `./mvnw test` skips those and runs the rest. From
Article 09, the non-container tests use the `test` profile, which excludes the datasource, Hibernate,
JPA repository and Flyway auto-configuration; they need no database. From Article 11, `verify` also
starts one Keycloak 26.8.4 container for the real sign-in test. That test uses Keycloak's development
file database; the MariaDB compatibility of Keycloak is covered by the Compose stack, not by that test.

## Which kind of test

Use the first one in this list that runs the code you are worried about.

| Kind | Example | Good for |
|---|---|---|
| Domain test | `ProductTest` | One rule of one class |
| Service test with the in-memory catalog | `CatalogQueryServiceTest`, `CatalogAdminServiceStateTest` | Filters, sorting, paging, SKU rules: anything that depends on stored products |
| Service test with a mocked repository | `CatalogAdminServiceTest` | Failures that are hard to cause, and "nothing was saved" |
| Web slice | `ProductControllerWebTest`, `AdminProductControllerWebTest` | Paths, JSON, validation, status codes |
| Whole application | `CatalogApiIntegrationTest`, `ApiErrorContractTest`, `OpenApiContractTest` | Wiring, filters, the API contract |
| Security rules | `ProductSecurityTest`, `UserProfileSecurityTest`, `UserAddressApiTest`, `JwksUnavailableTest` | Token validation, roles, ownership, Problem Details, forged headers |
| Real sign-in | `RealKeycloakAuthenticationIT` | A token issued by a real Keycloak for the checked-in realm |
| Database | `ProductSchemaIT` | Flyway from an empty MariaDB, constraints, indexes and the schema user |
| User database | `UserPersistenceIT`, `UserProfileUpsertIT` | `user_db` constraints, ownership, default pointers and simultaneous first PUTs |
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
- Security tests sign their own RSA tokens with `NimbusJwtEncoder` and a test public key
  (`TestJwtTokens`, `SecurityTestConfiguration`). The production validators and the decoder failure
  wrapper still run. `JwksUnavailableTest` uses the production JWK-set decoder against a closed port.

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

User Service has its own `user_db` container tests. `UserPersistenceIT` checks the Flyway migration,
Hibernate validation, constraints, ownership, default pointer changes and deletion. `UserProfileUpsertIT`
starts the application on a real port, sends two simultaneous first `PUT /users/me` requests five
times and asserts that both return 200 with one profile row. It also proves that a GET before any PUT
leaves the table empty. The SQL upsert is the reason both requests succeed; a read-then-insert would
produce a duplicate-key error.

`RealKeycloakAuthenticationIT` starts the Keycloak 26.8.4 image with `start-dev --import-realm`, the
checked-in realm and test-only demo passwords. It creates a test client inside the test, because the
application's public client does not allow direct grants. It then signs in real users and proves that
a customer token creates and reads its profile while an admin-only token is forbidden there. Direct
grants on `mycplus-swagger` are asserted to fail. This is the only test that starts Keycloak; all other
security tests sign tokens locally so they stay fast.

## Container checks

The root `Dockerfile` and `infra/compose/compose.yaml` are exercised outside Maven.
`docker compose --env-file .env -f infra/compose/compose.yaml config --quiet` checks the Compose file
and its `.env` substitutions. `docker compose ... up -d --build --wait` builds both service images
from the shared Dockerfile and waits for MariaDB, Keycloak, Product Service and User Service. The
service readiness checks include `product_db` and `user_db`; they do not include Keycloak. Keycloak's
own readiness check runs on management port 9000 inside its container. `HealthEndpointTest` covers the
Product Service probes in the test profile. The `docker-build` CI job builds both images, runs the
config check, starts the whole stack, reads the product list, checks User Service health and Keycloak
discovery, verifies the anonymous admin and profile answers are 401 Problem Details, checks the logs
for tokens and demo addresses, and stops the stack. It pushes nothing and is a required check on
`main`.

The first start on a new volume creates about a hundred Keycloak tables through its own migrations.
On the WSL machine used for the series that took about 12 minutes; a restart on the same volume took
seconds. The Compose health check uses a 15 minute start period and CI waits up to 20 minutes for the
stack. On an existing Article 10 volume, run
`docker compose exec mariadb sh /docker-entrypoint-initdb.d/10-create-databases.sh` once before
starting Keycloak and User Service; it creates `user_db` and `keycloak_db` and keeps the product data.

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
`-Dgroups=failure-demo verify`; `-Dgroups=failure-demo test` runs the non-container demos only.
A demo never goes into `src/main`. The startup race from Article 10 needs two containers and is not a
JUnit test.

Article 11 adds `NaiveUserDirectoryFailureDemoTest` with a test-only `/users/{id}` controller and a
naive chain that asks only for an authenticated caller: customer A's valid token reads customer B's
profile. `SecurityDefaultsFailureDemoTest` shows that a decoder without the audience validator accepts
a token for another audience, and that Spring Security's default authorities ignore
`realm_access.roles`. The production tests assert the fixed behavior.
