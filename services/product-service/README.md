# Product Service

Product Service owns products, categories, publication status and prices. It does not own stock,
reservations, orders or payments.

It is a Spring Boot 4 application with a REST API. Products and categories are stored in the owned
`product_db` schema through Spring Data JPA and Hibernate, so a restart keeps them. Article 08 added the
schema and Flyway migration; Article 09 maps it and moves the catalog out of memory; Article 10 builds
the image and starts the service with MariaDB in Compose.

**The admin routes have no login until Article 11.** For that reason `application.yml` sets
`server.address` to `127.0.0.1` by default, and the published Compose port stays on `127.0.0.1`. Compose
sets `SERVER_ADDRESS=0.0.0.0` inside its own network so other containers can reach the service. Do not
change the default before Article 11.

## Run it

You need Docker Engine 29 with Docker Compose 5, and JDK 25 for the Maven route. Run the commands from
the repository root in a Linux shell. Flyway applies the migrations when the application starts.

To build the image and start Product Service with MariaDB:

```bash
cp .env.example .env
docker compose --env-file .env -f infra/compose/compose.yaml up -d --build --wait --wait-timeout 300
curl 'http://localhost:8080/api/v1/products?size=3&sort=PRICE_ASC'
```

`--build` matters when you switch to another article or change the code. Without it, Compose starts the
image it built before.

To run the service with Maven instead, start only MariaDB. `docker compose up` without a service name
starts Product Service too and takes port 8080. Load `.env` first for the Maven process:

```bash
set -a; source .env; set +a
docker compose --env-file .env -f infra/compose/compose.yaml up -d --wait mariadb
./mvnw -B -ntp verify
./mvnw -B -ntp -pl services/product-service spring-boot:run -Dspring-boot.run.profiles=local
```

In another shell, once the service is running:

```bash
curl 'http://localhost:8080/api/v1/products?size=3&sort=PRICE_ASC'
curl http://localhost:8080/actuator/health
curl http://localhost:8080/actuator/health/liveness
curl http://localhost:8080/actuator/health/readiness
curl -i 'http://localhost:8080/api/v1/products?size=101'
```

The first request returns Adjustable Stool, Task Chair and Writing Desk, with `totalElements` 9 and a
`categoryName` on each product. Product ids are generated when the local sample is seeded and stay the
same on later starts. The last request asks for too large a page and gets an error with the code
`INVALID_REQUEST`. The readiness check includes `product_db`; the liveness check does not, so a database
outage makes the service unready without asking for a restart.

Swagger UI is at `http://localhost:8080/swagger-ui.html`, only in the `local` profile.

To run the packaged jar instead:

```bash
./mvnw -B -ntp -pl services/product-service package
java -jar services/product-service/target/product-service-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

| Profile | Catalog | Default page size | Largest page |
|---|---|---:|---:|
| none | Six categories, no products | 20 | 100 |
| `local` | Six categories, 12 sample products seeded once | 20 | 100 |
| `test` | Fixtures from the test sources, no database | 3 | 5 |

The `none` and `local` profiles need the Compose database and the `.env` values. The page limits are
the `catalog.paging` settings. The service does not start if they contradict each other, if the
database is unreachable, or if the entities do not match the schema that Flyway applied.

## Database

Product Service owns `product_db` and the migrations under `src/main/resources/db/migration`. The
runtime uses the JPA adapter. Flyway runs at application startup and applies
`V1__create_product_catalog.sql` and `V2__seed_categories.sql`; Hibernate runs with
`ddl-auto=validate` and checks the entity mapping against the resulting tables. The `db-migrate`
Maven profile remains available for running the same migrations from the command line.

Start only the local MariaDB 12.3.4 service and apply the schema. `docker compose up` without a service
name also starts Product Service, so name `mariadb` for this command:

```bash
cp .env.example .env
set -a; source .env; set +a
docker compose --env-file .env -f infra/compose/compose.yaml up -d --wait mariadb
./mvnw -B -ntp -pl services/product-service -Pdb-migrate flyway:migrate
```

The Compose service creates only `product_db` and the `product_app` user, whose grants cover only that
schema. The port is bound to `127.0.0.1`. If port 3306 is taken, change `PRODUCT_DB_PORT` in `.env` and
load the file again; the connection URL follows it. `.env` is ignored by Git and `.env.example` holds
local placeholder values.

V1 creates `category`, `product` and Flyway's `flyway_schema_history`, including the unique SKU,
foreign keys, checks and indexes. V2 inserts the six base categories. The `local` profile also saves
the twelve sample products once, when the product table is empty. Running the migration command again,
or starting the application again, reports that the schema is up to date. Reset the local data and stop
both services with:

```bash
docker compose --env-file .env -f infra/compose/compose.yaml down -v
```

The next start creates an empty schema, and the application applies V1 and V2 at startup. The
automated tests start their own disposable `mariadb:12.3.4` containers and do not use `.env` or the
Compose volume. The design is described in [data ownership](../../docs/architecture/data-ownership.md).

## Container

The root `Dockerfile` builds the image in two stages: JDK 25 builds the jar, Spring Boot's `tools` jar
mode splits it into layers, and a Java 25 Alpine JRE runs it as the non-root `app` user. The build
context is the repository root, but the Dockerfile copies only the POMs, the Maven wrapper and
`src/main`. `.dockerignore` keeps `.env`, `.git` and `target` out as well. The image build skips the tests
because they need Docker themselves.

`infra/compose/compose.yaml` builds `product-service`, waits for the MariaDB health check, sets the
`local` profile and connects to `mariadb:3306` with its own URL. The published port stays on
`127.0.0.1`. The service has a memory limit of `512m`, and Compose gives it 25 seconds to stop cleanly.

The readiness check includes `product_db`; the liveness check does not. When the database is down, a
request waits at most 3 seconds for a connection. The `docker-build` CI job builds the image, runs
`docker compose config`, starts the stack, reads the product list and stops it. It pushes nothing.

## API

| Method | Path | Result |
|---|---|---|
| GET | `/api/v1/products` | Page of active products |
| GET | `/api/v1/products/{id}` | One active product; 404 for a draft, archived or missing one |
| GET | `/api/v1/categories` | Category tree |
| GET | `/api/v1/admin/products/{id}` | One product in any status |
| POST | `/api/v1/admin/products` | Creates a draft; 201 with a `Location` header |
| PUT | `/api/v1/admin/products/{id}` | Replaces SKU, name, price and category |
| POST | `/api/v1/admin/products/{id}/publish` | Draft to active |
| POST | `/api/v1/admin/products/{id}/unpublish` | Active to draft |
| POST | `/api/v1/admin/products/{id}/archive` | Draft or active to archived, which is final |
| GET | `/actuator/health` | `{"status":"UP"}` |
| GET | `/actuator/health/liveness` | `{"status":"UP"}` when the process is alive |
| GET | `/actuator/health/readiness` | `{"status":"UP"}` when the application and `product_db` are ready |

The product list takes these query parameters:

| Parameter | Meaning |
|---|---|
| `page` | Starts at 0. A page past the end is empty |
| `size` | More than the largest page is refused with 400 |
| `sort` | `NAME_ASC` (default), `NAME_DESC`, `PRICE_ASC` or `PRICE_DESC` |
| `search` | Part of a name or SKU, any case, at most 120 characters |
| `categoryId` | Includes the categories below it |

A write has four fields: `sku`, `name`, `price` and `categoryId`. The price is a string such as
`"549.00"`, and a JSON number is refused. The server chooses the id and the status. Other fields are
ignored. The service also notes when a product was created and changed, but does not return it yet.
Every product response contains `categoryId` and `categoryName`; the name is always sent even though
the contract marks it optional for older clients.

| Status | When |
|---|---|
| 400 | A field, parameter or category is not valid |
| 404 | The product in the path does not exist, or is not public |
| 409 | The SKU belongs to another product, the status change is not allowed, or another request saved the product after this one loaded it |

## Errors and contract

Every error is a Problem Details body with a stable `code` and a `correlationId`. The
[error codes](../../docs/api/error-codes.md) list them all.

The [OpenAPI contract](../../contracts/openapi/product-service.yaml) describes the API, and a test compares it
with the code. See the [contract notes](../../contracts/openapi/README.md) before you change a route or a
field. The contract is version `1.1.0`. A stale update returns `PRODUCT_VERSION_CONFLICT`.

## Sample catalog

The `local` profile uses the same six categories as Article 04; they come from V2. The twelve sample
products are saved once when the product table is empty. Product ids are generated at that point and
persist; take an id from a list or create response. The category ids are fixed:

| Category | Id |
|---|---|
| Desks | `00000000-0000-0000-0000-000000000001` |
| Seating | `00000000-0000-0000-0000-000000000002` |
| Corner Desks | `00000000-0000-0000-0000-000000000003` |
| Standing Desks | `00000000-0000-0000-0000-000000000004` |
| Electric Standing Desks | `00000000-0000-0000-0000-000000000005` |
| Chairs | `00000000-0000-0000-0000-000000000006` |

Corner Desks and Standing Desks are children of Desks; Electric Standing Desks is a child of
Standing Desks. Chairs is a child of Seating.

| SKU | Name | Price | Category | Status |
|---|---|---:|---|---|
| CHR-MESH-01 | Ergonomic Mesh Chair | 329.00 | Chairs | ACTIVE |
| CHR-TASK-01 | Task Chair | 199.00 | Chairs | ACTIVE |
| CHR-STOOL-01 | Adjustable Stool | 149.00 | Chairs | ACTIVE |
| DSK-CORNER-01 | Corner Desk Oak | 429.00 | Corner Desks | ACTIVE |
| DSK-CORNER-02 | Corner Desk Walnut | 479.00 | Corner Desks | ACTIVE |
| DSK-STAND-01 | Standing Desk Walnut | 649.00 | Standing Desks | ACTIVE |
| DSK-ELEC-01 | Electric Standing Desk Pro | 899.00 | Electric Standing Desks | ACTIVE |
| DSK-ELEC-02 | Electric Standing Desk Lite | 749.00 | Electric Standing Desks | ACTIVE |
| DSK-WRITE-01 | Writing Desk | 279.00 | Desks | ACTIVE |
| DSK-CORNER-03 | Corner Desk Draft | 399.00 | Corner Desks | DRAFT |
| CHR-LOUNGE-01 | Lounge Chair Draft | 559.00 | Chairs | DRAFT |
| CHR-EXEC-01 | Executive Chair Archive | 799.00 | Chairs | ARCHIVED |

Create a product and publish it:

```bash
curl -i -X POST http://localhost:8080/api/v1/admin/products \
  -H 'Content-Type: application/json' \
  -d '{"sku":"DSK-LOCAL-99","name":"Local Test Desk","price":"549.00","categoryId":"00000000-0000-0000-0000-000000000004"}'
curl -X POST http://localhost:8080/api/v1/admin/products/<id>/publish
```

The created product survives a restart. The local seeder runs only when the product table is empty,
so it does not add the sample rows again.

## Code

| Package | Contents |
|---|---|
| `domain` | Products, prices, SKUs and the category tree. No Spring |
| `application` | Use cases, the `ProductWithCategory` read model, page type and repository port |
| `infrastructure` | Sample data, JPA entities, Spring Data repositories and the JPA adapter |
| `infrastructure.persistence` | Hibernate entities and the adapter from `CatalogRepository` to `product_db` |
| `web` | Controllers, DTOs, Problem Details handler, error codes and correlation filter |
| `config` | Wiring, page limits, JSON settings, OpenAPI documentation and the local sample seeder |

The write use cases are transactional. `ProductEntity` has a Hibernate `@Version` column; when two
requests change one product at the same moment, the slower one gets 409 `PRODUCT_VERSION_CONFLICT`. The API
does not carry the version, so an administrator who saves an old form still overwrites a newer change. The public list uses a join fetch for the category and runs paging in MariaDB; the
query-count tests measure two statements without a category filter and three with one. Locking under
contention and stock writes are covered in Article 12.

## Tests

`./mvnw -B -ntp verify` runs 238 unit, slice and full-context tests plus 41 MariaDB tests, and writes a
coverage report to `services/product-service/target/site/jacoco/index.html`. Docker is required for
`verify`. `./mvnw test` runs only the 238 tests that do not start a container or need a database. Some
smaller commands:

```bash
./mvnw -B -ntp -Dgroups=failure-demo verify
./mvnw -B -ntp -pl services/product-service -Dit.test=CatalogPersistenceIT verify
./mvnw -B -ntp -Dtest=CatalogQueryServiceTest test
./mvnw -B -ntp -Dtest=OpenApiContractTest test
./mvnw -B -ntp -Dtest=TopKMeasurement test
```

The first runs the 12 failure demos, including the MariaDB shared-table and N+1 demos; `test` would
stop at the 9 non-container demos. The second runs the normal tests and then only the JPA persistence tests. The third searches real
products. The fourth compares the API with its contract. The fifth compares a full sort with a heap
and is not part of the normal build. The
[testing conventions](../../docs/testing/README.md) say which kind of test to write.
