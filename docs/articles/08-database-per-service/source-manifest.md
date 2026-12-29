# Article 08: Source Manifest

*Database per Service: Schema Design, ER Diagrams and Flyway Migrations*

The article links to the tag `article-08`. The commit and Release are added here after publication, because
a tag cannot contain its own commit.

| Item | Value |
|---|---|
| Branch | `article/08-database-per-service` |
| Pull request | [Pull request 20](https://github.com/mycplus/java-enterprise-microservices/pull/20) |
| Base | `907a2b4c4a6d6da5ad7d339077298b277b5df97a` on `main` |
| Planned article URL | https://www.mycplus.com/software-development/microservices-database-design/ |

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
