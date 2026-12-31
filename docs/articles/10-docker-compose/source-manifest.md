# Article 10: Source Manifest

*Dockerizing a Spring Boot Application: Dockerfile, Docker Compose and Health Checks*

The article links to the tag `article-10`. The commit and Release are added here after publication,
because a tag cannot contain its own commit.

| Item | Value |
|---|---|
| Branch | `article/10-docker-compose` |
| Pull request | [Pull request 24](https://github.com/mycplus/java-enterprise-microservices/pull/24) |
| Base | `fd929ff7ab2adfef386f8187a5d419b942928792` on `main`, 2027-01-01 |
| Planned tag | `article-10` |
| Planned article URL | https://www.mycplus.com/software-development/devops/dockerize-spring-boot-docker-compose/ |
| Previous article | [Article 09](https://www.mycplus.com/programming/java/spring-data-jpa-hibernate-mariadb/) uses tag `article-09` |

## Code shown in the article

| Subject | File | Lines |
|---|---|---|
| Build and runtime image | `Dockerfile` | 1 to 31 |
| Product Service in Compose | `infra/compose/compose.yaml` | 4 to 27 |
| Liveness and readiness groups | `services/product-service/src/main/resources/application.yml` | 38 to 47 |

The article also describes `.dockerignore` in the text and links to the image, the Compose file and the
health configuration. Its setup commands use `infra/compose/compose.yaml` and `.env.example`.

## Tests

`./mvnw -B -ntp verify` runs 279 tests: 238 that need no container or database and 41 that start MariaDB.

- `HealthEndpointTest` now checks `/actuator/health/liveness` and `/actuator/health/readiness`; the
  aggregate health response lists the two groups.
- `CatalogPersistenceIT` has 14 tests, `ProductSchemaIT` 24, and the MariaDB failure demos 3.
- The Compose failure experiment, health checks, memory limit, graceful stop, layer cache and canary
  scans are recorded in `ARTICLES/10-docker-compose/evidence.md`. The startup failure is a Compose
  experiment, not a JUnit failure-demo class.
- The `docker-build` CI job builds the image, validates `docker compose config`, starts the stack,
  reads the product list and stops it. It pushes nothing.

## Setup

The local profile seeds the twelve sample products when the product table is empty. The runtime needs
the Compose MariaDB service and the `PRODUCT_DB_*` values in `.env`; Compose itself sets the container
URL to `mariadb:3306`. `docker compose up` starts the service and the database; readers who run the
service with Maven use `up -d --wait mariadb`.

The container listens on `0.0.0.0` inside the Compose network, while the published port stays on
`127.0.0.1:8080`. The liveness group contains `livenessState`; readiness adds `readinessState` and
`db`. The root `Dockerfile` and `.dockerignore` apply to the whole repository because the build context
is the repository root.

After publication, add the tag, commit, Release, live URL, the series page update, the `Docker` tag and
the forward link from Article 09.
