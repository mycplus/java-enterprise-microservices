# Communication Matrix

**Status:** Target state after Article 24. Articles 13 and 16 use a synchronous baseline first; Article 24 replaces those calls.  
**Related decisions:** [ADR-0004](../adr/0004-no-discovery-or-config-server.md), [ADR-0005](../adr/0005-order-saga-orchestration.md)

The [service boundaries](service-boundaries.md) page says who owns what. This page says which
components call each other, how the call travels and what happens when it fails. The rule is
per interaction: use a synchronous HTTP call when the caller needs a current answer before it
can continue, and use a Kafka command, reply or event when the work can finish later.

## Component matrix

Rows are callers. Columns are callees. The matrix shows the target after Article 24.

| Caller | API Gateway | User Service | Product Service | Inventory Service | Order Service | Payment Service | Notification Service |
|---|---|---|---|---|---|---|---|
| API Gateway | Self | Sync HTTP | Sync HTTP | Sync HTTP | Sync HTTP | Sync HTTP | None |
| User Service | None | Self | None | None | None | None | None |
| Product Service | None | None | Self | None | None | None | None |
| Inventory Service | None | None | None | Self | Async Kafka replies | None | None |
| Order Service | None | None | Sync HTTP price lookup | Async Kafka commands | Self | Async Kafka commands | Async Kafka events |
| Payment Service | None | None | None | None | Async Kafka replies | Self | None |
| Notification Service | None | None | None | None | None | None | Self |

Only Order to Product is a synchronous service-to-service data call. Gateway to service is
edge proxying. Payment to the provider is an external call. The Gateway reaches Payment only
for read-only admin diagnostics. The Gateway does not call Notification, and Notification never
calls Order.

## Failure direction

| Directed pair | Style | Failure handling |
|---|---|---|
| Client to API Gateway | Sync HTTP | A Gateway outage means no public API. A downstream outage becomes a safe Problem Details response or 503. The Gateway never writes business data or aggregates a fallback answer. |
| API Gateway to User Service | Sync HTTP | Profile and address routes fail. Orders use their own snapshots and are unaffected. |
| API Gateway to Product Service | Sync HTTP | Catalog and admin product routes fail. Product outage also blocks order acceptance through the Order to Product lookup; the price is never guessed. |
| API Gateway to Inventory Service | Sync HTTP | Advisory availability and admin stock routes fail. The order saga reaches Inventory through Kafka, not through this route. |
| API Gateway to Order Service | Sync HTTP | Customer and admin order routes fail. Writes require an `Idempotency-Key`; there is no alternate writer. |
| API Gateway to Payment Service | Sync HTTP | Read-only payment diagnostics are unavailable. The payment flow is Kafka-driven and continues. |
| Order Service to Product Service | Sync HTTP | Fail closed: 503 and no order is persisted. Only safe reads retry with bounds. Product is not modified. |
| Order Service to Inventory Service | Async Kafka | Order remains in its current pending state until a reply or deadline. A missing or failed reply moves the order toward `CANCELLING`; retries, DLT and alerts apply. Inventory never writes order state. |
| Order Service to Payment Service | Async Kafka | Provider timeout or 5xx leaves the payment `PENDING` for reconciliation. A failed refund keeps the order `CANCELLING`; it is never `CANCELLED` while money remains captured. |
| Inventory Service to Order Service | Async Kafka | A reply stays in Kafka for its retention window while Order is down or behind and is applied idempotently later. Retention, dead-letter and replay rules are owned by Articles 18, 23 and 24. Inventory never waits on Order. |
| Payment Service to Order Service | Async Kafka | A reply stays in Kafka for its retention window while Order is down or behind and is applied idempotently later. Retention, dead-letter and replay rules are owned by Articles 18, 23 and 24. Payment never writes order status. |
| Order Service to Notification Service | Async Kafka | Notification is a leaf. A retry, DLT record or duplicate email never blocks or rolls back an order. |
| Payment Service to payment provider | Sync HTTP | Bounded timeout and a stable idempotency key. An unknown provider outcome remains `PENDING` for reconciliation and is never treated as a decline. |

For the asynchronous paths, the target publishes through an outbox and consumers record processed
messages in an inbox. The delivery claim is at least once with idempotent effects. There is no
exactly-once transaction across MariaDB and Kafka. The outbox, inbox and saga mechanics are built
in Articles 23 and 24.

## External and supporting interactions

| Caller | Callee | Style | Purpose and failure boundary |
|---|---|---|---|
| Customer or API client | Keycloak | OIDC Authorization Code with PKCE | Registration, sign-in and token issue. Authentication failure grants no access. |
| API Gateway and resource servers | Keycloak | Sync HTTP for JWKS | Validate token signature, issuer, audience and expiry. Identity failure fails closed. |
| Payment Service | Payment provider simulator | Sync HTTP | Charge, refund and status calls. The provider is external and never calls the platform in v1. |
| Each service | Its own MariaDB schema | Local JDBC | The only persistent write path for that service. No cross-service tables, queries or foreign keys. |
| Order, Inventory, Payment and Notification | Kafka | Async Kafka | Commands, replies and events. Kafka is transport, not a system of record. |
| Product Service | Redis | Local network call | Rebuildable product cache. A miss or outage falls back to MariaDB. |
| Scheduled jobs | Redis | Local network call | Short-lived coordination locks. Redis is never the truth for stock, payment or idempotency. |
| Services | Vault | Runtime lookup | Database, client and provider secrets. No secret is committed or logged. |
| Services | OpenTelemetry collector | Optional export | Logs, metrics and traces. Observability is optional locally and does not change business state. |

The target does not use a synchronous Order-to-Inventory or Order-to-Payment call. Articles 13
and 16 use those calls as a transitional baseline so the partial-failure gap is visible;
Article 24 removes them and introduces the orchestrated commands and replies. The mechanics
and the comparison with choreography are in Article 24.

## Pairs with no call

- Order to User: none. The order keeps the contact email and shipping address snapshot.
- Product to Inventory, Payment or Notification: none. Product owns the catalog and prices.
- Inventory to Payment, Product or Notification: none. Inventory owns stock and reservations.
- Payment to Inventory, Product or Notification: none. Payment owns payments and refunds.
- Notification to any service: none. It consumes order events and never replies.
- API Gateway to Notification: none. Notification has no public API.
- Service to another service's database: none. A service reads its own schema only.
- Order read endpoints to multiple services: none. Order Service serves its own views from its
  owned data and snapshots.

## Related pages

- [Service boundaries](service-boundaries.md) for ownership, the container diagram and rejected services.
- [Requirement ownership](ownership.md) for the one accountable owner entry per requirement.
- [ADR-0005](../adr/0005-order-saga-orchestration.md) for the orchestration decision.
- [Architecture overview](overview.md) for the summary and links to the detailed views.
