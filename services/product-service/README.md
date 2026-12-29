# Product Service

Product Service owns products, categories, publication status and prices. It does not own stock,
reservations, orders or payments.

It is a Spring Boot 4 application with a REST API. Products are kept in memory, so a restart brings back
the starting catalog.

**The admin routes have no login until Article 11.** For that reason `application.yml` sets
`server.address` to `127.0.0.1`, and only your own machine can connect. Do not change it before then.

## Run it

You need JDK 25. Run the commands from the repository root in a Linux shell.

```bash
./mvnw -B -ntp verify
./mvnw -B -ntp -pl services/product-service spring-boot:run -Dspring-boot.run.profiles=local
```

In another shell:

```bash
curl 'http://localhost:8080/api/v1/products?size=3&sort=PRICE_ASC'
curl http://localhost:8080/actuator/health
curl -i 'http://localhost:8080/api/v1/products?size=101'
```

The first request returns Adjustable Stool, Task Chair and Writing Desk, with `totalElements` 9. Product
ids are generated at startup and differ between runs. The last request asks for too large a page and
gets an error with the code `INVALID_REQUEST`.

Swagger UI is at `http://localhost:8080/swagger-ui.html`, only in the `local` profile.

To run the packaged jar instead:

```bash
./mvnw -B -ntp -pl services/product-service package
java -jar services/product-service/target/product-service-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

| Profile | Catalog | Default page size | Largest page |
|---|---|---:|---:|
| none | Six categories, no products | 20 | 100 |
| `local` | Six categories, 12 sample products | 20 | 100 |
| `test` | Fixtures from the test sources | 3 | 5 |

The page limits are the `catalog.paging` settings. The service does not start if they contradict each
other.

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
ignored. The service also records internal `createdAt` and `updatedAt` instants from an injected
`Clock`; they are not in the response or the API contract.

| Status | When |
|---|---|
| 400 | A field, parameter or category is not valid |
| 404 | The product in the path does not exist, or is not public |
| 409 | The SKU belongs to another product, or the status change is not allowed |

## Errors and contract

Every error is a Problem Details body with a stable `code` and a `correlationId`. The
[error codes](../../docs/api/error-codes.md) list them all.

The [OpenAPI contract](../../contracts/openapi/product-service.yaml) describes the API, and a test compares it
with the code. See the [contract notes](../../contracts/openapi/README.md) before you change a route or a
field.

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

Create a product and publish it:

```bash
curl -i -X POST http://localhost:8080/api/v1/admin/products \
  -H 'Content-Type: application/json' \
  -d '{"sku":"DSK-LOCAL-99","name":"Local Test Desk","price":"549.00","categoryId":"00000000-0000-0000-0000-000000000004"}'
curl -X POST http://localhost:8080/api/v1/admin/products/<id>/publish
```

## Code

| Package | Contents |
|---|---|
| `domain` | Products, prices, SKUs and the category tree. No Spring |
| `application` | Use cases, the page type and the repository interface. No Spring |
| `infrastructure` | The in-memory catalog and its sample data |
| `web` | Controllers, DTOs, Problem Details handler, error codes and correlation filter |
| `config` | Wiring, page limits, JSON settings and OpenAPI documentation |

The in-memory catalog lets one request at a time touch its maps. Two administrators who edit the same
product can still overwrite each other. Articles 08 and 09 bring a database.

## Tests

`./mvnw -B -ntp verify` runs the 231 domain, service, slice and full-context tests, then writes the
JaCoCo report to `target/site/jacoco/index.html` in this service. No coverage percentage gates the
build. Four smaller commands:

```bash
./mvnw -B -ntp -Dgroups=failure-demo test
./mvnw -B -ntp -Dtest=CatalogQueryServiceTest test
./mvnw -B -ntp -Dtest=ProductControllerWebTest test
./mvnw -B -ntp -Dtest=OpenApiContractTest test
```

The first shows what goes wrong without the code from each article, including two demos of Boot's
default error responses and the Article 07 draft-visibility defect. The second runs the state-based
query tests with real products. The third runs the public controller slice with a mocked query
service. The fourth compares the generated API document with the checked-in contract. The
[testing conventions](../../docs/testing/README.md) explain the levels, builders, test clock and
failure demos.
