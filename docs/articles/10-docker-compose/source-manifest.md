# Article 10: Source Manifest

*Dockerizing a Spring Boot Application: Dockerfile, Docker Compose and Health Checks*

The [published article](https://www.mycplus.com/software-development/devops/dockerize-spring-boot-docker-compose/) links to the tag `article-10`.

| Item | Value |
|---|---|
| Tag | [`article-10`](https://github.com/mycplus/java-enterprise-microservices/tree/article-10), annotated, object `ba3b85f6556c2fb93dce588515566a1f03ca8754` |
| Commit | `af044c34162feadd61dbb3636fc7fdea6a6dd014` |
| Tree | `5bad9f275a8c3d3f1008715b657322fec302b61d` |
| Merged | [Pull request 24](https://github.com/mycplus/java-enterprise-microservices/pull/24), 2027-01-01 10:54:09 UTC |
| Release | [article-10](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-10) |
| Branch | `article/10-docker-compose` |
| Changes | [Since `article-09`](https://github.com/mycplus/java-enterprise-microservices/compare/article-09...article-10) |

## Files shown in the article

| Subject | File | Lines |
|---|---|---|
| The image | `Dockerfile` | all |
| Product Service and its start order | `infra/compose/compose.yaml` | 4 to 28 |
| The health check of MariaDB | `infra/compose/compose.yaml` | 43 to 49 |

The article shortens the health groups from `application.yml`. Its setup commands use `.env.example`.

## Tests

`./mvnw -B -ntp verify` runs 279 tests: 238 without a database and 41 that need Docker. `HealthEndpointTest`
covers the two new health addresses.

The CI job `docker-build` checks the Compose file, builds the image, starts both containers and reads the
product list. It does not publish the image.
