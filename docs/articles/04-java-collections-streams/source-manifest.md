# Article 04: Source Manifest

*Java Collections and Streams in Practice: Choosing List, Map, Set and Queue*

The [published article](https://www.mycplus.com/programming/java/java-collections-streams-in-practice/) links to the tag `article-04`.

| Item | Value |
|---|---|
| Tag | [`article-04`](https://github.com/mycplus/java-enterprise-microservices/tree/article-04), annotated, object `dfa5cc37ac2266e089f8101a56dadaf6dbc5390b` |
| Commit | `9bf1919bf81c11089c1da1391b076b1a82a019db` |
| Tree | `8a0a914700fed55828a2bad37bc3f898f87542e3` |
| Merged | [Pull request 11](https://github.com/mycplus/java-enterprise-microservices/pull/11), 2026-12-28 20:22:54 UTC |
| Release | [article-04](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-04) |
| Branch | `article/04-java-collections-streams` |
| Changes | [Since `article-03`](https://github.com/mycplus/java-enterprise-microservices/compare/article-03...article-04) |

## Code shown in the article

| Subject | File | Lines |
|---|---|---|
| Two categories that point at each other | `services/product-service/src/test/java/com/mycplus/platform/product/domain/CategoryTreeFailureDemoTest.java` | 22 to 43 |
| Finding a cycle | `services/product-service/src/main/java/com/mycplus/platform/product/domain/CategoryTree.java` | 73 to 93 |
| Breadth-first order | `services/product-service/src/main/java/com/mycplus/platform/product/domain/CategoryTree.java` | 144 to 153 |
| Depth-first order | `services/product-service/src/main/java/com/mycplus/platform/product/domain/CategoryTree.java` | 158 to 173 |
| Saving a product | `services/product-service/src/main/java/com/mycplus/platform/product/infrastructure/InMemoryCatalogRepository.java` | 56 to 75 |
| A `TreeSet` that drops a product | `services/product-service/src/test/java/com/mycplus/platform/product/application/ProductSortTest.java` | 65 to 75 |
| Searching the catalog | `services/product-service/src/main/java/com/mycplus/platform/product/application/CatalogQueryService.java` | 39 to 60 |
| The ten highest prices | `services/product-service/src/main/java/com/mycplus/platform/product/application/TopK.java` | 45 to 66 |

## Tests

`./mvnw -B -ntp verify` runs 106 tests, 60 more than at `article-03`.
Two commands print something worth reading:

```bash
./mvnw -B -ntp -Dtest=CategoryTreeTest test
./mvnw -B -ntp -Dgroups=failure-demo test
```

The first prints both traversal orders. The second prints how many comparisons a full sort and the heap
need for the ten highest of 10,000 prices.

`./mvnw -B -ntp -Dtest=TopKMeasurement test` measures the time for 50,000 products. It is not part of the
normal build, because timings differ between machines.

The catalog has no HTTP interface, database or protection against two writers yet, so none of that is
tested. Articles 05, 08 and 09 add the first two.
