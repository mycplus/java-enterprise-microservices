# Product Service

Product Service owns products, categories, publication status and prices. It does not own stock,
reservations, orders or payments.

## Article 03 state

This module currently contains the product domain model and the catalogue repository port. It has no
application entry point, REST API, database or persistence adapter. Those arrive with Articles 05, 08
and 09. Spring Boot manages the build and test versions through the parent POM; the domain module
itself has no Spring runtime dependency.

The domain checks the rules a product or category can enforce alone: a valid SKU, a bounded name, a
positive USD price with at most two decimal places, a valid category reference and controlled
publication transitions. SKU uniqueness, category existence and the acyclic category tree belong to
the catalogue implementation and are documented in the repository port.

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

The demo asserts that a naive `double` price and raw `String` SKU accept bad data. The ordinary
`verify` command runs the demo and the proof tests together.

The Maven distribution is 3.10.3, pinned by the Maven Wrapper 3.4.0 in `.mvn/wrapper`. The wrapper
checks the downloaded distribution against the SHA-256 in `maven-wrapper.properties`.
