# Article 11: Source Manifest

*Securing Spring Boot Microservices with Keycloak: OAuth 2.0, JWT and Role-Based Access*

The [published article](https://www.mycplus.com/programming/java/spring-boot-keycloak-oauth2-jwt/) links to the tag `article-11`.

| Item | Value |
|---|---|
| Tag | [`article-11`](https://github.com/mycplus/java-enterprise-microservices/tree/article-11), annotated, object `b24e7738918b22313a3eaf9c6357624ac0ae13b7` |
| Commit | `86cce60129596076a1ae77423bfd6d8e36183c49` |
| Tree | `f655a60be470ddd4705cb4440697f4a8190d399e` |
| Merged | [Pull request 28](https://github.com/mycplus/java-enterprise-microservices/pull/28), 2027-01-01 23:13:34 UTC |
| Release | [article-11](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-11) |
| Branch | `article/11-keycloak-security` |
| Changes | [Since `article-10`](https://github.com/mycplus/java-enterprise-microservices/compare/article-10...article-11) |

## Files shown in the article

| Subject | File | Lines |
|---|---|---|
| Keycloak | `infra/compose/compose.yaml` | 66 to 81 |
| The application that may ask for a login | `infra/keycloak/mycplus-realm.json` | 28 to 43 |
| Which tokens are accepted | `services/product-service/src/main/resources/application.yml` | 24 to 34 |
| Who may call what | `services/product-service/src/main/java/com/mycplus/platform/product/security/SecurityConfiguration.java` | 30 to 39 |
| The profile of the caller | `services/user-service/src/main/java/com/mycplus/platform/user/web/UserController.java` | 36 to 40 |

It also links to `JpaUserRepository` and to the `SecurityTestConfiguration` of Product Service.

## Tests

`./mvnw -B -ntp verify` runs 331 tests: 282 without a container and 49 that need Docker. The CI job
`docker-build` also starts the whole stack and signs in with both demo users.
