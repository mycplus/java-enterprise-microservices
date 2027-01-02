# Article 12: Source Manifest

*Preventing Overselling in Spring Boot: Optimistic, Pessimistic and Conditional Updates*

The article will link to the tag `article-12`. The commit and Release are added here after publication,
because a tag cannot contain its own commit.

| Item | Value |
|---|---|
| Branch | `article/12-inventory-concurrency` |
| Pull request | [Pull request 30](https://github.com/mycplus/java-enterprise-microservices/pull/30) |
| Planned article URL | https://www.mycplus.com/programming/java/prevent-overselling-spring-boot-locking/ |

## Files shown in the article

| Subject | File | Lines |
|---|---|---|
| Reserving all lines or none | `services/inventory-service/src/main/java/com/mycplus/platform/inventory/infrastructure/persistence/JpaInventoryRepository.java` | 160 to 173 |

It also links to `StockRaceFailureDemoIT`. The shop examples with `Product` and `buy` are not in this repository.

## Tests

`./mvnw -B -ntp verify` runs 390 tests: 316 without a container and 74 that need Docker.
