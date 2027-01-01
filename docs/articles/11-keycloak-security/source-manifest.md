# Article 11: Source Manifest

*Securing Spring Boot Microservices with Keycloak: OAuth 2.0, JWT and Role-Based Access*

The article links to the tag `article-11`. The commit and Release are added here after publication,
because a tag cannot contain its own commit.

| Item | Value |
|---|---|
| Branch | `article/11-keycloak-security` |
| Pull request | [Pull request 28](https://github.com/mycplus/java-enterprise-microservices/pull/28) |
| Base | `b0606817bde91e419e812fdfcaf87621cb0580be` on `main`, 2027-01-01 |
| Planned tag | `article-11` |
| Planned article URL | https://www.mycplus.com/programming/java/spring-boot-keycloak-oauth2-jwt/ |
| Previous article | [Article 10](https://www.mycplus.com/software-development/devops/dockerize-spring-boot-docker-compose/) uses tag `article-10` |

## Code shown in the article

| Subject | File | Lines |
|---|---|---|
| Public client | `infra/keycloak/mycplus-realm.json` | 28 to 43 |
| Public catalog, admin role and deny-by-default rules | `services/product-service/src/main/java/com/mycplus/platform/product/security/SecurityConfiguration.java` | 51 to 71 |
| JWT decoder with audience validator | `services/product-service/src/main/java/com/mycplus/platform/product/security/SecurityConfiguration.java` | 82 to 95 |
| Role converter | `services/product-service/src/main/java/com/mycplus/platform/product/security/SecurityConfiguration.java` | 108 to 123 |
| Profile endpoints take the subject from the token | `services/user-service/src/main/java/com/mycplus/platform/user/web/UserController.java` | 30 to 40 |
| Concurrent first profile write | `services/user-service/src/main/java/com/mycplus/platform/user/infrastructure/persistence/JpaUserRepository.java` | 25 to 27 |

The article also describes the user API, address ownership, error format, the shared Dockerfile, Compose
services, the MariaDB schema script and Keycloak development mode in the text, and links to the
contracts, permission matrix, threat model, data ownership page and versioning rule.

## Tests

`./mvnw -B -ntp verify` runs **332 tests**: Product Service 259 unit, slice and full-context tests plus
41 MariaDB tests; User Service 25 unit and web tests plus 7 MariaDB and Keycloak tests. That is
**52 test classes** (44 Product, 8 User) and **77 covered classes** in the JaCoCo reports. The local run
at code identical to this head was BUILD SUCCESS in **13:15**, finished 2027-01-01 16:39:54 +03.

- Product Service security tests: `ProductSecurityTest` (17 tests), `SessionCookieCsrfProtectionTest` (1),
  `JwksUnavailableTest` (1) and `SecurityDefaultsFailureDemoTest` (2 failure demos).
- User Service: `UserProfileSecurityTest` (17), `UserAddressApiTest` (5), `UserOpenApiTest` (1),
  `UserLocalSwaggerUiTest` (1), `NaiveUserDirectoryFailureDemoTest` (1 failure demo), `UserPersistenceIT`
  (4), `UserProfileUpsertIT` (2) and `RealKeycloakAuthenticationIT` (1).
- `RealKeycloakAuthenticationIT` starts Keycloak 26.8.4 with the repository realm file and test-only
  passwords, creates a test-only direct-grant client inside the test to obtain real customer and admin
  tokens, and checks the repository `mycplus-swagger` client's PKCE, redirect and direct-grant settings.
  The real login form and authorization-code plus PKCE exchange are driven by the full-stack check
  recorded in the article evidence, not by this JUnit test. All other security tests sign tokens in the
  test.
- `-Dgroups=failure-demo test` runs the 12 non-container failure demos (11 Product, 1 User). The three
  MariaDB failure demos run in `verify`.
- Test counts, coverage, the two volume runs, the real PKCE pass, timings and CI are recorded in
  `ARTICLES/11-keycloak-security/evidence.md` outside this repository.

## Setup

A new volume lets MariaDB run `infra/mariadb/init/10-create-databases.sh`, which creates `user_db`,
`keycloak_db`, their users and their grants. An Article 10 volume keeps its data and does not rerun init
scripts, so run the script once through
`docker compose exec mariadb sh /docker-entrypoint-initdb.d/10-create-databases.sh` after starting only
MariaDB, then start the full stack. The script is idempotent and leaves `product_db` alone.

Keycloak 26.8.4 runs in development mode with `start-dev --import-realm` on `127.0.0.1:8180` and health
on management port 9000. The browser issuer is `http://localhost:8180/realms/mycplus`; services load keys
from `http://keycloak:8080`. Demo users and the bootstrap administrator read their passwords from `.env`;
the realm file has no secret. First schema creation is slow, about ten to fourteen minutes on the WSL2
machine used here, and a restart on the same database takes seconds.

Keycloak 26.8.4 lists MariaDB 11.8, 11.4, 10.11 and 10.6 as supported; this project uses MariaDB 12.3.4.
Start, sign-in and restart passed locally, but it is not an officially supported combination.

After publication, add the tag, commit, tree, merged PR, Release, live URL, the series page update, the
four existing tags and the forward links from Articles 10, 05 and 06.
