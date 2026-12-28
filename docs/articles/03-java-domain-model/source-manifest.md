# Article 03: Source Manifest

*Domain Modeling in Java: Records, Value Objects, Enums and Invariants*

The article uses the tag `article-03`. The commit, pull request, Release and article address are added
here on `main` once they exist, because a tag cannot contain its own hash.

| Item | Value |
|---|---|
| Branch | `article/03-java-domain-model` |
| Compared with | `article-02` |

## Code shown in the article

| Subject | File | Lines |
|---|---|---|
| The values a `double` and a `String` accept | `services/product-service/src/test/java/com/mycplus/platform/product/domain/FailureDemoTest.java` | 12 to 35 |
| SKU format | `services/product-service/src/main/java/com/mycplus/platform/product/domain/Sku.java` | 9 to 30 |
| Price limits | `services/product-service/src/main/java/com/mycplus/platform/product/domain/Money.java` | 20 to 42 |
| Creating and editing a product | `services/product-service/src/main/java/com/mycplus/platform/product/domain/Product.java` | 59 to 68 |
| Publication status | `services/product-service/src/main/java/com/mycplus/platform/product/domain/PublicationStatus.java` | 9 to 23 |
| Catalog interface | `services/product-service/src/main/java/com/mycplus/platform/product/application/CatalogRepository.java` | 18 to 29 |

## Tests

`./mvnw -B -ntp verify` runs 46 tests: 19 for `Sku`, 9 for `Product`, 8 for `Money`, 4 for `Category`,
4 for `PublicationStatus` and the 2 in `FailureDemoTest`. To run only those last two:

```bash
./mvnw -B -ntp -Dgroups=failure-demo test
```

There is no integration test yet, so Failsafe reports "No tests to run". SKU uniqueness, category
existence and longer category cycles have no test here, because the code that checks them comes with
Article 04.
