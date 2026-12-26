# Architecture Overview

**Status:** Target direction at Article 01. Not implemented and not a finished architecture.  
**Audience:** Readers of the series and contributors who need the big picture before the
detailed decisions.  
**Related:** [Requirements overview](../requirements.md),
[Requirements traceability](../traceability.md), [ADR index](../adr/README.md)

## 1. What exists now

At `article-01` the repository contains documentation only. There is no Maven build, service,
database, message broker, container, gateway, identity realm or deployment. The table below
distinguishes the approved target from the current state so no reader mistakes a diagram for
working software.

| Area | Target after Article 16 | At Article 01 |
|---|---|---|
| Business services | User, Product, Inventory, Order, Payment and Notification | None |
| Edge | Spring Cloud Gateway Server WebFlux | None |
| Identity | Keycloak with `CUSTOMER` and `ADMIN` realm roles | None |
| Persistent data | One MariaDB server, one schema and credential per service | None |
| Messaging | Kafka in KRaft mode with an outbox and inbox | None |
| Cache | Redis for a product cache and bounded coordination | None |
| Payment provider | External simulator represented by WireMock | None |
| Local deployment | Docker Compose, then kind with Gateway API | None |
| Build and CI | Maven Wrapper, JUnit tests and progressive GitHub Actions | No build or workflow |

Later articles add each part. Article 02 turns this overview into a reviewed architecture with
diagrams and decision records. Article 03 defines the logical data model. Articles 04 to 16
implement the services and the reliable order flow.

## 2. System at a glance

The platform has seven named components. Six own business data. The API Gateway owns no
business data and is the HTTP entry point.

| Component | Data it owns | Main responsibility |
|---|---|---|
| API Gateway | None | Route HTTP requests, validate tokens at the edge, add correlation and relay identity |
| User Service | Profiles and addresses | Customer self-service and the link from the token subject to a person |
| Product Service | Products, categories and prices | Catalogue, publication state and the authoritative current price |
| Inventory Service | Stock, movements and reservations | Atomic reservation, confirmation and release of stock |
| Order Service | Orders, snapshots, lifecycle, saga state, outbox and inbox | Accept orders, own the saga and expose order history and reports |
| Payment Service | Payments, refunds and provider references | Call the external provider and expose read-only payment diagnostics |
| Notification Service | Notification records and attempts | Turn customer-visible order events into simulated email attempts |

Supporting infrastructure does not own business data in the platform domain:

- **Keycloak** owns credentials, clients, sessions and realm roles. The application never stores
  passwords.
- **MariaDB** is the relational store for this project. Keycloak uses its own separate
  `keycloak_db`; it is not shared with any business service.
- **Kafka** transports durable commands and events. It is not a business data owner.
- **Redis** provides a rebuildable product cache and bounded scheduler coordination. It is not
  the source of truth for stock or idempotency.
- **Vault** provides runtime secrets. ConfigMaps hold non-secret configuration only.
- **WireMock** represents the external payment provider in local and test environments. It is
  not an application microservice.
- **OpenTelemetry Collector, Prometheus, Grafana, Loki, Tempo and Alloy** form the optional
  observability profile.

## 3. Ownership boundaries

Data ownership is a rule, not a diagram preference. Each service reads and writes its own
schema. No service selects from another service's schema, declares a cross-service foreign key
or returns its persistence entities as an API contract.

The important ownership choices are:

- Product Service answers "what is the current price and is this product active?" Order Service
  stores a snapshot at order time and never asks Product again to explain an old order.
- Inventory Service answers whether it can reserve every requested line. Order Service owns the
  business decision to proceed, the order total and the saga.
- Payment Service owns payment and refund records. Order Service stores the outcome and its own
  obligation flags. Neither service reads the other's table.
- Notification Service receives order events. Its failures never change an order. It may lack
  an in-app inbox; only simulated email is in scope.
- Admin reporting reads Order Service data. It does not join User, Payment or Product tables to
  build a cross-domain report.

The boundary is intentionally small. A new component must justify a distinct data
responsibility, a clear team or deployment boundary and a real failure mode. Similar-looking
code in two services is not enough reason to add a shared domain library.

## 4. Communication

### 4.1 Target for the order path

The Gateway routes client traffic to the owning service. Edge authentication checks the token.
Each resource server validates the token again and enforces role, scope and ownership.

Only one synchronous service dependency remains on the target order path:

```text
Order Service --(current product name, price and active state)--> Product Service
```

The call is bounded. If Product Service is unavailable, Order Service rejects the order as
retryable rather than guessing a price. The client is not allowed to send the authoritative
price or total.

Order, Inventory and Payment coordinate state changes through Kafka commands and replies.
Order owns the process. Every state change writes its domain rows and outbox rows in one local
database transaction. Consumers apply effects once through an inbox and natural keys. A relay
publishes outbox rows in order. Delivery is at least once and effects are idempotent. No
distributed transaction or exactly-once promise is made.

Payment Service calls the external provider for a charge, a refund or a status query. That
call is outside the platform. A timeout does not prove failure; an unknown payment remains
pending until reconciliation.

### 4.2 Earlier teaching baseline

Articles 08 and 10 add temporary synchronous calls from Order Service to Inventory and Payment.
They expose partial-failure gaps that a local transaction cannot solve. Article 16 removes
those calls and introduces the orchestrated saga. Earlier tags keep their teaching baseline
because tags are immutable. A reader on `article-10` must not assume the target reliability
claims already hold.

### 4.3 Request, event and reply contracts

REST resources use `/api/v1`. Failures use Problem Details with a correlation identifier.
Kafka messages use an envelope with a message identifier, type, version, order identifier,
correlation and timestamp. Orders are keyed by order identifier so messages for one order keep
their relative order. The full topic and event catalogue is introduced by the articles that
implement it.

## 5. Reliability and consistency

The target uses an orchestrated saga owned by Order Service. It does not use a database
transaction spanning services, two-phase commit or a choreography-only flow.

The customer-visible order states are `PENDING`, `AWAITING_PAYMENT`, `PROCESSING`, `CONFIRMED`,
`FULFILLED`, `CANCELLING` and `CANCELLED`. `CANCELLED` means no stock hold remains and no
captured payment remains unrefunded. `CANCELLING` is visible while obligations settle.

Three cases matter for the requirements:

- A definite payment decline releases the stock hold before the order becomes `CANCELLED`.
- A payment timeout stays unknown and is reconciled. It is not treated as a decline.
- A payment captured before stock confirmation fails is fully refunded before `CANCELLED`. If
  the refund cannot complete, the order stays unresolved instead of appearing clean.

A customer-visible event becomes one notification record per message and template. A crash
between sending and recording may produce a duplicate email. No delivery guarantee is claimed.
This is a deliberate trade-off, not a hidden gap.

The state machines, event catalogue, deadlines and compensation rules are specified in the
articles that introduce them. This overview does not replace those contracts.

## 6. Identity and security

Keycloak provides OpenID Connect. Users sign in with Authorization Code flow and Proof Key for
Code Exchange. Services use client credentials only for the small synchronous calls that need
them.

The target has `CUSTOMER` and `ADMIN` realm roles. User tokens share the API audience because
the Gateway relays them to more than one user-facing service; roles, scopes and ownership
checks separate permissions. Service tokens are audience-isolated. The Order to Product
service credential can read only the product lookup it needs. At the target, Inventory and
Payment accept no user token and Order has no HTTP client for them.

The Gateway is not the only security boundary. Every resource server validates tokens and
ownership. Untrusted headers such as `X-User-Id` or `X-Roles` never establish identity.

No password, real card number, security code, private key or production secret is stored,
logged or committed. The payment token is a simulated value. Real payment handling would
require provider-hosted tokenisation and a payment-card compliance scope that this project
does not claim.

## 7. Data and persistence

The target is one local MariaDB cluster with a separate schema and database user per business
service. A service applies its own Flyway migrations. Tests use a clean schema, not a shared
developer data set.

Money uses `DECIMAL(19,2)` in the database and `BigDecimal` in Java. API and event amounts are
decimal strings. Timestamps are UTC and identifiers are UUIDs.

Product Service holds a rebuildable cache in Redis. Cache invalidation is best effort. Cache
failure falls back to the database and never makes cached stock the source of truth.

Article 03 owns the logical data model and invariants. The ownership table in
[requirements.md](../requirements.md) is the current summary.

## 8. Deployment and observability

The learning deployment has two stages. Docker Compose runs dependencies first and the full
application stack later. A local kind cluster then runs the services behind Gateway API and
NGINX Gateway Fabric, with Kustomize manifests, probes and Vault-held runtime secrets.
Kubernetes Secrets are not the primary application secret store; any bootstrap use is limited
and documented.

The observability profile is optional. It adds the OpenTelemetry Collector, Prometheus,
Grafana, Loki, Tempo and Alloy. Services expose health and readiness, structured logs,
metrics and traces. A learner can run the order path without the full observability profile.

The target is a learning topology, not a high-availability production design. Stateful
dependencies are single points of failure and the article that deploys them says so.

## 9. What this overview does not decide

This article establishes the vocabulary, scope and direction. Later articles own the details:

| Question | Owner |
|---|---|
| Service boundaries, communication choices and target architecture views | Article 02 |
| Logical data model, tables and constraints | Article 03 |
| Domain types and Java language design | Article 04 |
| API resources, errors and contract conventions | Articles 05 and 09 |
| Persistence and migration design | Article 06 |
| Identity implementation and service scopes | Articles 07, 09 and 17 |
| Saga, outbox, inbox and compensation contracts | Articles 16 and 19 |
| Cache and resilience policies | Articles 14 and 15 |
| Observability topology | Articles 20 and 21 |
| Container and Kubernetes deployment | Articles 22 and 23 |

Where this overview and a later accepted ADR disagree, the accepted ADR and the tagged
implementation win. Record the change instead of editing history silently.

## 10. Related documents

- [Requirements overview](../requirements.md)
- [Requirements traceability](../traceability.md)
- [ADR-0002: v1 scope and component boundary](../adr/0002-v1-scope-and-component-boundary.md)
- [Repository README](../../README.md)
- [Contributing guide](../../CONTRIBUTING.md)
