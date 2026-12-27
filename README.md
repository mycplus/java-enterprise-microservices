# MYCPLUS Enterprise Java Microservices

This repository holds the code for a MYCPLUS article series about building one enterprise application
with Java 25, Spring Boot 4 and Spring Cloud. The application takes customer orders, reserves stock,
collects payment and tracks fulfilment. It starts as a single service and grows, article by article,
into a distributed system running on Kubernetes.

Each new tool arrives when the application has a problem that needs it. In the inventory article, for
example, two orders first compete for the last item in stock, and then the code is changed so that only
one can win.

## Where the project is now

Article 01 is released. It sets out the requirements and the planned architecture, so there is nothing
to build or run yet. The first Java code comes with Article 03, and the first service you can start
comes with Article 05.

| No. | Code | Release | Changes |
|---:|---|---|---|
| 01 | [article-01](https://github.com/mycplus/java-enterprise-microservices/tree/article-01) | [Release](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-01) | [Since the first commit](https://github.com/mycplus/java-enterprise-microservices/compare/b3db6c8f50bdef37cc7ecf72e6239e65f3d9a4fe...article-01) |

To look at the project as it was for an article, check out its tag:

```text
git clone https://github.com/mycplus/java-enterprise-microservices.git
cd java-enterprise-microservices
git switch --detach article-01
```

## What the application does

A customer signs in, browses products and places an order. The system reserves the stock and charges a
simulated payment provider. An administrator then marks the order as fulfilled, and the customer gets a
simulated email.

| Component | Responsibility |
|---|---|
| API Gateway | One address for clients, with routing and token checks |
| User Service | Customer profiles and addresses |
| Product Service | Catalogue, categories and prices |
| Inventory Service | Stock and reservations |
| Order Service | Orders, their history and the order process |
| Payment Service | Charges and refunds through the simulated provider |
| Notification Service | Simulated emails |

It runs on your own machine, with one currency and one warehouse. There is no web shop, no real card
processing and no cloud deployment.

## Documentation

- [Requirements](docs/requirements.md) covers the scope, the business rules and what is left out.
- [Traceability](docs/traceability.md) shows which articles build and test each requirement.
- [Architecture overview](docs/architecture/overview.md) describes the planned design.
- [Decision records](docs/adr/README.md) give the reasons behind the main choices.
- [Release records](docs/articles/article-milestones.yml) list the commit, pull request and Release of
  every published tag.

## The series

The articles are written in this order because each one uses the code before it. Titles of articles that
are not released yet may still change.

### Part 1: One service, done properly

| No. | Article |
|---:|---|
| 01 | Building an Enterprise Java Microservices Application: Project Overview and Requirements |
| 02 | Microservices Architecture: Service Boundaries, Communication and When to Keep a Monolith |
| 03 | Domain Modeling in Java: Records, Value Objects, Enums and Invariants |
| 04 | Java Collections and Streams in Practice: Choosing List, Map, Set and Queue |
| 05 | Building a REST API with Spring Boot: Controllers, DTOs, Validation and Dependency Injection |
| 06 | OpenAPI and Error Handling in Spring Boot: Swagger UI, Contracts and Problem Details |
| 07 | Unit Testing Spring Boot Applications: JUnit, Mockito and MockMvc |
| 08 | Database per Service: Schema Design, ER Diagrams and Flyway Migrations |
| 09 | Spring Data JPA and Hibernate with MariaDB: Mapping, Transactions and the N+1 Problem |
| 10 | Dockerizing a Spring Boot Application: Dockerfile, Docker Compose and Health Checks |

### Part 2: A distributed system

| No. | Article |
|---:|---|
| 11 | Securing Spring Boot Microservices with Keycloak: OAuth 2.0, JWT and Role-Based Access |
| 12 | Preventing Overselling in Spring Boot: Optimistic, Pessimistic and Conditional Updates |
| 13 | Service-to-Service Calls in Spring Boot: HTTP Service Clients vs OpenFeign |
| 14 | Integration Testing Microservices: Testcontainers, WireMock and Contract Tests |
| 15 | API Gateway with Spring Cloud Gateway: Routing, Filters and Token Relay |
| 16 | Integrating a Third-Party Payment API with Spring Boot: JSON, XML and Unknown Outcomes |
| 17 | Resilience Patterns in Spring Boot: Timeouts, Retries, Circuit Breakers and Bulkheads |

### Part 3: Events and reliability

| No. | Article |
|---:|---|
| 18 | Event-Driven Microservices with Spring Boot and Apache Kafka: Producers, Consumers and Dead Letters |
| 19 | Background Jobs in Spring Boot: Scheduling, Thread Pools, CompletableFuture and Virtual Threads |
| 20 | Redis with Spring Boot: Caching, Invalidation and Distributed Locks |
| 21 | Structured Logging in Spring Boot: JSON Logs, Correlation IDs and Redaction |
| 22 | OpenTelemetry with Spring Boot: Distributed Tracing, Metrics and Dashboards |
| 23 | The Transactional Outbox Pattern with Spring Boot and Kafka |
| 24 | The Saga Pattern in Spring Boot: Orchestration, Compensation and Refunds |

### Part 4: Delivery and operations

| No. | Article |
|---:|---|
| 25 | Deploying Spring Boot Microservices to Kubernetes: Pods, Services, Probes and Gateway API |
| 26 | Managing Spring Boot Secrets with HashiCorp Vault on Kubernetes |
| 27 | CI/CD for Java Microservices with GitHub Actions: Tests, Images and Kubernetes Deployment |
| 28 | Operating Java Microservices: Load Testing, Failure Drills and Recovery |

The plan was revised on 26 December 2026. If you check out `article-01`, you will see the earlier list
of 25 articles, with different numbers from Article 03 onwards.

## Contributing

Corrections and questions are welcome. [CONTRIBUTING.md](CONTRIBUTING.md) explains how the project works
and what you need to install.

## Licence

[MIT](LICENSE)
