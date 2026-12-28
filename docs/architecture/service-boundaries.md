# Service Boundaries

**Status:** Target design for Article 02. The repository contains documents and diagrams only; no service exists yet.  
**Related decisions:** [ADR-0003](../adr/0003-service-set-and-boundaries.md), [ADR-0004](../adr/0004-no-discovery-or-config-server.md), [ADR-0005](../adr/0005-order-saga-orchestration.md)

The first design question is whether the platform should be split at all. Article 01 made
the scope small: one seller, one warehouse, one currency, manual fulfillment and simulated
payments and email. That scope would fit inside a modular monolith. This series still builds
six data-owning services and one API Gateway because independent ownership, contracts and
partial failure are the subjects being taught. The split is a teaching target, not a claim
that every shop of this size needs six deployments.

The [system context](context.md) shows the actors and external systems. This page shows the
target containers and the boundaries between them.

## Monolith or microservices

| Question | Modular monolith | Six services and a gateway |
|---|---|---|
| Who owns the data? | One schema and one deployment; modules share tables by discipline. | Each service owns its schema, user and write path; another service reads through an API or a message. |
| How does an order stay consistent? | Local transactions cover order, stock and payment rows together. | No transaction spans services. The order needs an orchestrated saga, compensation, an outbox and idempotent messages. |
| What happens when one part fails? | A process failure can take the whole application down. | A failed service can fail alone, but network calls, retries and partial states add new failure paths. |
| How is it deployed? | One artifact and one pipeline. | Seven deployables can be released separately, with more operational work. |
| How does it scale? | The whole application scales together. | Individual services can scale. Current single-warehouse demand does not justify that cost. |
| Who works on it? | One team can hold the whole model in its head. | Separate teams can own services end to end. The series uses one author and a small target. |

What a modular monolith gives up is real: independent deployment, independent scaling, a
hard boundary around each data store, failure isolation and forced contracts at every call.
What it keeps is also real: local ACID transactions, local calls, one release and simpler
debugging. A single-team shop with one warehouse should start with the monolith and split
only when a boundary has its own release cadence, team, scaling or availability reason. For
this series, the target is the six-service column because the later articles must build and
test those boundaries.

## Target containers

![Container diagram of six services, an API Gateway, Kafka, Keycloak, a payment provider simulator, and supporting infrastructure. Clients sign in through Keycloak; the Gateway and the five services with an API fetch JWKS. Order Service calls Product Service synchronously and uses Kafka for Inventory, Payment and Notification; the target is not built yet.](diagrams/containers-target.svg)

*Figure 2. Target containers after Article 24. The API Gateway routes synchronous HTTP requests to five services. Order Service calls Product Service for prices, coordinates Inventory and Payment through Kafka, and sends events to Notification Service. Clients sign in through Keycloak; the Gateway and the five services with an API fetch JWKS to validate tokens. Each service owns its schema.*

Articles 13 and 16 first build a synchronous Order-to-Inventory and Order-to-Payment baseline.
That baseline exposes partial failure and is replaced at Article 24. The diagram and the
communication matrix show the target after Article 24.

Clients sign in through Keycloak. The API Gateway and the five services with an API fetch signing keys
from Keycloak and validate tokens themselves. Notification Service has no API and receives no tokens. The edge check at the Gateway does not replace the
resource server's check.

## Components and responsibilities

| Component | Owns | Does not own | Store and surface |
|---|---|---|---|
| API Gateway | Routing, edge token validation and relay, correlation seeding, coarse request controls | Business rules, ownership checks, aggregation, saga state, persistent data | No store; public `/api/v1/**`; internal routes are not exposed |
| User Service | Profiles and addresses keyed by the token subject | Passwords, roles, login, orders | `user_db`; customer profile and address endpoints |
| Product Service | Products, categories, prices, publication status and the catalog read model | Stock, reservations, orders, payments | `product_db`; public catalog, admin products, internal price lookup |
| Inventory Service | Stock counters, reservations, availability, expiry, outbox and inbox | Price, catalog detail, order status, payment | `inventory_db`; public availability, admin stock, Kafka commands and replies |
| Order Service | Orders, snapshots, history, idempotency, saga state, deadlines, fulfillment, local reports, outbox and inbox | Stock counters, payment records, provider charging, credentials | `order_db`; customer and admin order endpoints, Kafka commands and events, synchronous Product lookup |
| Payment Service | Payments, refunds, the provider adapter, provider keys, reconciliation, outbox and inbox | Order status, authoritative price, stock, cardholder data | `payment_db`; read-only admin diagnostics, Kafka commands and replies, synchronous provider calls |
| Notification Service | Notification records, templates, attempts and inbox | Order state, saga decisions, synchronous calls from Order | `notification_db`; no public API, Kafka consumer only |

The [requirement ownership map](ownership.md) assigns one accountable owner entry to each
of the 55 requirements. A requirement can involve several services; the map keeps the
accountable owner separate from its collaborators.

## Rejected services and shared data

The following were considered and left out:

- A separate Fulfillment or Shipping service. Fulfillment is one manual transition from
  `CONFIRMED` to `FULFILLED` inside Order Service, with no carrier integration.
- A Reporting or Analytics service. Order and Payment serve their own read models without a
  cross-service join.
- A Search service. MariaDB filters and indexes cover the single-warehouse catalog.
- A Cart service. The client submits order lines in one request.
- A separate saga orchestrator. Order Service already owns the order outcome and process
  state, so a second state store would duplicate that responsibility.
- A shared table or foreign key between services. Direct access would undo the data
  ownership boundary. Order and User data needed later is copied into an order snapshot.

The one MariaDB server is a local deployment choice. Each service has its own schema and
database user; a service never reads another service's tables. A production deployment could
move schemas to separate servers without changing ownership.

## Where the decisions are written

- [ADR-0003](../adr/0003-service-set-and-boundaries.md): the service set and why these boundaries.
- [ADR-0004](../adr/0004-no-discovery-or-config-server.md): why there is no discovery or
  configuration server.
- [ADR-0005](../adr/0005-order-saga-orchestration.md): why Order Service orchestrates the
  target order flow.
- [Communication](communication.md): the call matrix, failure directions and absent calls.
- [Requirement ownership](ownership.md): the 55-row owner map.
