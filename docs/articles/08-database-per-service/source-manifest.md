# Article 08: Source Manifest

*Database per Service: Schema Design, ER Diagrams and Flyway Migrations*

The article uses the planned tag `article-08`, which does not exist yet. The tag cannot contain its own
commit hash; the commit and Release are recorded on `main` after the Claude audit, merge and tag.

| Item | Value |
|---|---|
| Branch | `article/08-database-per-service` |
| Pull request | [pull request 20](https://github.com/mycplus/java-enterprise-microservices/pull/20) |
| Base | `907a2b4c4a6d6da5ad7d339077298b277b5df97a` on `main`, 2026-12-29 |
| Planned tag | `article-08` (not created at DRAFT_READY) |
| Planned article URL | https://www.mycplus.com/software-development/microservices-database-design/ (404 at check) |
| Previous article | [Article 07](https://www.mycplus.com/programming/java/spring-boot-unit-testing-junit-mockito/) uses tag `article-07` |

## Code shown in the article

| Subject | File | Lines |
|---|---|---|
| A shared product table breaks both readers | `services/product-service/src/test/java/com/mycplus/article08/naive/SharedProductTableFailureDemoIT.java` | 70 to 78 |
| Product constraints and indexes | `services/product-service/src/main/resources/db/migration/V1__create_product_catalog.sql` | 31 to 42 |
| A MariaDB container and Flyway migration from empty | `services/product-service/src/test/java/com/mycplus/platform/product/persistence/ProductSchemaIT.java` | 39 to 60 |
| Duplicate SKU rejected without changing the first row | `services/product-service/src/test/java/com/mycplus/platform/product/persistence/ProductSchemaIT.java` | 180 to 198 |

## Linked or named but not quoted in full

| Subject | File |
|---|---|
| Ownership map, references, snapshots and ER diagrams | `docs/architecture/data-ownership.md` |
| MariaDB 12.3.4 service, named volume and health check | `infra/compose/compose.yaml` |
| Local placeholder connection values | `.env.example` |
| Migration and test commands | `services/product-service/README.md`, `README.md` |
| Test levels and failure-demo command | `docs/testing/README.md` |
| Architecture overview link | `docs/architecture/overview.md` |
| Database tests and failure demo | `ProductSchemaIT.java`, `SharedProductTableFailureDemoIT.java` under `services/product-service/src/test/java/` |
| Product migration | `services/product-service/src/main/resources/db/migration/V1__create_product_catalog.sql` |

## Tests

`./mvnw -B -ntp verify` runs **234** unit, slice and full-context tests in Surefire and **22** MariaDB tests
in Failsafe, **256 tests** in total. The baseline on `main` `907a2b4` was 234 tests in 35 classes. No
existing test was removed or rewritten. The new tests are:

- `ProductSchemaIT`: 20 Failsafe tests. It starts an empty `mariadb:12.3.4` container with
  Testcontainers, runs the real V1 migration with Flyway 12.11.0 and `flyway-mysql` as `product_app`,
  checks the one history row, table columns, constraints and indexes, and proves duplicate SKU,
  invalid SKU, price, currency, status, name, missing or self parent, restricted category delete and
  cross-schema table creation fail for the named reason.
- `SharedProductTableFailureDemoIT`: 2 Failsafe tests tagged `failure-demo`. They use test-only
  tables to show one shared table breaking two readers and owned tables with an order snapshot
  surviving a Product-only change.

`./mvnw -B -ntp test` runs the 234 tests that do not start Docker. From Article 08, the failure-demo
command is:

```bash
./mvnw -B -ntp -Dgroups=failure-demo verify
```

It runs the 9 older Surefire demos plus the 2 MariaDB demos. The older `-Dgroups=failure-demo test`
stops at 9 because Failsafe tests run only in `verify`.

The fresh-clone setup check ran on 2026-12-29 from branch head `e5a0d6f` with Docker Engine 29.10.2,
API 1.57 and Docker Compose 5.8.1. It copied `.env.example` to the ignored `.env`, started
`mariadb:12.3.4` with Compose, applied V1 with the `db-migrate` Maven profile, verified the tables
and the duplicate-SKU error 1062 for `uq_product_sku`, and ran `./mvnw -B -ntp verify`: 234 Surefire
and 22 Failsafe tests passed in 2:30. The Compose container and volume were removed afterwards.

## Checkpoint and evidence

The duplicate error in the article is the one observed from the migrated Compose database:

```text
ERROR 1062 (23000): Duplicate entry 'DSK-FRESH-01' for key 'uq_product_sku'
```

The migration creates only `category`, `product` and Flyway's `flyway_schema_history` in
`product_db`. The service user has all privileges on `product_db.*` only; root over TCP is refused;
the Product Service runtime still uses the in-memory catalog.

## Coverage

JaCoCo 0.8.16 remains report-only at `verify`, with no threshold and no exclusions. The new tests do
not execute Java main code, so the report is unchanged: 92.97% lines (793 of 853), 86.65% branches
(318 of 367), 97.10% methods (201 of 207) and 92.06% instructions (3908 of 4245) across 39 classes.

## Repository records

`docs/architecture/data-ownership.md` contains the ownership map, reference and snapshot rules, and
ER diagrams for Product, User, Inventory, Order and Payment. The SVGs are in
`docs/architecture/diagrams/`. The root README, Product Service README, `CONTRIBUTING.md`,
`docs/testing/README.md` and `docs/architecture/overview.md` link or describe the database setup,
test levels and ownership rules.

Article 08 provisions only `product_db` and `product_app`. Product Service runtime uses MariaDB only
after Article 09 adds JPA, the DataSource and Flyway startup. Article 10 owns the Product Service
image and its Compose service. Outbox and inbox tables arrive in Article 23, and `order_saga` in
Article 24. No slug column or unique category name is added.

The independent DeepSeek pre-audit review is not the Claude audit; no tag, Release or WordPress
publication exists for Article 08.
