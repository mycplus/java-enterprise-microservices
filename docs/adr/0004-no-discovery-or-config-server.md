# ADR-0004: No discovery or config server

**Status:** Accepted  
**Date:** 2026-12-28  
**Deciders:** Repository owner  
**Related articles:** 02, 13, 15, 25, 26

## Context

Services need to find each other and read configuration. Eureka is a current Spring Cloud
service-discovery option, and Spring Cloud Config Server is a current option for centralized
configuration. Both can solve real problems in a large, changing estate. They also add a
service to operate and a startup dependency.

This target runs on one local machine with Docker Compose and in a local Kubernetes cluster.
The service set and environments are small. Compose gives each service a DNS name. Kubernetes
creates DNS records for Services. Non-secret configuration can live in profiles, environment
variables and ConfigMaps; secrets belong in Vault.

## Decision

Do not add Eureka, Consul, etcd or another discovery server, a Spring Cloud Config Server or a
service mesh for discovery. The platform supplies service names: Compose service names in local
containers and Kubernetes Service DNS in the cluster. Routes and base URLs come from configured
values and environment variables. Non-secret defaults live in profiles and environment
configuration; ConfigMaps may hold non-secret deployment configuration; secrets come from Vault.

The Gateway's routes are configuration. A service's outbound base URLs are configuration. A new
service or environment must update those values and redeploy; no runtime registry or remote
configuration server sits on the startup path.

This is a scoped choice for this topology. Eureka and Spring Cloud Config are not obsolete.
Reconsider this decision when the platform spans several clusters, uses non-orchestrated hosts
that cannot provide stable names, or needs a runtime registry or dynamic configuration that a
redeploy cannot cover.

## Alternatives considered

| Alternative | Why it was not chosen |
|---|---|
| Eureka or Consul for discovery | Platform DNS already gives stable names for this small, orchestrated topology. A registry adds another service to run, monitor and recover. |
| Spring Cloud Config Server | Profiles, environment variables and ConfigMaps cover the small number of non-secret values. A config server adds another startup dependency and a place where configuration can drift. |
| A service mesh | Its discovery, routing and certificate features are not needed for this target. The project already puts token checks at the Gateway and each service. |
| Vault for every configuration value | Vault is authoritative for secrets. Non-secret settings do not need secret storage, and putting all configuration there would make Vault a general config store. |
| Hard-coded URLs and secrets | URLs become environment-specific and secrets would enter Git. Both are unacceptable. |

## Consequences

### Positive

- The local system has fewer services to operate and one less startup dependency.
- Service names come from the platform that runs them.
- Non-secret configuration and secrets have separate homes.
- The route table and configured base URLs are easy to inspect in a pull request.

### Negative and accepted costs

- Adding or moving a service requires configuration and a restart or redeploy.
- There is no runtime instance registry outside the orchestrator's Service objects.
- Configuration changes do not propagate immediately through a central server.
- A future multi-cluster or non-orchestrated deployment may need Eureka or a config server.
- ConfigMaps are not secret storage and do not replace Vault.

## Follow-up and verification

- Article 13 configures the HTTP client's base URL and service credential.
- Article 15 defines Gateway routes in configuration.
- Articles 25 and 26 run the services on local kind and supply non-secret values and Vault
  references. The exact property names and manifests are recorded in those articles.
- Revisit the decision if a service runs outside Compose and Kubernetes or if the number of
  environments and services makes static configuration a repeated source of errors.

## References

- [Service boundaries](../architecture/service-boundaries.md)
- [Communication matrix](../architecture/communication.md)
- [ADR-0003](0003-service-set-and-boundaries.md)
- [Spring Cloud Config reference](https://docs.spring.io/spring-cloud-config/reference/)
- [Spring Cloud Netflix reference](https://docs.spring.io/spring-cloud-netflix/reference/)
- [DNS for Services and Pods](https://kubernetes.io/docs/concepts/services-networking/dns-pod-service/)
- [Networking in Compose](https://docs.docker.com/compose/how-tos/networking/)
- [ConfigMaps](https://kubernetes.io/docs/concepts/configuration/configmap/)
