# Product Service

Product Service owns products, categories, publication status and prices. It does not own stock,
reservations, orders or payments.

## Article 05 state

The service is a runnable Spring Boot 4.2.1 application. It exposes the catalog built in Article 04
over HTTP: public product and category reads, admin product writes and a health endpoint. Products
still live in memory.

**Admin writes are unauthenticated until Article 11. This service is for local use only; do not
expose it to a network.** The admin routes are under `/api/v1/admin/products` and have no login,
roles or other access control in this article.

The `domain` package holds products, value types and the validated category tree. The `application`
package holds the repository port, the generic page, product queries, top-k selection and
`CatalogAdminService` with its typed exceptions. The `infrastructure` package holds the in-memory
catalog and the local sample catalog. The `web` package holds controllers, request and response
DTOs, their mapper and HTTP status mapping. The `config` package wires the framework-free services,
the paging properties and the strict string coercion.

The category tree rejects duplicate ids, missing parents and cycles when it is built. Breadth-first
and depth-first traversal visit each category once; roots and siblings are ordered by name and then
id. Public catalog reads return only active products. A category filter includes the categories
below the selected one.

The in-memory catalog checks category existence and SKU ownership on every save. It keeps one product
per id and one product per SKU, and it allows a product to replace itself. Its categories are fixed
when it is created, and it is not thread-safe. Product filtering, sorting and paging scan the
in-memory product list; Articles 08 and 09 move that work into the database.

## Run it

You need JDK 25. Run these commands from the repository root in a Linux shell.

Build and test:

```bash
./mvnw -B -ntp verify
```

Start the application with the local sample catalog:

```bash
./mvnw -B -ntp -pl services/product-service spring-boot:run -Dspring-boot.run.profiles=local
```

The service listens on port 8080. In another shell, request a page of products:

```bash
curl 'http://localhost:8080/api/v1/products?size=3&sort=PRICE_ASC'
```

The response is a page of active products. The first page contains Adjustable Stool at `149.00`,
Task Chair at `199.00` and Writing Desk at `279.00`, with `totalElements` 9 and `totalPages` 3.
Product ids are generated at startup, so their values differ between runs.

Check health:

```bash
curl http://localhost:8080/actuator/health
```

The response is `{"status":"UP"}` with content type
`application/vnd.spring-boot.actuator.v3+json`. Only the aggregate health endpoint is exposed;
`/actuator`, `/actuator/env`, `/actuator/beans` and the liveness and readiness groups return 404.

Package the executable jar instead of using the Maven goal:

```bash
./mvnw -B -ntp -pl services/product-service package
java -jar services/product-service/target/product-service-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

## Profiles and paging

| Profile | Repository content | Default page size | Maximum page size |
|---|---|---:|---:|
| default | Six categories, no products | 20 | 100 |
| `local` | Six categories and 12 sample products | 20 | 100 |
| `test` | Fixtures from test sources | 3 | 5 |

The `local` profile selects the sample repository bean. The `test` profile gets its repository from
the test configuration, so sample products never enter the test suite. The default profile keeps the
categories so the category tree and admin writes work without sample products.

Paging and search limits are configuration under `catalog.paging`:

| Property | Default | Meaning |
|---|---:|---|
| `catalog.paging.default-page` | 0 | Page used when the request omits `page` |
| `catalog.paging.default-size` | 20 | Page size used when the request omits `size` |
| `catalog.paging.max-size` | 100 | Largest page a client may request; a larger value is 400 |

`page` is zero-based. A page beyond the end returns 200 with an empty `content` array and the real
totals. `sort` accepts only `NAME_ASC` (the default), `NAME_DESC`, `PRICE_ASC` and `PRICE_DESC`.
Search matches names and SKUs, ignores case and trims surrounding space; more than 120 characters
after trimming is 400. A filter for an unknown category returns an empty page. The in-memory query
still scans every product; the page size does not change that cost.

## API

| Method | Path | Result |
|---|---|---|
| GET | `/api/v1/products` | Page of active products; query `page`, `size`, `sort`, `search`, `categoryId` |
| GET | `/api/v1/products/{id}` | Active product; 404 for a draft, archived or missing product |
| GET | `/api/v1/categories` | Category tree as an array of roots with nested `children` |
| GET | `/api/v1/admin/products/{id}` | Any-status product for an administrator |
| POST | `/api/v1/admin/products` | Create a DRAFT; 201 with a relative `Location` header |
| PUT | `/api/v1/admin/products/{id}` | Replace SKU, name, price and category; preserve id and status |
| POST | `/api/v1/admin/products/{id}/publish` | DRAFT or ACTIVE to ACTIVE |
| POST | `/api/v1/admin/products/{id}/unpublish` | ACTIVE to DRAFT |
| POST | `/api/v1/admin/products/{id}/archive` | DRAFT or ACTIVE to ARCHIVED |
| GET | `/actuator/health` | `{"status":"UP"}` |

A product response has `id`, `sku`, `name`, `price`, `categoryId` and `status`. Price is a JSON
decimal string with two decimals and is always USD; no currency property is sent. Status is
`DRAFT`, `ACTIVE` or `ARCHIVED`. A page envelope has `content`, `page`, `size`, `totalElements` and
`totalPages`.

Admin writes use one request shape with four fields: `sku`, `name`, `price` and `categoryId`. There
is no `id`, `status` or `currency` field. The server generates the id and starts every new product
as DRAFT. Extra JSON properties are ignored, so a client trying to send `id` or `status` gets the
server values instead. A JSON number for `price` is rejected by the Jackson coercion configuration;
prices are strings.

SKU format is 3 to 24 uppercase letters, digits and single hyphens between groups. Name is at most
120 characters, price is a positive decimal with at most 17 integer digits and two decimal places.
A name with surrounding whitespace is stripped by the domain, so a trailing newline is accepted; an
embedded or remaining control character passes the DTO's basic checks and is still rejected by the
domain, which returns 400 through `InvalidProductException`. An unknown category on create or update
is 400. A SKU already used by another product is 409. Editing an archived product or repeating an
illegal status action is 409. Unknown admin products are 404.

The status rules come from the domain. DRAFT and ACTIVE can move between those states. Both can be
archived, and an archived product is terminal. A repeated action is rejected rather than treated as a
no-op. There is no DELETE; archiving is the end state. There is no admin list endpoint, and there is
no partial PATCH.

The response body for an error is Spring Boot's temporary default. Article 06 adds one global error
handler, RFC 9457 Problem Details, stable error codes and correlation ids. OpenAPI and Swagger UI
arrive in the same article. Do not build a client against the present error body.

## Sample catalog

The `local` profile uses the same six categories as Article 04. Product ids are generated at startup;
take an id from a list or create response. The category ids are fixed:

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

A create request for a draft product looks like this:

```bash
curl -i -X POST http://localhost:8080/api/v1/admin/products \
  -H 'Content-Type: application/json' \
  -d '{"sku":"DSK-LOCAL-99","name":"Local Test Desk","price":"549.00","categoryId":"00000000-0000-0000-0000-000000000004"}'
```

The response is 201 with a `Location` such as `/api/v1/admin/products/<id>`. The product does not
appear on the public routes until `POST /api/v1/admin/products/<id>/publish` succeeds.

## Tests and failure demo

```bash
./mvnw -B -ntp verify
```

The suite contains 148 tests: the 106 domain and catalog tests from Articles 03 and 04 plus 42 tests
added in Article 05. API tests use full-context MockMvc with the test fixture repository. Health tests use the
default profile and check that only `/actuator/health` is exposed. Admin tests isolate their
in-memory state after the class.

Run only the failure-demo group:

```bash
./mvnw -B -ntp -Dgroups=failure-demo test
```

This runs the two Article 03 demos (naive price/SKU acceptance and binary-double exactness), the
category-cycle demo, the top-ten sort-versus-heap demo and the request-body binding demo: five
tests. The new demo shows that a request bound to an entity-shaped record accepts a client-chosen id
and status. The real endpoint's request DTO does not contain either field, and its test sends a body
with the same six-field shape and gets a server id and DRAFT. The naive controller lives only in
test sources, outside the application's scanned package.

The optional top-k measurement remains available:

```bash
./mvnw -B -ntp -Dtest=TopKMeasurement test
```

The category tree command still prints both traversal orders:

```bash
./mvnw -B -ntp -Dtest=CategoryTreeTest test
```

## Not here yet

- No database, JPA adapter, schema or transaction. The in-memory catalog is lost on restart and is
  not safe for concurrent writers. Articles 08 and 09 replace the adapter.
- No authentication or authorization. Admin writes are open until Article 11.
- No OpenAPI contract, Swagger UI, global exception handler, Problem Details, error-code catalog or
  correlation id. Article 06 adds them, and Article 07 reorganizes the tests.
- No liveness or readiness probe groups, Dockerfile, Compose file, metrics or logging format.
  Article 10 adds container checks, Article 21 structured logging, Article 22 metrics and Article 25
  probes.
- No admin list, category write, delete, PATCH, rate limiting, CORS, idempotency key or optimistic
  locking.

The Maven distribution is 3.10.3, pinned by the Maven Wrapper 3.4.0 in `.mvn/wrapper`. The wrapper
checks the downloaded distribution against the SHA-256 in `maven-wrapper.properties`.
