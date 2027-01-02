# Inventory Service

Inventory Service owns stock and reservations. It is the third Maven module and the third business
schema. Product Service owns names and prices; this service stores `product_id` as an opaque reference
and never asks Product Service whether the product exists. Order Service will call the reservation
methods from Article 13.

Stock, reservations, reservation lines and stock movements live in the owned `inventory_db` schema.
Flyway applies `V1__create_inventory_schema.sql` and the desk seed in
`V2__seed_inventory_item.sql` at startup. Hibernate checks the `inventory_item` mapping with
`ddl-auto=validate`. Reads use Spring Data JPA; every write that can race uses one guarded SQL statement
in an explicit transaction.

## Security

`GET /api/v1/inventory/{productId}/availability` is public and advisory. It answers only whether at least
one unit is available, never how many. `/api/v1/admin/inventory/**` needs an access token with the
`ADMIN` role from Keycloak. There is no reservation route yet: `reserve` and `release` are application
methods, called from tests in this article.

`application.yml` says which tokens are accepted, and
[SecurityConfiguration](src/main/java/com/mycplus/platform/inventory/security/SecurityConfiguration.java)
who may call what. The [permission matrix](../../docs/security/permission-matrix.md) and
[threat model](../../docs/security/threat-model.md) have the full rules and the limits. Inventory copies
the error handler, correlation filter and security handler of the other services; it shares no module
with them.

## Run it

You need Docker Engine 29 with Docker Compose 5, and JDK 25 for the Maven route. Run the commands from
the repository root in a Linux shell. Flyway applies the schema when the service starts.

```bash
cp .env.example .env
docker compose --env-file .env -f infra/compose/compose.yaml up -d --build --wait
curl http://localhost:8082/actuator/health/readiness
```

If you come from Article 11, add the `INVENTORY_DB_*` lines from `.env.example` to `.env` and run the
inventory schema script on the existing volume; the [root README](../../README.md) has the commands.

To run only this service with Maven, start MariaDB and Keycloak:

```bash
set -a; source .env; set +a
docker compose --env-file .env -f infra/compose/compose.yaml up -d --wait mariadb keycloak
./mvnw -B -ntp verify
./mvnw -B -ntp -pl services/inventory-service spring-boot:run -Dspring-boot.run.profiles=local
```

Open `http://localhost:8082/swagger-ui.html` through `localhost`. Click **Authorize**, sign in as `admin`
(the password is `DEMO_ADMIN_PASSWORD` in `.env`), then:

1. Call `POST /api/v1/admin/inventory` with a product id, an `onHand` count and a reason.
2. Call `POST /api/v1/admin/inventory/{productId}/adjustments` with a positive or negative `delta` and a
   reason.
3. Call `GET /api/v1/admin/inventory/low-stock` to see the items at or below the threshold.
4. Call `GET /api/v1/inventory/{productId}/availability` without a token.

The desk from the catalog, `00000000-0000-0000-0000-000000000001`, is seeded with five units and an
`Initial stock` movement:

```bash
curl http://localhost:8082/api/v1/inventory/00000000-0000-0000-0000-000000000001/availability
```

## API

| Method | Path | Who | Result |
|---|---|---|---|
| GET | `/api/v1/inventory/{productId}/availability` | anyone | `200` with `productId` and `available` only; unknown product is `available: false` |
| POST | `/api/v1/admin/inventory` | `ADMIN` | `201` with `Location`; sets up stock and the initial movement; duplicate product is `409 INVENTORY_ITEM_EXISTS` |
| GET | `/api/v1/admin/inventory/{productId}` | `ADMIN` | `200` with exact `onHand`, `reserved` and `available`; unknown is `404 INVENTORY_ITEM_NOT_FOUND` |
| POST | `/api/v1/admin/inventory/{productId}/adjustments` | `ADMIN` | `200` with the new counts; `409 STOCK_BELOW_RESERVED` if `onHand` would drop below `reserved`; `404` if unknown |
| GET | `/api/v1/admin/inventory/low-stock?threshold=5` | `ADMIN` | Items with `onHand - reserved <= threshold`; `threshold` is `0` to `1000000`, default `5` |

`onHand` is `0` to `1000000`; `delta` is `-1000000` to `1000000` (zero is allowed and audited); a reason
is required, trimmed, 1 to 255 characters and has no control characters. Low-stock items are sorted by
available units ascending, then by product id, so administrators see the empty rows first. All errors use
the shared Problem Details format; the inventory codes are in
[API error codes](../../docs/api/error-codes.md).

## Stock and its audit trail

`on_hand` is the physical count, `reserved` the units promised to HELD reservations, and
`available = on_hand - reserved`. A check constraint keeps `on_hand >= reserved >= 0`; another keeps
`reserved >= 0`. Setting up stock and every adjustment write one `stock_movement` row with the signed
`delta`, the `on_hand_after` value, the reason and a UTC timestamp. BR-15 asks for this record; the
movement table has no HTTP route yet.

The `version` column exists for the optimistic comparison in the tests. The production guarded
statements neither read nor change it. The JPA read paths load the column, but no production path
writes it.

## Reservations

There is no HTTP route for reserving or releasing stock in this article. These are the application
methods; Order Service will call them once service tokens arrive in Article 13.

```java
ReservationView reserve(UUID orderId, List<ReservationLine> lines, Instant expiresAt)
ReservationView release(UUID orderId)
Optional<ReservationView> findReservation(UUID orderId)
```

The rules:

- `order_id` is unique. Calling `reserve` again for the same order returns the first reservation as
  stored, including after it was released; it does not reserve again or move its expiry.
- Duplicate product ids in one order are merged. Lines are sorted by `product_id`, and stock rows are
  updated in that order, so two orders with the same products cannot deadlock on opposite orders.
- One transaction stores the header, moves every line from available to reserved with a guarded update,
  then stores the lines. If any line does not have enough stock, the transaction rolls back: the earlier
  lines keep their stock and the order holds nothing.
- The guarded update is the first statement in the transaction that touches the stock row. A plain
  `SELECT` before it would create a snapshot; on MariaDB 12.3.4, an update after another transaction
  commits to that row fails with error 1020 even when the guard is true. That is why the write path reads
  nothing before it updates.
- `release` reads the reservation first, then in one write transaction changes `HELD` to `RELEASED` only
  if it still is HELD, and returns the reserved units only when that status change happened. Calling it
  again changes nothing. Unknown order is `ReservationNotFoundException`; unknown order on the HTTP API
  does not exist because there is no route.
- `expires_at` is stored in UTC as given. Nothing expires or confirms a reservation yet; the job comes
  in Article 19.
- A deadlock (error 1213) rolls back the whole reservation transaction. The production path retries the
  whole transaction up to three attempts (two retries); the unique `order_id` index can still produce
  one under heavy concurrent inserts, and sorted row order removes the lock-order deadlock between
  products.

## Choosing the update

Production uses the guarded update, exactly:

```sql
UPDATE inventory_item SET reserved = reserved + ?
WHERE product_id = ? AND on_hand - reserved >= ?
```

One changed row means the reservation is held; zero changed rows means not enough stock and is not an
error to retry. The optimistic (`@Version`, five attempts) and pessimistic (`SELECT ... FOR UPDATE`)
versions live in the test sources only. `ReservationLockingIT` runs the same race through all three and
writes `target/article12-measurements.txt`.

The two test-only versions change stock rows only; the test records the orders they accepted after the
race, so the same stored-row invariant can be checked for all three. The production guarded reservation
also stores its header and lines in the same transaction.

The defaults matter. MariaDB 12.3.4 runs `REPEATABLE READ` with `innodb_snapshot_isolation=ON`, so a naive
read-check-write raises error 1020 instead of overselling. With the setting off (MySQL and older MariaDB),
the same naive code commits both orders for one unit. A concurrent `@Version` conflict on MariaDB 12.3.4
surfaces as `JpaSystemException` with a `SnapshotIsolationException` cause, not
`OptimisticLockingFailureException`; the test-only retry catches both. A stale version saved in a later
transaction does raise `ObjectOptimisticLockingFailureException` as usual. `StockRaceFailureDemoIT`
(`failure-demo`) prints all of this in ten rounds per race.

## Tests

```bash
./mvnw -B -ntp verify
./mvnw -B -ntp -pl services/inventory-service -Dit.test=InventoryPersistenceIT verify
./mvnw -B -ntp -pl services/inventory-service -Dit.test=StockRaceFailureDemoIT verify
./mvnw -B -ntp -pl services/inventory-service -Dit.test=ReservationLockingIT verify
./mvnw -B -ntp -Dgroups=failure-demo verify
```

The first runs every module's unit tests and container tests. The inventory integration tests each start
their own `mariadb:12.3.4` container; `verify` also starts the one Keycloak container used by User
Service's real sign-in test. `InventoryPersistenceIT` covers the schema, the audit rows, the reservation
rules, concurrent duplicate orders, release idempotency and 16 orders racing for 8 units in 10 rounds.
`ReservationLockingIT` adds the optimistic and pessimistic comparison, the Spring exception mapping and
the pessimistic wait. The web, security and OpenAPI tests run without Docker.

The [root README](../../README.md) has the full stack, and the [contract](../../contracts/openapi/inventory-service.yaml)
is the reviewed API description. Schema background is in
[Data ownership](../../docs/architecture/data-ownership.md).
