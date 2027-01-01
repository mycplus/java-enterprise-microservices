# User Service

User Service owns the customer profile and delivery addresses. Keycloak owns credentials, roles and
sessions; User Service stores the link to the Keycloak subject and nothing else about identity.

It is a Spring Boot 4 application and the second Maven module. Profiles and addresses live in the owned
`user_db` schema through Spring Data JPA and Hibernate. Flyway applies `V1__create_user_schema.sql` at
startup, and Hibernate checks the mapping with `ddl-auto=validate`.

## Security

Every route under `/api/v1/users/me/**` requires a Keycloak access token with the `CUSTOMER` realm
role. An admin-only token gets 403 there. The token comes from the public `mycplus-swagger` client
through authorization code with PKCE; readers sign in through Swagger UI. The issuer is the public
`http://localhost:8180/realms/mycplus`; inside Compose the service loads the signing keys from
`http://keycloak:8080`. The JWT must have a signature, exact issuer, audience `mycplus-api`, valid
timestamps within 60 seconds of clock skew and a nonblank subject. Roles are read only from
`realm_access.roles`.

The profile and address paths contain no user id. The service takes the subject from the token and
looks up the profile by its unique `keycloak_subject`. A foreign address and an address that does not
exist return the same 404 `ADDRESS_NOT_FOUND`; the body never says who owns a row. `X-User-Id`,
`X-Roles` and similar headers change nothing. Headers, tokens and passwords are not logged.

The [permission matrix](../../docs/security/permission-matrix.md) and
[threat model](../../docs/security/threat-model.md) record the full rules and limits. Fine-grained
OAuth scopes are not enforced here; the audience and realm roles are. Local development uses HTTP only.

## Run it

You need Docker Engine 29 with Docker Compose 5, and JDK 25 for the Maven route. Run the commands from
the repository root in a Linux shell. Flyway applies the schema when the service starts.

To start the whole local stack:

```bash
cp .env.example .env
docker compose --env-file .env -f infra/compose/compose.yaml up -d --build --wait --wait-timeout 1200
curl http://localhost:8081/actuator/health/readiness
```

The first start creates Keycloak's own schema in MariaDB and can take several minutes; the
[root README](../../README.md) explains the wait, the existing-volume script and the `.env` values.
To run only this service with Maven, start MariaDB and Keycloak:

```bash
set -a; source .env; set +a
docker compose --env-file .env -f infra/compose/compose.yaml up -d --wait mariadb keycloak
./mvnw -B -ntp verify
./mvnw -B -ntp -pl services/user-service spring-boot:run -Dspring-boot.run.profiles=local
```

Open `http://localhost:8081/swagger-ui.html` through `localhost`. Click **Authorize**, sign in as the
demo `customer` user (the password is in `.env`), then:

1. Call `PUT /api/v1/users/me` with an email to create the profile.
2. Call `GET /api/v1/users/me` to read it.
3. Call `POST /api/v1/users/me/addresses` to add an address.

`GET /api/v1/users/me` never creates a profile. A first GET before the PUT returns 404
`PROFILE_NOT_FOUND`.

## API

All paths are under `/api/v1/users/me` and require a valid `CUSTOMER` token.

| Method | Path | Result |
|---|---|---|
| GET | `/` | The caller's profile, or 404 `PROFILE_NOT_FOUND` |
| PUT | `/` | Creates or updates the profile; always 200 |
| GET | `/addresses` | The caller's addresses; 404 if there is no profile |
| POST | `/addresses` | Creates an address; 201 with a `Location` header |
| GET | `/addresses/{addressId}` | One of the caller's addresses, or 404 `ADDRESS_NOT_FOUND` |
| PUT | `/addresses/{addressId}` | Updates an address; never creates; 404 for a foreign or unknown id |
| DELETE | `/addresses/{addressId}` | Deletes an address; 204, or 404 for a foreign or unknown id |

`PUT /users/me` takes an email. `GET /users/me` returns `email` and `defaultAddressId`; both fields
are always present. Email is at most 254 characters and must be a valid address. It is trimmed and
case is preserved. Email is not unique.

An address has a `recipient` (at most 120 characters), `addressLine` (200), `city` (100), optional
`region` (100), optional `postalCode` (20) and `country` (two uppercase letters). The optional
`default` boolean is a command:

- On create, true makes the new address the default. Omitted or false leaves the pointer unchanged.
- On update, true makes this address the default; false clears it only if this address is the current
  default; omitted keeps the current pointer.
- On delete, the default pointer is cleared when the deleted address was the default.

The default address must belong to the caller. A request that names another customer's address as
default gets 404 `ADDRESS_NOT_FOUND` and changes nothing. Every address response has `id`, the six
address fields and `default`; the list is ordered by id.

The request body never accepts a profile id, subject, owner or role. Unknown JSON fields are ignored.
The complete field rules and responses are in the
[User Service contract](../../contracts/openapi/user-service.yaml).

## Errors and contract

Every error is a Problem Details body with a stable `code` and a `correlationId`, in the same shape as
Product Service. [API error codes](../../docs/api/error-codes.md) lists both services' codes.

- 401 `UNAUTHENTICATED` for a missing, malformed, expired, wrong-issuer, wrong-audience, wrong-key or
  `alg:none` token, and for a token without a subject. The response carries `WWW-Authenticate`.
- 403 `ACCESS_DENIED` for a valid token without the `CUSTOMER` role, including an admin-only token.
- 400 `VALIDATION_FAILED` with field errors, or `INVALID_REQUEST` for unreadable JSON or an invalid
  path UUID.
- 404 `PROFILE_NOT_FOUND` or `ADDRESS_NOT_FOUND`; a missing profile does not create one.
- 500 `INTERNAL_ERROR` with no internal details.

The contract is version `1.0.0`. The service also has a local Swagger UI and generated OpenAPI
document; the reviewed contract is the source of truth.

## Database

User Service owns `user_db` and the migration under `src/main/resources/db/migration`. The tables are
`customer_profile` (UUID id, unique `keycloak_subject`, required email, nullable `default_address_id`)
and `customer_address` (UUID id, owning `customer_profile_id`, recipient, address line, city, region,
postal code and two-letter country). The default pointer has a foreign key to the address, and the
service transaction proves the address belongs to the same profile. There are no password, role or
session columns and no foreign key to Keycloak.

`PUT /users/me` uses one MariaDB `INSERT ... ON DUPLICATE KEY UPDATE` for the subject, so two first
requests at the same moment both return 200 and leave one profile row. Reading an address for update
or delete locks that address row and scopes it by the profile id.

The MariaDB init script creates `user_db` and its `user_app` user with grants only on that schema. A new
volume runs it automatically; on an Article 10 volume run it once with:

```bash
docker compose --env-file .env -f infra/compose/compose.yaml exec mariadb \
  sh /docker-entrypoint-initdb.d/10-create-databases.sh
```

Keycloak owns the separate `keycloak_db` schema and user; User Service never reads it. The
[data ownership page](../../docs/architecture/data-ownership.md) has the ER diagram and constraints.
Reset the local data with `docker compose ... down -v`.

## Container

The root Dockerfile builds either service from build arguments: `SERVICE=user-service` and `PORT=8081`.
It copies the Maven wrapper, the root POM and both module POMs, then only this module's `src/main`.
The runtime is the Java 25 Alpine JRE, runs as `app` (UID 10001) and listens on 8081. The published
port is `127.0.0.1:8081:8081`.

Compose gives User Service a 512 MB limit and waits for MariaDB health before starting it. It does not
depend on Keycloak at startup: key fetch is lazy, and a Keycloak outage does not stop the health
endpoint. Readiness includes `user_db`; liveness does not. The service gets 25 seconds to stop cleanly.
The `docker-build` CI job builds both images and starts the whole stack, including User Service and
Keycloak.

## Tests

`./mvnw -B -ntp verify` runs User Service's fast tests and its MariaDB and Keycloak integration tests.
Docker is required. `./mvnw -B -ntp -pl services/user-service test` runs the fast tests without a
container. Some targeted commands:

```bash
./mvnw -B -ntp -Dgroups=failure-demo test
./mvnw -B -ntp -pl services/user-service -Dit.test=UserPersistenceIT,UserProfileUpsertIT verify
./mvnw -B -ntp -pl services/user-service -Dit.test=RealKeycloakAuthenticationIT verify
./mvnw -B -ntp -pl services/user-service -Dtest=UserOpenApiTest test
```

`UserProfileUpsertIT` sends two simultaneous first `PUT /users/me` requests over HTTP against MariaDB
and repeats the pair five times. `RealKeycloakAuthenticationIT` is the one test that signs in to a real
Keycloak container; other security tests sign tokens locally. The
[testing conventions](../../docs/testing/README.md) explain the suites.

## Code

| Package | Contents |
|---|---|
| `domain` | `CustomerProfile` and `CustomerAddress` records. No Spring |
| `application` | `UserAccountService`, repository port, input and view types, not-found exceptions |
| `infrastructure.persistence` | JPA entities, Spring Data repositories and the adapter with the MariaDB upsert |
| `security` | JWT decoder and failure wrapper, role mapping, authorization rules, Problem Details entry point |
| `web` | Controllers, request and response types, mapper, Problem Details handler and correlation filter |
| `config` | Jackson and OpenAPI settings |

## Limits

There is no profile delete or admin access to another customer's profile. Password, role, MFA and
account recovery live in Keycloak. These routes are role-based only; per-operation scopes, service
tokens and the Gateway arrive in later articles. Access tokens are self-contained, so a role change
takes effect at the next token; the service does not claim instant revocation. Development mode uses
HTTP on loopback; production host names and TLS are handled with the Gateway.
