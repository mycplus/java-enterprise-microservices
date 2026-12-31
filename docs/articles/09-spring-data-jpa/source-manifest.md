# Article 09: Source Manifest

*Spring Data JPA and Hibernate with MariaDB: Mapping, Transactions and the N+1 Problem*

The article links to the tag `article-09`. The commit and Release are added here after publication, because
a tag cannot contain its own commit.

| Item | Value |
|---|---|
| Branch | `article/09-spring-data-jpa` |
| Pull request | [Pull request 22](https://github.com/mycplus/java-enterprise-microservices/pull/22) |
| Base | `cff4a27a244738d392de45e96de347e61c606e16` on `main` |
| Planned article URL | https://www.mycplus.com/programming/java/spring-data-jpa-hibernate-mariadb/ |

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
