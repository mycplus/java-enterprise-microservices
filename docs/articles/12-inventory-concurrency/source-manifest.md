# Article 12: Source Manifest

*Preventing Overselling in Spring Boot: Optimistic, Pessimistic and Conditional Updates*

The [published article](https://www.mycplus.com/programming/java/prevent-overselling-spring-boot-locking/) links to the tag `article-12-v1.1`.

| Item | Value |
|---|---|
| Tag | [`article-12-v1.1`](https://github.com/mycplus/java-enterprise-microservices/tree/article-12-v1.1), annotated, object `9026388abfc2b9c51e27eb4d1f4a24336328717a` |
| Commit | `428cb526df72969a75649cd57f1637518ee4e5f9`, from pull requests [30](https://github.com/mycplus/java-enterprise-microservices/pull/30), [31](https://github.com/mycplus/java-enterprise-microservices/pull/31) and [32](https://github.com/mycplus/java-enterprise-microservices/pull/32) |
| Release | [article-12-v1.1](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-12-v1.1) |
| Changes | [Since `article-11`](https://github.com/mycplus/java-enterprise-microservices/compare/article-11...article-12-v1.1) |

## The first tag

[`article-12`](https://github.com/mycplus/java-enterprise-microservices/tree/article-12) is commit `57609d95f6a4b9f22fea1f05f922e3baf327bc2e`. The Java code is the
same. In the first tag, Git reports `mvnw.cmd` as changed after a clone and refuses to switch to an older tag.

## Files shown in the article

| Subject | File | Lines |
|---|---|---|
| Reserving all lines or none | `services/inventory-service/src/main/java/com/mycplus/platform/inventory/infrastructure/persistence/JpaInventoryRepository.java` | 160 to 173 |

It also links to `StockRaceFailureDemoIT`. The shop examples with `Product` and `buy` are not in this repository.

## Tests

`./mvnw -B -ntp verify` runs 390 tests: 316 without a container and 74 that need Docker.
