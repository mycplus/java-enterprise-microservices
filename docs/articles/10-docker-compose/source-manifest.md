# Article 10: Source Manifest

*Dockerizing a Spring Boot Application: Dockerfile, Docker Compose and Health Checks*

The article links to the tag `article-10`. The commit and Release are added here after publication, because
a tag cannot contain its own commit.

| Item | Value |
|---|---|
| Branch | `article/10-docker-compose` |
| Pull request | [Pull request 24](https://github.com/mycplus/java-enterprise-microservices/pull/24) |
| Base | `fd929ff7ab2adfef386f8187a5d419b942928792` on `main` |
| Planned article URL | https://www.mycplus.com/software-development/devops/dockerize-spring-boot-docker-compose/ |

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
