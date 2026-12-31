# Article 09: Source Manifest

*Spring Data JPA and Hibernate with MariaDB: Mapping, Transactions and the N+1 Problem*

The article links to the tag `article-09`. The commit and Release are added here after publication, because
a tag cannot contain its own commit.

| Item | Value |
|---|---|
| Branch | `article/09-spring-data-jpa` |
| Pull request | [Pull request 22](https://github.com/mycplus/java-enterprise-microservices/pull/22) |
| Base | `cff4a27a244738d392de45e96de347e61c606e16` on `main`, 2026-12-31 |
| Planned tag | `article-09` |
| Planned article URL | https://www.mycplus.com/programming/java/spring-data-jpa-hibernate-mariadb/ |
| Previous article | [Article 08](https://www.mycplus.com/software-development/microservices-database-design/) uses tag `article-08` |

## Code shown in the article

| Subject | File | Lines |
|---|---|---|
| Product entity mapping | `services/product-service/src/main/java/com/mycplus/platform/product/infrastructure/persistence/ProductEntity.java` | 35 to 54 |
| Join-fetch list query and count | `services/product-service/src/main/java/com/mycplus/platform/product/infrastructure/persistence/ProductJpaRepository.java` | 31 to 44 |
| Query service delegates the page | `services/product-service/src/main/java/com/mycplus/platform/product/application/CatalogQueryService.java` | 38 to 46 |
| Transactional update use case | `services/product-service/src/main/java/com/mycplus/platform/product/application/CatalogAdminService.java` | 59 to 79 |
| Version conflict test | `services/product-service/src/test/java/com/mycplus/platform/product/persistence/CatalogPersistenceIT.java` | 209 to 214 |
| Query-count assertions | `services/product-service/src/test/java/com/mycplus/platform/product/persistence/CatalogPersistenceIT.java` | 335 to 343 |

The article's eight GitHub links are the versioning rule, `CategoryNPlusOneFailureDemoIT.java`,
`ProductEntity.java`, `ProductJpaRepository.java`, `CatalogQueryService.java`, `CatalogAdminService.java`
and the two `CatalogPersistenceIT.java` ranges. The V2 category seed, the JPA adapter and the API contract
are discussed in the text but are not linked. Its setup commands use `infra/compose/compose.yaml` and
`.env.example`.

## Tests

`./mvnw -B -ntp verify` runs 276 tests: 237 that need no container or database and 39 that start MariaDB.

- `ProductSchemaIT`, 24 tests, migrates an empty MariaDB and checks both migrations, the seeded categories,
  the history, the constraints and indexes, and the errors for bad rows.
- `CatalogPersistenceIT`, 12 tests, covers the JPA mapping, rollback, version conflict, paging, search,
  filters, ordering, query counts, an API duplicate conflict and reading a product from a new application
  context.
- `SharedProductTableFailureDemoIT`, 2 tests, shows two readers breaking on one shared table and an order
  that keeps its copied values.
- `CategoryNPlusOneFailureDemoIT`, 1 test, measures 4 and 6 statements for a lazy page of two and four
  products.

`./mvnw test` runs the 237 tests that do not need Docker. `./mvnw -B -ntp -Dgroups=failure-demo verify`
runs 12 tests: nine non-container demos plus the two Article 08 MariaDB demos and the Article 09 N+1 demo.

## Setup

The local profile applies V1 and V2 at startup with Flyway, checks the JPA mapping with
`ddl-auto=validate`, and seeds the twelve sample products once when the product table is empty. The
runtime needs the Compose MariaDB service from Article 08 and the `PRODUCT_DB_*` values in `.env`. The
`db-migrate` profile remains available for running the migrations without starting the application.

No schema change was needed for `categoryName`; it is read through the existing category foreign key. V1
stays unchanged and V2 only seeds the six base categories.
