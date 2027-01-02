# Inventory Service

Inventory Service owns stock and reservations. It is the third Maven module and the third business
schema. Product Service owns names and prices; this service stores `product_id` as an opaque reference
and never asks Product Service whether the product exists. Order Service will call the reservation
methods from Article 13.

The tables live in `inventory_db`; Flyway creates them at startup. The error handling, correlation filter and
security handler are copies of those in the other services.

Anyone may ask whether a product is available. Everything under `/api/v1/admin/inventory` needs the `ADMIN`
role. The [permission matrix](../../docs/security/permission-matrix.md) has the rules for all services.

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
| POST | `/api/v1/admin/inventory/{productId}/adjustments` | `ADMIN` | `200` with the new counts; `409 STOCK_OUT_OF_RANGE` if `onHand` would drop below `reserved` or rise above 1,000,000; `404` if unknown |
| GET | `/api/v1/admin/inventory/low-stock?threshold=5` | `ADMIN` | Items with `onHand - reserved <= threshold`; `threshold` is `0` to `1000000`, default `5` |

`delta` may be zero, which records a count without a change. A reason is always required. Errors use the
format and codes in [API error codes](../../docs/api/error-codes.md).

## How stock changes

`on_hand` is what lies in the warehouse, and `reserved` is what orders already hold. A check constraint keeps
`on_hand >= reserved >= 0`. Each setup and adjustment writes a `stock_movement` row with its reason.

Every change is one guarded statement, and the number of changed rows says whether it worked:

```sql
UPDATE inventory_item SET reserved = reserved + ?, version = version + 1
WHERE product_id = ? AND on_hand - reserved >= ?
```

Three things to keep when you change this code:

- **Do not read the stock row first** in the same transaction. On MariaDB 12.3.4 the update then fails with error
  1020 if someone else changed the row in between, even when there is enough stock.
- **Raise `version` in every update.** Otherwise a JPA entity that was loaded earlier can be saved over the new
  numbers, and reserved units are sold again.
- **Update products in the order of `product_id`.** Two orders with the same products in opposite order deadlock.

## Reservations

`InventoryService` has `reserve`, `release` and `findReservation`. They have no HTTP route; Order Service will use
them from Article 13.

- An order reserves all its lines or none.
- Reserving again for the same order returns the first reservation, also after it was released.
- Releasing twice changes nothing.
- After a deadlock, `reserve` tries the whole transaction again, three times at most.
- `expires_at` is only stored. Article 19 adds the job that uses it.

## Tests

```bash
./mvnw -B -ntp verify
./mvnw -B -ntp -pl services/inventory-service -Dit.test=InventoryPersistenceIT verify
./mvnw -B -ntp -pl services/inventory-service -Dit.test=StockRaceFailureDemoIT verify
./mvnw -B -ntp -pl services/inventory-service -Dit.test=ReservationLockingIT verify
./mvnw -B -ntp -Dgroups=failure-demo verify
```

`StockRaceFailureDemoIT` shows what goes wrong, ten rounds each. `ReservationLockingIT` runs the same race with the
guarded update, `@Version` and `SELECT ... FOR UPDATE`, and writes `target/article12-measurements.txt`. The last two
live in the test sources.

The [root README](../../README.md) has the full stack, and the [contract](../../contracts/openapi/inventory-service.yaml)
is the reviewed API description. Schema background is in
[Data ownership](../../docs/architecture/data-ownership.md).
