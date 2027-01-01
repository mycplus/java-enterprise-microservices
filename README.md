# MYCPLUS Enterprise Java Microservices

This repository holds the code for a MYCPLUS article series about building one enterprise application
with Java 25, Spring Boot 4 and Spring Cloud. The application takes customer orders, reserves stock,
collects payment and tracks fulfillment. It starts as a single service and grows, article by article,
into a distributed system running on Kubernetes.

Each new tool arrives when the application has a problem that needs it. In the inventory article, for
example, two orders first compete for the last item in stock, and then the code is changed so that only
one can win.

## Where the project is now

Articles 01 and 02 cover the requirements and the service design. Article 03 adds the products,
prices and categories of Product Service. Article 04 adds an in-memory catalog behind the repository
port, category tree traversal and a paged product query. Article 05 turns Product Service into a
runnable Spring Boot application with public catalog reads, admin product writes and a health
endpoint. Article 06 adds Swagger UI, an OpenAPI contract that a test compares with the code, and one
format for all errors. Article 07 sorts the tests by what they can find, passes the time into the code and
adds a coverage report. Article 08 adds the ownership map, the first Flyway migration for `product_db`
and a local MariaDB service. Article 09 stores the catalog in `product_db` with Spring Data JPA and
Hibernate. Every product response now includes `categoryName`; the contract moves to 1.1.0 with that
field optional, and the list query fetches the category without an N+1 query. Product Service no longer
keeps its catalog in memory.
Article 10 builds a small non-root image, starts Product Service and MariaDB with one Compose command,
adds health checks and a memory limit, and checks the image in CI.

The [series page](https://www.mycplus.com/programming/java/java-enterprise-microservices-tutorial/) lists all
28 articles, published and planned.

With JDK 25 and Docker Engine 29 with Docker Compose 5 installed, run the build from the repository
root:

```bash
./mvnw -B -ntp verify
```

From Article 08 onward, the build starts disposable `mariadb:12.3.4` containers for the schema tests,
the shared-table failure demo and the JPA persistence tests. To start the database and the application
in Compose:

```bash
cp .env.example .env
docker compose --env-file .env -f infra/compose/compose.yaml up -d --build --wait --wait-timeout 300
curl 'http://localhost:8080/api/v1/products?size=3&sort=PRICE_ASC'
```

`--build` matters when you switch to another article or change the code. Without it, Compose starts the
image it built before.

To run Product Service with Maven instead, start only the database. `docker compose up` without a
service name starts Product Service too and takes port 8080:

```bash
set -a; source .env; set +a
docker compose --env-file .env -f infra/compose/compose.yaml up -d --wait mariadb
./mvnw -B -ntp -pl services/product-service spring-boot:run -Dspring-boot.run.profiles=local
```

The application runs Flyway at startup and checks the JPA mapping with `ddl-auto=validate`. The
`db-migrate` profile can still apply the migrations from a shell without starting the application.
`.env` is ignored by Git; `.env.example` holds local placeholder values. Reset the local data and stop
both services with `docker compose --env-file .env -f infra/compose/compose.yaml down -v`; the next start
applies the migrations again. The Maven build starts its own disposable containers and does not use the
Compose volume.

Open `http://localhost:8080/swagger-ui.html` to see and try the API. In another shell, request a page of
products, check health and send a bad page size:

```bash
curl 'http://localhost:8080/api/v1/products?size=3&sort=PRICE_ASC'
curl http://localhost:8080/actuator/health
curl -i 'http://localhost:8080/api/v1/products?size=101'
```

The last request returns an error with the code `INVALID_REQUEST`.
The default profile starts with the six categories and no products; the `local` profile seeds twelve
sample products once when the product table is empty. Both runtime profiles need the Compose database
and the `.env` values; the `test` profile uses fixtures without a database. Admin routes under
`/api/v1/admin/**` have no authentication until Article 11, so the published port stays on
`127.0.0.1`; inside Compose the service listens on `0.0.0.0` only for the other container. See the
[Product Service README](services/product-service/README.md) for the
endpoints, profiles and sample data. Product Service stores its catalog in `product_db`; the schema
and query notes are in the [Product Service README](services/product-service/README.md#database).

| No. | Article | Code | Release |
|---:|---|---|---|
| 01 | [Project overview and requirements](https://www.mycplus.com/software-development/enterprise-java-microservices-project-overview/) | [article-01-v1.1](https://github.com/mycplus/java-enterprise-microservices/tree/article-01-v1.1) | [Release](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-01-v1.1) |
| 02 | [Service boundaries and communication](https://www.mycplus.com/software-development/microservices-architecture-service-boundaries/) | [article-02](https://github.com/mycplus/java-enterprise-microservices/tree/article-02) | [Release](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-02) |
| 03 | [Products and prices in plain Java](https://www.mycplus.com/programming/java/java-domain-modeling-records-value-objects/) | [article-03](https://github.com/mycplus/java-enterprise-microservices/tree/article-03) | [Release](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-03) |
| 04 | [An in-memory catalog with Java collections](https://www.mycplus.com/programming/java/java-collections-streams-in-practice/) | [article-04](https://github.com/mycplus/java-enterprise-microservices/tree/article-04) | [Release](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-04) |
| 05 | [A REST API with Spring Boot](https://www.mycplus.com/programming/java/spring-boot-rest-api/) | [article-05-v1.1](https://github.com/mycplus/java-enterprise-microservices/tree/article-05-v1.1) | [Release](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-05-v1.1) |
| 06 | [Swagger UI, an API contract and one error format](https://www.mycplus.com/programming/java/spring-boot-openapi-error-handling/) | [article-06](https://github.com/mycplus/java-enterprise-microservices/tree/article-06) | [Release](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-06) |
| 07 | [Unit tests with JUnit, Mockito and MockMvc](https://www.mycplus.com/programming/java/spring-boot-unit-testing-junit-mockito/) | [article-07](https://github.com/mycplus/java-enterprise-microservices/tree/article-07) | [Release](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-07) |
| 08 | [Database per service, with a first Flyway migration](https://www.mycplus.com/software-development/microservices-database-design/) | [article-08](https://github.com/mycplus/java-enterprise-microservices/tree/article-08) | [Release](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-08) |
| 09 | [Spring Data JPA, Hibernate and the N+1 problem](https://www.mycplus.com/programming/java/spring-data-jpa-hibernate-mariadb/) | [article-09](https://github.com/mycplus/java-enterprise-microservices/tree/article-09) | [Release](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-09) |
| 10 | [Dockerfile, Docker Compose and health checks](https://www.mycplus.com/software-development/devops/dockerize-spring-boot-docker-compose/) | [article-10](https://github.com/mycplus/java-enterprise-microservices/tree/article-10) | [Release](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-10) |

To look at the project as it was for an article, check out its tag:

```text
git clone https://github.com/mycplus/java-enterprise-microservices.git
cd java-enterprise-microservices
git switch --detach article-10
```

## What the application does

A customer signs in, browses products and places an order. The system reserves the stock and charges a
simulated payment provider. An administrator then marks the order as fulfilled, and the customer gets a
simulated email.

| Component | Responsibility |
|---|---|
| API Gateway | One address for clients, with routing and token checks |
| User Service | Customer profiles and addresses |
| Product Service | Catalog, categories and prices |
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
- [Data ownership and schemas](docs/architecture/data-ownership.md) maps each table to one service and
  shows the ER diagrams.
- [Decision records](docs/adr/README.md) give the reasons behind the main choices.
- [OpenAPI contracts](contracts/openapi/README.md) and the [Product Service contract](contracts/openapi/product-service.yaml)
  describe the API and how generated docs are compared with the reviewed file.
- [API error codes](docs/api/error-codes.md) and [API versioning](docs/api/versioning.md) define the
  shared error format and change rules.
- [Release records](docs/articles/article-milestones.yml) list the commit, pull request and Release of
  every published tag.
- [Testing conventions](docs/testing/README.md) say which kind of test to write and how.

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

The plan was revised on 26 December 2026. The older tag `article-01` still shows the earlier list
of 25 articles, with different numbers from Article 03 onwards.

## Contributing

Corrections and questions are welcome. [CONTRIBUTING.md](CONTRIBUTING.md) explains how the project works
and what you need to install.

## License

[MIT](LICENSE)
