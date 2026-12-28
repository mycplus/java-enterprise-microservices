# Article 04: Source Manifest

*Java Collections and Streams in Practice: Choosing List, Map, Set and Queue*

The tag, merge commit, Release and published article address are added after they exist. The
reviewed state is the head of pull request 11 on 2026-12-28.

| Item | Value |
|---|---|
| Branch | `article/04-java-collections-streams` |
| Base | `main` at `d4200ebdbbc341fbbbd30dfd078cd417d9542dfa` |
| Pull request | https://github.com/mycplus/java-enterprise-microservices/pull/11 |
| Planned tag | `article-04` |
| Compared with | `article-03` |

## Code shown in the article

| Example | File and line range | What it shows |
|---|---|---|
| The cycle failure demo | `services/product-service/src/test/java/com/mycplus/platform/product/domain/CategoryTreeFailureDemoTest.java` lines 22 to 43 | A bounded parent walk that repeats inside a two-category cycle, followed by the tree rejection |
| Cycle validation | `services/product-service/src/main/java/com/mycplus/platform/product/domain/CategoryTree.java` lines 73 to 93 | Path and completed sets that reject a cycle in O(n) |
| Two traversal orders | `services/product-service/src/main/java/com/mycplus/platform/product/domain/CategoryTree.java` lines 144 to 173 | Breadth-first queue and depth-first stack with one `ArrayDeque` |
| Saving a product | `services/product-service/src/main/java/com/mycplus/platform/product/infrastructure/InMemoryCatalogRepository.java` lines 56 to 75 | Category check, SKU ownership, self-replacement and the index update |
| A page | `services/product-service/src/main/java/com/mycplus/platform/product/application/Page.java` lines 12 to 41 | Generic page, content slice invariant and `totalPages` |
| Catalog search | `services/product-service/src/main/java/com/mycplus/platform/product/application/CatalogQueryService.java` lines 39 to 60 | Active-only filter, category subtree, text match, sort and page |
| Sort allowlist | `services/product-service/src/main/java/com/mycplus/platform/product/application/ProductSort.java` lines 15 to 40 | Four comparators with a product id tie-break |
| Bounded top-k | `services/product-service/src/main/java/com/mycplus/platform/product/application/TopK.java` lines 42 to 69 | Stable heap loop, final sort and immutable result |

Supporting code:

- `application/ProductQuery.java`: normalized search, optional category, sort and page bounds.
- `application/CatalogQueryService.java` lines 31 to 36, 70 to 75 and 77 to 85: active detail,
  code-only top-priced query and category grouping.
- `application/TopK.java` lines 30 to 40 and 72 to 73: public signature, argument checks and the
  `Ranked` wrapper.
- `domain/CategoryTree.java` lines 33 to 71, 101 to 138 and 141 to 174: constructor checks,
  lookups, subtree ids and traversal methods.
- `infrastructure/InMemoryCatalogRepository.java` lines 30 to 41 and 44 to 55: seeding, lookups
  and snapshots.
- `CatalogRepository` is unchanged from Article 03.
- `TopKMeasurement.java` is an opt-in measurement, not a default test.

## Tests

`./mvnw -B -ntp verify` runs 104 tests with 0 failures, 0 errors and 0 skipped:

| Test class | Tests |
|---|---:|
| `CategoryTreeTest` | 13 |
| `CategoryTreeFailureDemoTest` | 1 |
| `FailureDemoTest` (Article 03) | 2 |
| `PageTest` | 7 |
| `ProductQueryTest` | 3 |
| `ProductSortTest` | 4 |
| `TopKTest` | 9 |
| `TopKFailureDemoTest` | 1 |
| `CatalogQueryServiceTest` | 11 |
| `InMemoryCatalogRepositoryTest` | 9 |
| Article 03 domain classes | 44 |
| **Total** | **104** |

The failure-demo group has four tests:

```bash
./mvnw -B -ntp -Dgroups=failure-demo test
```

It prints the top-k counts for 10,000 shuffled products:

```text
items=10000 limit=10 full-sort-comparator-calls=120404 heap-path-comparator-calls=10469
```

The category tree checkpoint is:

```bash
./mvnw -B -ntp -Dtest=CategoryTreeTest test
```

It runs 13 tests and prints:

```text
Breadth-first: Desks, Seating, Corner Desks, Standing Desks, Chairs, Electric Standing Desks
Depth-first: Desks, Corner Desks, Standing Desks, Electric Standing Desks, Seating, Chairs
```

The opt-in measurement is:

```bash
./mvnw -B -ntp -Dtest=TopKMeasurement test
```

On 2026-12-28 it reported, for 50,000 products, k = 10, five warm-ups and fifteen alternating
runs, a median of 17.425 ms for the full sort and 2.369 ms for the heap path, on WSL2 Ubuntu
24.04 with an Intel Core i7-8700K, 15 GiB of visible memory and OpenJDK 25.0.5.1. It is one JVM
on one machine, not a production or memory benchmark.

The build uses Java 25, Maven 3.10.3 through Maven Wrapper 3.4.0, Maven Compiler 3.16.0,
Enforcer 3.8.0, Surefire and Failsafe 3.6.1, JUnit Jupiter 6.1.3 and AssertJ 3.27.7. There is no
new dependency and no Spring runtime. Failsafe reports "No tests to run" because no `*IT` class
exists.

## Continuous integration

The workflow from Article 03 runs `build`, `static-analysis` and `dependency-review` on pull
request 11. The three checks are required on `main`, and dependency review keeps the `high`
severity threshold. The build runs `./mvnw -B -ntp verify`; CodeQL runs a manual Maven package
build; dependency review does not comment on the pull request. The editorial `evidence.md`
records the run URLs, job results, CodeQL analysis and test-report artifact.

## What the code checks

| Rule | Enforced at Article 04 | Later owner |
|---|---|---|
| Duplicate category id | `CategoryTree` constructor | Unique category id in the schema |
| Parent category exists | `CategoryTree` constructor and `InMemoryCatalogRepository.saveProduct` | Foreign key in Article 08 |
| Category forest has no cycle | `CategoryTree` constructor, including seed data | Adapter or use case keeps checking; a database cannot enforce a multi-node cycle alone |
| One product per SKU | `InMemoryCatalogRepository.saveProduct` | Unique index in Article 08 |
| Product replacement keeps id and releases its old SKU | `InMemoryCatalogRepository.saveProduct` | JPA update in Article 09 |
| Only active products are public | `CatalogQueryService` search, detail, grouping and top-priced query | Public API in Article 05; database query in Article 09 |
| Page content is the implied slice | `Page` constructor and `CatalogQueryService.search` | Response mapping in Article 05 |
| Sort order is deterministic | `ProductSort` id tie-break | Database ordering in Article 09 |
| Only active products can be ordered | Not owned here | Order preflight in Article 13 |

## Not tested

- No HTTP, Spring start-up, JSON, controller, DTO validation, status code, sort allowlist or page
  size limit. Those arrive with Article 05.
- No database, JPA, transaction, unique index or database paging. Those arrive with Articles 08
  and 09.
- No concurrent writer, lock, thread-safety or cache behavior. The in-memory adapter is
  single-process and not thread-safe.
- No category create, update or delete. Categories are seed data.
- No product rehydration path. Article 09 adds it.
- No timing assertion in the normal build. The measurement is one prepared list, one JVM and one
  machine; memory, garbage collection, other sizes, other comparators and HTTP load were not
  measured.
- No memory or performance claim for the in-memory scan; every search scans, sorts and pages the
  matched list.
