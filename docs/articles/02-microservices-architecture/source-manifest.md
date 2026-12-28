# Article 02: Source Manifest

*Microservices Architecture: Service Boundaries, Communication and When to Keep a Monolith*

The [published article](https://www.mycplus.com/software-development/microservices-architecture-service-boundaries/) links to the tag `article-02`.

| Item | Value |
|---|---|
| Tag | [`article-02`](https://github.com/mycplus/java-enterprise-microservices/tree/article-02), annotated, object `c116cde6be21c0a71e4929df2fd87148657e270e` |
| Commit | `c54cc7a519381d84c1313cf6fc47cee7c1c2c146` |
| Tree | `3e255f59f02b7ea913cfbff1077e7671b92659a4` |
| Merged | [Pull request 6](https://github.com/mycplus/java-enterprise-microservices/pull/6), 2026-12-28 15:39:58 UTC |
| Release | [article-02](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-02) |
| Branch | `article/02-microservices-architecture`, from `1769493717ee7b59bbff5ddda231a229608e9a46` |
| Changes | [Since `article-01-v1.1`](https://github.com/mycplus/java-enterprise-microservices/compare/article-01-v1.1...article-02) |

## Where the article's content comes from

| Subject in the article | File |
|---|---|
| Keeping a monolith, the six services and the rejected ones | `docs/architecture/service-boundaries.md`, `docs/adr/0003-service-set-and-boundaries.md` |
| Who calls whom, and what happens when a call fails | `docs/architecture/communication.md` |
| Order Service running the order | `docs/adr/0005-order-saga-orchestration.md` |
| No registry or configuration server | `docs/adr/0004-no-discovery-or-config-server.md` |
| Number of requirements per service | `docs/architecture/ownership.md` |

The figure in the article is a smaller version of `docs/architecture/diagrams/containers-target.svg`. The
renamed column was tried on MariaDB 10.11.14 outside this repository, and the error message is the real one.

## What was checked

There is no application yet, so nothing was built or tested. All 55 requirements appear once in the
ownership page, its evidence articles match the traceability page, and the relative links work.
