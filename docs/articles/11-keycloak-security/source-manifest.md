# Article 11: Source Manifest

*Securing Spring Boot Microservices with Keycloak: OAuth 2.0, JWT and Role-Based Access*

The article will link to the tag `article-11`. The commit and Release are added here after publication,
because a tag cannot contain its own commit.

| Item | Value |
|---|---|
| Branch | `article/11-keycloak-security` |
| Pull request | [Pull request 28](https://github.com/mycplus/java-enterprise-microservices/pull/28) |
| Planned article URL | https://www.mycplus.com/programming/java/spring-boot-keycloak-oauth2-jwt/ |

## Files shown in the article

@@FILES

## Tests

`./mvnw -B -ntp verify` runs 331 tests: 282 without a container and 49 that need Docker. The CI job
`docker-build` also starts the whole stack and signs in with both demo users.
