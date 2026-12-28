# Article 04: Source Manifest

*Java Collections and Streams in Practice: Choosing List, Map, Set and Queue*

The article uses the tag `article-04`. The commit, pull request, Release and article address are added
here on `main` once they exist, because a tag cannot contain its own hash.

| Item | Value |
|---|---|
| Branch | `article/04-java-collections-streams` |
| Compared with | `article-03` |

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
