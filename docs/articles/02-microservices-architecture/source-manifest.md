# Article 02: Source Manifest

*Microservices Architecture: Service Boundaries, Communication and When to Keep a Monolith*

The article uses the tag `article-02`. The commit, pull request, Release and article address are added
here on `main` once they exist, because a tag cannot contain its own hash.

| Item | Value |
|---|---|
| Branch | `article/02-microservices-architecture`, from `1769493717ee7b59bbff5ddda231a229608e9a46` |
| Compared with | `article-01-v1.1` |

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
