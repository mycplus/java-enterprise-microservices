# Article 09: Source Manifest

*Spring Data JPA and Hibernate with MariaDB: Mapping, Transactions and the N+1 Problem*

The [published article](https://www.mycplus.com/programming/java/spring-data-jpa-hibernate-mariadb/) links to the tag `article-09`.

| Item | Value |
|---|---|
| Tag | [`article-09`](https://github.com/mycplus/java-enterprise-microservices/tree/article-09), annotated, object `33c978c286e3b4e2e0bd29a5c45a8460c91c4865` |
| Commit | `6a50c7b05d86edfc9fa054ed5d0e3b93db30d858` |
| Tree | `fe3af6dd6ce9cd4848b169add868fd294183afb3` |
| Merged | [Pull request 22](https://github.com/mycplus/java-enterprise-microservices/pull/22), 2026-12-31 17:03:28 UTC |
| Release | [article-09](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-09) |
| Branch | `article/09-spring-data-jpa` |
| Changes | [Since `article-08`](https://github.com/mycplus/java-enterprise-microservices/compare/article-08...article-09) |

## Code shown in the article

| Subject | File | Lines |
|---|---|---|
| The category relation and the version | `services/product-service/src/main/java/com/mycplus/platform/product/infrastructure/persistence/ProductEntity.java` | 39 to 48 |
| The list query with its count | `services/product-service/src/main/java/com/mycplus/platform/product/infrastructure/persistence/ProductJpaRepository.java` | 31 to 44 |
| Counting SQL statements in a test | `services/product-service/src/test/java/com/mycplus/platform/product/persistence/CatalogPersistenceIT.java` | 385 to 393 |

The article also shows the database settings from `application.yml`, shortened. Its setup commands use
`infra/compose/compose.yaml` and `.env.example`.

## Tests

`./mvnw -B -ntp verify` runs 278 tests: 237 without a database and 41 that need Docker.

- `CatalogPersistenceIT`, 14 tests, covers the mapping, rollback, simultaneous updates, paging, search, sorting
  and the number of SQL statements.
- `CategoryNPlusOneFailureDemoIT` shows the N+1 problem: 4 statements for a page of two products and 6 for a
  page of four.
- `ProductSchemaIT` and `SharedProductTableFailureDemoIT` come from Article 08.
