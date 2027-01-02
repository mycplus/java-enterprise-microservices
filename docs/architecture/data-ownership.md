# Data Ownership and Schemas

**Status:** Target logical model for the six business services. `product_db` is the first executable
schema from Article 08 and is mapped by the Product Service runtime from Article 09. Article 11 adds
`user_db`; Article 12 adds `inventory_db`. The other
three business schemas are added with their owning services.

Each service owns one schema and one database user. The local MariaDB server hosts several
schemas, but that is a deployment choice: a schema has one writer, and no service reads another
service's tables. There are no cross-schema foreign keys, views, triggers or joins.

## Ownership map

![Six service boxes own separate schemas; Order holds copies of product and contact values.](diagrams/data-ownership.svg)

*Figure 1. One schema per service. Order keeps copies of product and contact values, not a join.*

| Owner | Schema | Tables in the target model | Notes |
|---|---|---|---|
| User | `user_db` | `customer_profile`, `customer_address` | Built in Article 11. Keycloak owns credentials and roles. User stores the subject link only |
| Product | `product_db` | `category`, `product` | Schema built in Article 08 and mapped in Article 09; no stock or order columns |
| Inventory | `inventory_db` | `inventory_item`, `stock_reservation`, `stock_reservation_line`, `stock_movement` | Built in Article 12. Stock, reservations and the adjustment audit; `product_id` is a reference |
| Order | `order_db` | `orders`, `order_line`, `order_status_history` | Lines, history and snapshots; no Product or User foreign keys |
| Payment | `payment_db` | `payment`, `refund` | Provider references only; no card data and no Order foreign key |
| Notification | `notification_db` | `notification` | Recipient copied from the order; no Order foreign key |
| Keycloak | its own development database | Keycloak-owned | Added in Article 11, outside MariaDB. App services never open it |

The API Gateway, Kafka and Redis hold no persistent business data. The Gateway routes requests;
Kafka carries messages; Redis is a cache that can be rebuilt.

`order_saga` belongs to Article 24. `outbox_message` and `processed_message` belong to Article 23.
They are not part of this model or the Article 08 migration.

## References, copies and joins

A **reference** is a UUID copied across a service boundary. It is never a foreign key and does not
prove that the referenced row still exists. The owning service answers questions about its own data
through its API or messages.

A **snapshot** is a value copied on purpose because later changes must not rewrite history. A
snapshot is not kept in sync with its source. Order uses snapshots for product name, unit price,
currency and line total, and for contact email and shipping address. The values are accepted once
and read from `order_db` alone.

| Change at the owner | What the consumer stores | Kind | Effect on the stored value |
|---|---|---|---|
| Product changes its price or name | `order_line.product_name`, `unit_price`, `currency`, `line_total` | Snapshot | Existing orders keep the old values; new orders copy the new ones |
| User changes a profile or address | `orders.contact_email` and the shipping fields | Snapshot | Existing orders keep the values accepted at checkout |
| Product exists | `inventory_item.product_id`, `stock_reservation_line.product_id`, `order_line.product_id` | Reference | No Product foreign key. Inventory and Order validate their own state |
| Keycloak user exists | `customer_profile.keycloak_subject`, `orders.customer_id` | Reference | No foreign key to Keycloak or User. The subject is the identity link |
| Order exists | `stock_reservation.order_id`, `payment.order_id`, `notification.order_id` | Reference | No Order foreign key; each owner enforces its own uniqueness |

`orders.customer_id` stores the Keycloak subject. User Service maps that subject to one
`customer_profile` through the unique `keycloak_subject`. Order can accept an order without calling
User Service and keeps its own copy of the contact and address values.

## ER diagrams

Each diagram shows only relationships inside its own schema. Reference lines between services are
deliberately absent. Product, User and Inventory are the schemas executed by their articles; Order and
Payment show the target tables for their owning articles.

### Product

![ER diagram: category has a parent; product has unique SKU, price, category and timestamps. One category classifies many products.](diagrams/database-product.svg)

*Figure 2. Product Service owns both tables. Keys and checks cover one row; category cycles stay in the domain.*

The migration is
[`V1__create_product_catalog.sql`](../../services/product-service/src/main/resources/db/migration/V1__create_product_catalog.sql).
`product_db` contains `category`, `product` and Flyway's `flyway_schema_history`. Names use
`utf8mb4_uca1400_as_ci`; `sku`, `status` and `currency` use `ascii_bin`. Identifiers use MariaDB's
native `UUID` type. Prices use `DECIMAL(19,2)` and a USD check.

The database enforces keys, the unique SKU, both foreign keys, the allowed status names, a positive
price, USD currency, the SKU format and names that are more than spaces. A price with a third decimal is
rounded, not rejected; `Money` rejects it. The database does not enforce publication transitions,
archived immutability, name trimming or multi-row category cycles. Most of these rules need earlier
state or several rows, so `Product`, `PublicationStatus` and `CategoryTree` keep them. The `version`
column is Hibernate's optimistic lock in the JPA adapter; it is not part of the domain or the API. A
stale save becomes `PRODUCT_VERSION_CONFLICT` (409).

The indexes cover the active-only list in name and price order, category lookup and the foreign keys.
The JPA list query fetches the category in the page query, runs a separate count query and keeps
`LIMIT` and `OFFSET` in MariaDB. `EXPLAIN` on the product table alone chose `ix_product_status_name`
for the name order and the count, `ix_product_status_price` for price order and `ix_product_category`
for a category subtree; a name search still examines the matching active rows because a non-prefix
substring cannot use a normal B-tree lookup. The page statement joins `category` and returns all
product columns, so its plan is not covered by the name index. The query-count test measures two
statements without a category filter and three with one.

Java and MariaDB do not order every name or UUID tie the same way. With `utf8mb4_uca1400_as_ci`,
Éclair sorts before Zebra; Java's `CASE_INSENSITIVE_ORDER` sorts Éclair after Zebra. MariaDB compares
UUID bytes, while `UUID.compareTo` compares signed bits, so a same-name tie can reverse. The API keeps
id as the last sort key and uses MariaDB's order after Article 09.

There is no `slug` column and no unique category name. The domain and API have neither, and equal
category names are allowed today.

### User

![ER diagram: customer_profile has a unique keycloak_subject and default address; one profile owns many customer_address rows.](diagrams/database-user.svg)

*Figure 3. A profile owns its addresses. The single default pointer gives at most one default, checked in the User transaction.*

The migration is
[`V1__create_user_schema.sql`](../../services/user-service/src/main/resources/db/migration/V1__create_user_schema.sql).
`customer_profile` has a UUID id, a unique `keycloak_subject` in ASCII binary collation, a required
email and a nullable `default_address_id`. `customer_address` has a UUID id, its owning
`customer_profile_id`, the recipient and address fields, and a two-letter uppercase `country`.
The default pointer has a foreign key to `customer_address`, but that key only proves the address
exists. The User transaction proves the address belongs to the same profile before it changes the
pointer. Deleting the default address clears the pointer in the same transaction.

The User Service takes the subject only from the validated access token. `GET /api/v1/users/me` never
creates a profile; `PUT` upserts one with a single MariaDB `INSERT ... ON DUPLICATE KEY UPDATE`, so two
first requests cannot race a read-then-insert. Address reads and writes are scoped by the profile id;
an address that belongs to another customer and an address that does not exist produce the same 404.
Keycloak credentials, roles and sessions are never stored in `user_db`.

### Inventory

![ER diagram: inventory_item has on_hand, reserved and version; one reservation has many lines; stock_movement records each adjustment. product_id is an opaque reference.](diagrams/database-inventory.svg)

*Figure 4. Inventory owns stock, reservations and adjustment history. It stores product_id as a reference, with no Product price or name.*

The migrations are
[`V1__create_inventory_schema.sql`](../../services/inventory-service/src/main/resources/db/migration/V1__create_inventory_schema.sql)
and [`V2__seed_inventory_item.sql`](../../services/inventory-service/src/main/resources/db/migration/V2__seed_inventory_item.sql).
`inventory_item` has a UUID `product_id`, `on_hand`, `reserved` and `version`, with
`on_hand >= reserved >= 0` and `reserved >= 0` as check constraints. `stock_reservation` has a UUID id,
a unique `order_id`, a status of `HELD` or `RELEASED`, and `expires_at`. One reservation has many
`stock_reservation_line` rows, each with a quantity greater than zero; the only foreign key in the
schema is from a line to its reservation. `stock_movement` records every setup and adjustment with the
signed `delta`, `on_hand_after`, the required reason and `occurred_at`. It was added to the target
model in Article 12 because BR-15 asks for a record of every adjustment and the earlier tables had no
place for it. `product_id` on movements and reservation lines is a plain reference: Product is another
schema, and the audit trail is not a child of the current stock row.

The `version` column is there for the optimistic comparison in the article's tests. The production
guarded updates do not read or change it. The seed gives product `00000000-0000-0000-0000-000000000001`
five units and an `Initial stock` movement, so the local stack has something to show at the lowest
default low-stock threshold.

### Order

![ER diagram: orders holds contact and address copies; order_line keeps name and price snapshots; order_status_history records changes.](diagrams/database-order.svg)

*Figure 5. Order owns its lines, history and snapshots. A later Product or User change cannot rewrite an accepted order.*

### Payment

![ER diagram: payment has a unique order_id and provider idempotency key; refund has a unique order_id and one payment. No card data.](diagrams/database-payment.svg)

*Figure 6. Payment owns charges and refunds, with provider references and an opaque order_id. It stores no card data.*

## Migrations

Flyway owns every schema. Each service keeps its migration files under
`services/<service>/src/main/resources/db/migration/` and has its own `flyway_schema_history` table
inside its schema. Applied migrations are never edited; later schema changes add a new version.

Article 08 applies the Product migration through the Maven profile `db-migrate` against the local
Compose database and from an empty `mariadb:12.3.4` container in the integration test. Article 09 runs
Flyway at application startup and checks the entity mapping with `ddl-auto=validate`. V1 stays
unchanged; `V2__seed_categories.sql` inserts the six base categories. The `local` profile seeds its
sample products once when the table is empty.

Article 11 adds `user_db` and its V1 migration. `infra/mariadb/init/10-create-user-db.sh` creates the schema
and its user when the MariaDB volume is empty, and can be run by hand on an older volume.

Article 12 adds `inventory_db` with V1 and V2. `infra/mariadb/init/11-create-inventory-db.sh` creates the
schema and its user when the volume is empty, and can be run by hand on an older volume. The seed is a
migration, so it is applied once to a new schema and is not part of the `local` profile.

Keycloak does not use this MariaDB. Keycloak 26.8 supports MariaDB 11.8 and older long-term releases, not
12.3, and creating its tables there took over ten minutes on a slow disk. In the local stack it keeps its
data in the development database that `start-dev` brings, in the volume `keycloak-data`. Production needs a
database from Keycloak's [supported list](https://www.keycloak.org/server/db).

The local database is reset with `docker compose ... down -v`; the initialization scripts run again
only when the data volume is empty.

The command and the connection variables are documented in the
[Product Service README](../../services/product-service/README.md) and the
[root README](../../README.md).
