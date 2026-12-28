# Article 03: Source Manifest

*Domain Modeling in Java: Records, Value Objects, Enums and Invariants*

This manifest is on the Article 03 branch and is part of the planned `article-03` tag. The merge
commit, pull request merge, Release and published article address are added after they exist,
because a tag cannot contain its own hash.

| Item | Value |
|---|---|
| Branch | `article/03-java-domain-model` |
| Base | `main` at `c54cc7a519381d84c1313cf6fc47cee7c1c2c146`, the `article-02` merge commit |
| Compared with | `article-02` |
| Planned tag | `article-03` |
| Pull request | https://github.com/mycplus/java-enterprise-microservices/pull/7 |
| Code commit for the article examples | `c0c742de94799bd36d3e3b85bd771080a11a7927` |

## Code and article map

The article has six Java examples. All come from the Product Service module at the code commit.

| Example | File and line range | What it shows |
|---|---|---|
| Failure demo | `services/product-service/src/test/java/com/mycplus/platform/product/domain/FailureDemoTest.java` lines 12 to 35 | A test-only `double`/`String` record accepts a negative price, a three-decimal price and a malformed SKU |
| Canonical SKU | `services/product-service/src/main/java/com/mycplus/platform/product/domain/Sku.java` lines 9 to 30 | A record with a compact constructor, format rule, length and no repair |
| Exact money | `services/product-service/src/main/java/com/mycplus/platform/product/domain/Money.java` lines 20 to 41 | USD, scale normalization with `RoundingMode.UNNECESSARY`, sign and `DECIMAL(19,2)` checks |
| Product guard | `services/product-service/src/main/java/com/mycplus/platform/product/domain/Product.java` lines 59 to 68 | A draft factory and guarded detail update that preserves id and status |
| Status rule | `services/product-service/src/main/java/com/mycplus/platform/product/domain/PublicationStatus.java` lines 9 to 23 | Enum transition rule for draft, active and archived |
| Store boundary | `services/product-service/src/main/java/com/mycplus/platform/product/application/CatalogueRepository.java` lines 18 to 29 | Persistence port for products and categories, with catalogue-level rules outside one object |

The other domain and test files support those examples:

- `services/product-service/src/main/java/com/mycplus/platform/product/domain/Category.java`: category record, name and self-parent checks, id equality.
- `services/product-service/src/main/java/com/mycplus/platform/product/domain/Product.java` lines 15 to 158: the final entity, private constructor, state transitions, name checks and id equality.
- `services/product-service/src/test/java/com/mycplus/platform/product/domain/MoneyTest.java`: 7 tests.
- `services/product-service/src/test/java/com/mycplus/platform/product/domain/SkuTest.java`: 19 test invocations, including 16 invalid inputs.
- `services/product-service/src/test/java/com/mycplus/platform/product/domain/ProductTest.java`: 9 tests.
- `services/product-service/src/test/java/com/mycplus/platform/product/domain/CategoryTest.java`: 4 tests.
- `services/product-service/src/test/java/com/mycplus/platform/product/domain/PublicationStatusTest.java`: 4 tests.
- `services/product-service/src/test/java/com/mycplus/platform/product/domain/FailureDemoTest.java`: 2 tests tagged `failure-demo`.

The figure in the article is drawn from the domain types and the port at the code commit. Its SVG,
WordPress HTML and rendered PNG live in the editorial package. It is not a runtime view of a
deployed service.

## Build, tests and CI

**Runtime code:** Java 25 only. The module has no Spring runtime, web server, database, JPA, Docker or
external service. Spring Boot 4.2.1 is the parent for plugin and dependency management; Spring Cloud
and Spring application starters are not used at this milestone.

| Command | Result |
|---|---|
| `./mvnw -B -ntp clean verify` from the WSL checkout | BUILD SUCCESS; 45 tests, 0 failures, 0 errors, 0 skipped |
| `./mvnw -B -ntp verify` from a clean clone at `c0c742d` | BUILD SUCCESS; 45 tests, 0 failures, 0 errors, 0 skipped |
| `./mvnw -B -ntp -Dgroups=failure-demo test` | BUILD SUCCESS; 2 tests in `FailureDemoTest`, 0 failures, 0 errors, 0 skipped |

The build ran on WSL2 Ubuntu 24.04 with Ubuntu OpenJDK 25.0.5.1 and Maven 3.10.3 (Maven Wrapper
3.4.0). Failsafe reported "No tests to run" because no `*IT` suite exists at Article 03.

The compiler uses `--release 25`, `-Xlint:all` and `failOnWarning=true`. A scratch-copy probe added a
raw `List` field to a test; `maven-compiler-plugin` 3.16.0 reported the raw-type warning and the build
failed. The probe was not committed.

The first CI workflow is `.github/workflows/ci.yml`. On pull request 7 it ran three jobs: `build`
with `./mvnw -B -ntp verify`, `static-analysis` with CodeQL for Java/Kotlin plus a manual Maven
package build, and `dependency-review` on the pull request. The workflow uses Ubuntu 24.04, Temurin
JDK 25, `actions/checkout` v7.0.1, `actions/setup-java` v6.3.0, `actions/upload-artifact` v7.0.2,
`github/codeql-action` v4.39.7 and `actions/dependency-review-action` v5.0.1, all pinned by commit
SHA. The editorial `evidence.md` records the run URLs and job output.

`.github/dependabot.yml` covers the Maven and GitHub Actions ecosystems weekly. The repository
workflow does not use `pull_request_target`, self-hosted runners, secrets or absent infrastructure.

## Invariant ownership

| Rule | Enforced at Article 03 | Later owner |
|---|---|---|
| SKU shape and length | `Sku` | API normalizes input before construction (05) |
| Product and category names | `Product`, `Category` | DTO validation (05), schema lengths (08) |
| USD amount, two decimals and range | `Money`; positive price in `Product` | `DECIMAL(19,2)` schema (08), JSON decimal strings (05) |
| Publication transitions and archived read-only | `PublicationStatus` and `Product` | API error mapping (05), persistence status (08/09) |
| SKU uniqueness | `CatalogueRepository.saveProduct` contract | In-memory catalogue (04), unique index (08) |
| Category existence | Not by one object | Repository or use case (04/05), schema (08) |
| Acyclic category tree | Self-parent rejected by `Category` | Traversal and cycle guard (04) |
| Only `ACTIVE` products are public | Not by one object | Catalogue queries (04/05) |
| Only `ACTIVE` products can be ordered | Not by one object | Order preflight (13) |

## What was not tested

- No application start, HTTP request, database, migration, JPA mapping, security flow, container or
  deployment.
- No `*IT` integration test, contract test or end-to-end test. Failsafe has nothing to run.
- No multi-currency support. `Money` accepts USD only by design.
- No SKU-uniqueness check or in-memory repository. The port contract is tested by its implementation
  in Article 04 and by the database in Article 08.
- No multi-node category-cycle test. Self-parent rejection is tested here; traversal is Article 04.
- No required-status-check, branch protection, tag, Release or WordPress change. The CI jobs ran on
  the pull request; making them required is a repository setting for the owner.
