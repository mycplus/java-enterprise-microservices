# System Context

**Status:** Target context for Article 02. Nothing in the diagram is deployed at this milestone.  
**Related decisions:** [ADR-0002](../adr/0002-v1-scope-and-component-boundary.md), [ADR-0003](../adr/0003-service-set-and-boundaries.md)

The platform belongs to a fictional single-warehouse seller. One order can touch a customer,
an administrator, a payment provider and several services, so the boundary has to say who uses
the system and which systems sit outside it. This page shows that boundary before any service
exists. The [service boundaries](service-boundaries.md) page shows the containers inside it.

![Context diagram with four actor groups on the left, the order platform in the center, and Keycloak and a simulated payment provider on the right.](diagrams/system-context.svg)

*Figure 1. System context. Four actor groups use the platform; Keycloak and the simulated payment provider sit outside the boundary.*

## Actors and external systems

The requirements name six actors. Four use the platform; two are external systems.

| Actor | Kind | Relationship to the platform |
|---|---|---|
| Customer | Person | Signs in, reads the public catalog, manages a profile and addresses, and places and follows their own orders. |
| Administrator | Person | Manages the catalog and stock, fulfills orders and reads order and payment reports. |
| API client | Client application | Integrates with the platform using an OAuth 2.0 user or service token. |
| Platform operator | Operations role | Deploys, observes, triages and recovers the system with local tools and runbooks. |
| Keycloak | External identity provider | Hosts registration and sign-in and issues tokens. It owns credentials, clients and roles in its own database. |
| Payment provider simulator | External provider | WireMock stands in for a provider that accepts or declines charges, reports status and refunds simulated payments. |

Keycloak and the payment provider simulator are outside the platform boundary. They are not
business services and are not owned by this repository. The payment simulator is never exposed
through the API Gateway.

The six business services and the API Gateway inside the platform, their data ownership and their
calls are on the [service boundaries](service-boundaries.md) and [communication](communication.md)
pages. The requirements for these actors are in
[the requirements overview](../requirements.md) section 3.
