# Product Service

Product Service owns products, categories, publication status and prices. It does not own stock,
reservations, orders or payments.

## Article 04 state

This module contains the product domain model, the catalog repository port and an in-memory
implementation of it. It has no application entry point, REST API, database or JPA adapter. Those
arrive with Articles 05, 08 and 09. Spring Boot manages the build and test versions through the
parent POM; the service has no Spring runtime dependency.

The `domain` package holds products, value types and the validated category tree. The `application`
package holds the repository port, the generic page, product queries and the top-k selector. The
`infrastructure` package holds the in-memory catalog.

The category tree rejects duplicate ids, missing parents and cycles when it is built. Breadth-first
and depth-first traversal visit each category once; roots and siblings are ordered by name and then
id. Public catalog reads return only active products. A category filter includes the categories
below the selected one.

The in-memory catalog checks category existence and SKU ownership on every save. It keeps one product
per id and one product per SKU, and it allows a product to replace itself. It is seed data for
categories, stores no history and is not thread-safe. Product filtering, sorting and paging scan the
in-memory product list; Articles 08 and 09 move that work into the database.

## Build and test

Run from the repository root, from WSL or another Linux shell:

```bash
./mvnw -B -ntp verify
```

The build compiles with `--release 25`, enables all javac lint warnings and fails on a warning. The
enforcer checks Java 25, Maven 3.10.3 or later in the 3.x line, and dependency convergence.

Run only the failure demo:

```bash
./mvnw -B -ntp -Dgroups=failure-demo test
```

The failure-demo command runs the two price and SKU demos from Article 03, the category-cycle demo
and the top-ten sort-versus-heap demo. The ordinary `verify` command runs them with the proof tests.

## Category tree checkpoint

```bash
./mvnw -B -ntp -Dtest=CategoryTreeTest test
```

The test prints both traversal orders:

```text
Breadth-first: Desks, Seating, Corner Desks, Standing Desks, Chairs, Electric Standing Desks
Depth-first: Desks, Corner Desks, Standing Desks, Electric Standing Desks, Seating, Chairs
```

## Optional top-k measurement

The timing comparison is outside the normal suite:

```bash
./mvnw -B -ntp -Dtest=TopKMeasurement test
```

It compares a full sort with the bounded heap for ten items from 50,000 products, five warm-ups and
fifteen alternating runs. The result is one machine's observation, not a service benchmark.

The Maven distribution is 3.10.3, pinned by the Maven Wrapper 3.4.0 in `.mvn/wrapper`. The wrapper
checks the downloaded distribution against the SHA-256 in `maven-wrapper.properties`.
