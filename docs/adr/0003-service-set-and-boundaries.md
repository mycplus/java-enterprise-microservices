# ADR-0003: Service set and boundaries

**Status:** Proposed  
**Date:** 2026-12-28  
**Deciders:** Repository owner  
**Related articles:** 01, 02

This record extends [ADR-0002](0002-v1-scope-and-component-boundary.md). It does not supersede
the accepted scope or reopen the component list.

## Context

Article 01 set the first release to six business services and an API Gateway. That list named
the components but did not settle where each boundary belongs, what each service must not own
or why no further services are added. Article 02 has to make those choices before later
articles bind contracts and code to them.

The requirements cover one seller, one warehouse, one currency, manual fulfillment and simulated
payments and email. A single team could implement that scope in a modular monolith. The series
still needs separate services so readers can see owned data, a hard contract, independent
deployment and partial failure. The target is a teaching design, not a claim that a shop of this
size needs six deployments.

## Decision

Use six data-owning business services and an API Gateway. Each service owns its data, decisions
and write path; another service reads through an API or a message, never through a shared table.
Keycloak is the external identity provider. The payment provider is external and is simulated by
WireMock. Neither is a business service.

The boundaries follow the business records and decisions:

- User Service owns profiles and addresses keyed by the token subject. Keycloak owns credentials,
  clients and roles.
- Product Service owns products, categories, prices and publication status.
- Inventory Service owns stock counters, movements, reservations and expiry.
- Order Service owns orders, snapshots, status history, request idempotency, the order process and
  local reports.
- Payment Service owns payments, refunds, the provider adapter and provider idempotency keys.
- Notification Service owns notification records, attempts and the inbox for order events.
- API Gateway owns routing, edge token validation, correlation seeding and coarse request
  controls. It holds no business data and makes no ownership decision.

Do not add a Cart, Fulfillment, Shipping, Reporting, Analytics, Search or separate orchestrator
service. Do not let two services share tables or foreign keys. Order and User data needed later
is copied into an order snapshot.

This target split is proposed for the series because it makes the boundaries and failure paths
visible. A comparable single-team product with one warehouse would be better served by a modular
monolith until a boundary has its own release cadence, team, scaling or availability reason.

## Alternatives considered

| Alternative | Why it was not chosen |
|---|---|
| A modular monolith | It would keep local ACID transactions and a simpler deployment, and it is the right default for a comparable real shop. It would hide the hard network, ownership and failure lessons this series exists to teach. |
| Merge Product and Inventory | Price, catalog and publication change for different reasons from stock and reservations. The stock invariants and ownership rules need a separate boundary. |
| Merge Order and Payment | The order process needs order state and compensation; Payment isolates the provider protocol, keys and refund state. Combining them would let provider concerns leak into the order model. |
| Add fulfillment, reporting, search or a cart service | Each would add another deployable, store or failure path without a distinct data-ownership need in v1. |
| A shared database or schema | It would make a schema change a joint release and let one service lock or rewrite another service's data. |
| A separate saga orchestrator | Order already owns the outcome, status history and process state. A second orchestrator would duplicate that responsibility. |

## Consequences

### Positive

- Each business fact has one owning service and one write path.
- Services can change their schema and internals without editing another service.
- The order process has one place to record status, history and compensation decisions.
- The rejected services keep the target small enough to understand and test.

### Negative and accepted costs

- No local transaction spans the order, stock and payment services. The target needs a saga,
  outbox, inbox and idempotent handling.
- A network call can fail while the remote service has already changed its data.
- The platform has more deployables, configuration and operational work than a monolith.
- A second warehouse or an independent stock team could require a new decision about Inventory
  Service's boundary and ownership.

## Follow-up and verification

- [ADR-0004](0004-no-discovery-or-config-server.md) records the discovery and configuration
  boundary.
- [ADR-0005](0005-order-saga-orchestration.md) records the communication and orchestration
  choice.
- The [ownership map](../architecture/ownership.md) maps all 55 requirements to one accountable
  owner entry and lists collaborators.
- The [container diagram](../architecture/diagrams/containers-target.svg) and
  [communication matrix](../architecture/communication.md) must agree with this record.
- Article 08 defines schemas and migrations. Article 24 implements the target order process.

## References

- [Requirements overview](../requirements.md)
- [Architecture overview](../architecture/overview.md)
- [Service boundaries](../architecture/service-boundaries.md)
- [ADR-0002](0002-v1-scope-and-component-boundary.md)
- Martin Fowler, [Microservice Premium](https://martinfowler.com/bliki/MicroservicePremium.html) and [Monolith First](https://martinfowler.com/bliki/MonolithFirst.html)
- Microsoft Azure Architecture Center, [Use domain analysis to model microservices](https://learn.microsoft.com/en-us/azure/architecture/microservices/model/domain-analysis)
