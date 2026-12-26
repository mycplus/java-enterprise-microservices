# MYCPLUS Enterprise Java Microservices

Build a fictional Enterprise Order and Fulfilment Management Platform while learning Spring
Boot 4, Spring Cloud, enterprise data access and reliable event-driven design. This repository
is the companion source for a 25-article MYCPLUS series. It documents and then implements one
evolving application, not 25 disconnected examples.

**Current milestone:** Article 01, project foundation and requirements. Tagged `article-01`.  
**State at this milestone:** documentation only. There is no build, application code,
database, container or CI workflow yet.  
**Start here:** [Requirements overview](docs/requirements.md), then
[Architecture overview](docs/architecture/overview.md).

## What the series builds

A customer signs in, manages a profile and addresses, browses products and places an order.
Inventory reserves the requested stock. Payment captures the total through a simulated
external provider. An administrator fulfils a confirmed order. Notification Service records
simulated email attempts from order events.

The platform is API-first and local-first. It uses one currency, one warehouse and manual
fulfilment. It does not include a storefront, real card processing, returns, multi-warehouse
allocation or a production cloud deployment. The [requirements overview](docs/requirements.md)
states the included scope and non-goals.

## Seven components

| Component | Responsibility | Data it owns |
|---|---|---|
| API Gateway | HTTP entry point, edge token validation, routing and correlation | None |
| User Service | Customer profile and addresses linked to the token subject | Profile and addresses |
| Product Service | Catalogue, categories, prices and publication state | Products and prices |
| Inventory Service | Atomic stock reservation, confirmation, release and movements | Stock and reservations |
| Order Service | Order acceptance, lifecycle, saga state, history and admin reports | Orders, snapshots, saga, outbox and inbox |
| Payment Service | Simulated provider charge, refund and status reconciliation | Payments, refunds and references |
| Notification Service | Asynchronous notification records and simulated email attempts | Notification records and attempts |

Keycloak is supporting identity infrastructure, not an eighth business service. WireMock
represents the external payment provider. Kafka transports durable messages, Redis provides a
non-authoritative cache and Vault supplies runtime secrets. None of these owns business data in
the platform domain.

## Current milestone: Article 01

Article 01 turns the business idea into an approved, traceable scope. It adds:

- a reader-facing requirements baseline and non-goals;
- a requirements-to-component-to-evidence matrix;
- an architecture overview that separates the target from the current docs-only state;
- an ADR process, template and two initial decision records;
- the central article milestone ledger and the first source manifest;
- contribution rules, text and line-ending conventions and a pull request template.

It deliberately adds no Maven wrapper, `pom.xml`, Java code, database migration, Dockerfile,
Compose file, application workflow or dependency. The first executable code is Article 04.
The first integration test environment is Article 06. That sequencing is part of the design.

## Repository guide

| Path | What it contains |
|---|---|
| [docs/requirements.md](docs/requirements.md) | Scope, actors, workflow, numbered FR/BR/NFR requirements |
| [docs/traceability.md](docs/traceability.md) | Capability to component to article to evidence mapping |
| [docs/architecture/overview.md](docs/architecture/overview.md) | Target direction, ownership, communication, data and deployment boundaries |
| [docs/adr/README.md](docs/adr/README.md) | Accepted architecture decision records and process |
| [docs/articles/README.md](docs/articles/README.md) | Ledger and source-manifest conventions |
| [docs/articles/article-milestones.yml](docs/articles/article-milestones.yml) | Central ledger for all 25 milestones |
| [docs/articles/01-project-foundation/source-manifest.md](docs/articles/01-project-foundation/source-manifest.md) | Exact source proof for Article 01 |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Branch, commit, PR, documentation and verification conventions |
| [LICENSE](LICENSE) | MIT licence |

The repository tree will grow with each article. Do not add a directory before its milestone
needs it.

## Series roadmap

The canonical title order is fixed. Tags and snapshots are created per article; future rows
are not links because those snapshots do not exist yet.

| Phase | Article | Focus | Planned milestone |
|---|---:|---|---|
| Foundation | 01 | Building an Enterprise Java Microservices Application: Project Overview and Requirements | M1 |
| Foundation | 02 | Microservices Architecture: Design Principles, Service Boundaries and Communication Patterns | M2 |
| Foundation | 03 | Designing a Microservices Database: Domain Modeling, ER Diagrams and Database-per-Service | M2 |
| Java and Spring | 04 | Modern Java for Enterprise Applications: OOP, Collections, Generics and Streams | M3 |
| Java and Spring | 05 | Building REST APIs with Spring Boot: Controllers, Services, DTOs and Dependency Injection | M3 |
| Java and Spring | 06 | Spring Data JPA and Hibernate: Entity Mapping, Transactions and MariaDB | M3 |
| Services | 07 | Building Independent Microservices with Spring Boot: User and Product Services | M4 |
| Services | 08 | Inter-Service Communication with Spring Cloud OpenFeign and REST APIs | M4 |
| Services | 09 | API Gateway with Spring Cloud Gateway: Routing, Filtering and Request Management | M4 |
| Services | 10 | Integrating Third-Party APIs with Spring Boot: JSON, XML, OpenAPI and Swagger | M5 |
| Data and async | 11 | Java Data Structures and Algorithms in Practice: Collections, Searching, Sorting and Complexity | M5 |
| Data and async | 12 | Event-Driven Microservices with Apache Kafka: Producers, Consumers and Event Processing | M5 |
| Data and async | 13 | Asynchronous Processing in Spring Boot: CompletableFuture, Executors, Scheduling and Background Jobs | M5 |
| Data and async | 14 | Redis with Spring Boot: Caching, Cache Invalidation and Distributed Locks | M6 |
| Reliability | 15 | Building Reliable Microservices: Transactions, Retries, Circuit Breakers and Resilience Patterns | M6 |
| Reliability | 16 | Distributed Transactions with the Saga Pattern and Transactional Outbox | M6 |
| Security and tests | 17 | Securing Spring Boot Microservices: Authentication, Authorization, OAuth 2.0 and JWT | M7 |
| Security and tests | 18 | Testing Spring Boot Applications: JUnit, Mockito and Unit Testing Strategies | M7 |
| Security and tests | 19 | Integration and API Testing for Microservices: Testcontainers, WireMock and Mock Servers | M7 |
| Observability and deployment | 20 | Logging and Exception Handling in Spring Boot: Structured Logs and Centralized Logging | M8 |
| Observability and deployment | 21 | Distributed Tracing and Monitoring: OpenTelemetry, Metrics and Microservices Observability | M8 |
| Observability and deployment | 22 | Containerizing Spring Boot Microservices with Docker and Docker Compose | M8 |
| Observability and deployment | 23 | Deploying Java Microservices on Kubernetes: Pods, Services, Ingress, ConfigMaps and Vault | M8 |
| Delivery and operations | 24 | Building CI/CD Pipelines for Java Microservices: Automated Testing, Docker Builds and Kubernetes Deployment | M9 |
| Delivery and operations | 25 | Operating Enterprise Microservices in Production: Scaling, Performance, Security and Troubleshooting | M9 |

The order is a dependency path, not a menu. Article 16 completes the target reliability model.
Earlier articles build a synchronous baseline and label its limits.

## How milestones are recorded

Each article gets one short-lived branch, one pull request, one normal merge commit, one
annotated tag and one GitHub Release. Tags are immutable. A correction uses a new versioned
tag rather than moving the old one.

A tag cannot contain its own commit SHA or the URL of the Release created from it. The tagged
source manifest therefore records known facts only. A post-tag documentation pull request
records the commit SHA, PR, Release URL, verification date and article URL in the
[central ledger](docs/articles/article-milestones.yml) and the article's
[source manifest](docs/articles/01-project-foundation/source-manifest.md). That metadata commit
is not part of the tagged snapshot.

The [Article 01 source manifest](docs/articles/01-project-foundation/source-manifest.md) records
the base commit, tagged merge commit, PR, Release, verification date, URL probes and clean
checkout result. The pre-tag version is in the tagged tree; the post-tag facts are on `main`.

### Verified snapshots

| Article | Snapshot | Comparison | Release | Verified |
|---:|---|---|---|---|
| 01 | [tree/article-01](https://github.com/mycplus/java-enterprise-microservices/tree/article-01) | [initial commit...article-01](https://github.com/mycplus/java-enterprise-microservices/compare/b3db6c8f50bdef37cc7ecf72e6239e65f3d9a4fe...article-01) | [article-01](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-01) | 2026-12-26 |

## Verification at this milestone

Article 01 is documentation only. Application build and tests are **not applicable**. The
documentation checks cover required files, relative links and anchors, requirement coverage,
ledger consistency, tag and branch uniqueness, and the absence of code or workflow files.
The commands and actual results are in the Article 01 source manifest and editorial evidence.

Tag `article-01` points to merge commit `789c62d0b249f8502faa389b79423f5f485445e2`. A clean
clone was checked out at the tag and passed the same 77-link and requirements-coverage checks.
The snapshot, comparison, ZIP and Release URLs returned HTTP 200 on 2026-12-26.

No feature described in the [requirements overview](docs/requirements.md) is implemented at
this milestone. Later articles provide the executable evidence.

## Contributing and development environment

Read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request. The project is developed
and verified on Ubuntu 24.04 running under WSL 2 on Windows. Use a Linux shell or WSL 2 for
project commands. Do not install project tools on the Windows host.

At Article 01 the only tools needed are Git and a text editor. Later milestones add JDK 25,
Maven Wrapper, Docker and Kubernetes tools when their articles begin.

## Licence

This repository is released under the [MIT License](LICENSE).
