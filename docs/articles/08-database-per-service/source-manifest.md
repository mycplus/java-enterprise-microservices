# Article 08: Source Manifest

*Database per Service: Schema Design, ER Diagrams and Flyway Migrations*

The [published article](https://www.mycplus.com/software-development/microservices-database-design/) links to the tag `article-08`.

| Item | Value |
|---|---|
| Tag | [`article-08`](https://github.com/mycplus/java-enterprise-microservices/tree/article-08), annotated, object `45c51dfe2c6219c9aa209ef5728a1eb5e51a6bc6` |
| Commit | `b55fd73ec5c6d08367a507979a6124e327cd8c58` |
| Tree | `e9441feb4d587319bcca878018d2d0f56a2cea8e` |
| Merged | [Pull request 20](https://github.com/mycplus/java-enterprise-microservices/pull/20), 2026-12-29 20:17:58 UTC |
| Release | [article-08](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-08) |
| Branch | `article/08-database-per-service` |
| Changes | [Since `article-07`](https://github.com/mycplus/java-enterprise-microservices/compare/article-07...article-08) |

## Code shown in the article

| Subject | File | Lines |
|---|---|---|
| A shared product table breaks both readers | `services/product-service/src/test/java/com/mycplus/article08/naive/SharedProductTableFailureDemoIT.java` | 70 to 78 |
| Keys and checks of the product table | `services/product-service/src/main/resources/db/migration/V1__create_product_catalog.sql` | 31 to 43 |
| A MariaDB container for the tests | `services/product-service/src/test/java/com/mycplus/platform/product/persistence/ProductSchemaIT.java` | 39 to 44 |

The article also links to `docs/architecture/data-ownership.md` and to the whole migration. Its setup commands
use `infra/compose/compose.yaml` and `.env.example`.

## Tests

`./mvnw -B -ntp verify` runs 260 tests: the 234 from `article-07` and 26 that need Docker.

- `ProductSchemaIT`, 24 tests, migrates an empty MariaDB and checks the history, the constraints and
  indexes, and the errors for bad rows.
- `SharedProductTableFailureDemoIT`, 2 tests, shows two readers breaking on one shared table, and an order
  that keeps its copied values.

`./mvnw test` runs the 234 tests that do not need Docker.
