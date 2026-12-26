# Requirements Overview

**Status:** Approved v1 requirements baseline, 2026-12-26  
**Milestone:** Article 01, documentation only  
**Decision record:** [ADR-0002](adr/0002-v1-scope-and-component-boundary.md)  
**Traceability:** [Requirements traceability](traceability.md)

## 1. What this project builds

The MYCPLUS Enterprise Order and Fulfilment Management Platform is a fictional enterprise
seller. A customer signs in, manages a profile and addresses, browses a product catalogue and
places an order. Inventory reserves the requested stock. Payment captures the order total
through a simulated external provider. An administrator fulfils a confirmed order.

The project is an API-first teaching system. It does not move real money, does not include a
customer storefront and does not claim production readiness. Every service, test and deployment
resource supports one evolving business flow. The 25 articles describe that same application
instead of separate examples.

This document states what the first release includes, what it excludes and how the
requirements are verified. It describes the target, not the current build. At `article-01`
there is no application code, build or test suite.

## 2. Scope boundary

| Area | Included in v1 | Explicitly excluded from v1 |
|---|---|---|
| Channels | REST APIs through the API Gateway and Swagger UI in local profiles | Customer web or mobile frontend |
| Identity | Keycloak-hosted registration and OIDC sign-in; `CUSTOMER` and `ADMIN` roles | Social login, self-service role administration, custom multi-factor flows |
| Catalogue | Admin product management; public list, detail, search, filter and category tree; price snapshots | Merchandising, personalisation, recommendations, a separate search engine |
| Cart | The client submits order lines in one request | Server-side carts, saved carts, wish lists |
| Pricing | USD only, represented as `DECIMAL(19,2)` and `BigDecimal`; total is the sum of line totals | Tax, shipping charges, promotions, coupons, currency conversion |
| Stock | One logical stock pool per product; all lines of an order are reserved together | Multiple warehouses, transfers, backorders, partial shipments |
| Payments | Simulated external provider; test tokens; one charge and full-order refunds | Real cards, settlement, chargebacks, partial refunds, stored-value wallets |
| Orders | Create, read and track status history; manual admin fulfilment `CONFIRMED -> FULFILLED` | Customer cancellation, returns, exchanges, post-confirmation refunds, editing a placed order, carrier tracking |
| Notifications | Asynchronous simulated email from order events | In-app inbox, real email, SMS or push delivery guarantees |
| Reporting | Admin counts by status and confirmed-order value from Order-owned data | Data warehouse, BI portal, cross-service joins, scheduled exports |
| Deployment | Local Docker Compose and a local kind Kubernetes learning topology | Paid cloud accounts, managed production clusters, multi-region operation |

The full non-goals and their rationale are in ADR-0002. Any change to this boundary requires
owner approval and a superseding decision record before code is changed.

## 3. Actors and permissions

| Actor | Goal | Main permissions |
|---|---|---|
| Customer | Discover products, keep profile and addresses current, place an order and follow it | Read public catalogue and availability; manage own profile and addresses; create and read own orders |
| Administrator | Keep catalogue and stock correct, fulfil orders and inspect operations | Manage products and stock; view and fulfil orders; read reports and payment diagnostics |
| API client | Integrate a client application | OAuth 2.0 client with the applicable user or service token |
| Keycloak | Authenticate users and issue tokens | External identity provider; owns credentials, clients and realm roles |
| Payment provider simulator | Accept, decline, query and refund simulated payments | External provider represented by WireMock; not an application service |
| Platform operator | Deploy, observe and recover the system | Local deployment, Vault, observability tools and runbooks; no routine direct database writes |

Realm roles are `CUSTOMER` and `ADMIN`. A machine client uses a narrowly scoped service token
instead of a human role. The concrete audience and scope rules belong to the security article
and architecture documentation.

## 4. Core business workflow

This is the target order-to-fulfilment flow. It is a requirements view rather than a complete
state machine or event contract.

1. The customer signs in through Keycloak. The access token carries a stable subject and a
   realm role.
2. The customer reads or updates a profile and delivery address in User Service. Keycloak owns
   credentials; User Service owns profile and address data.
3. The customer searches products and selects product identifiers and quantities. Product
   Service owns catalogue and price. Inventory Service owns stock and returns only an advisory
   availability state.
4. The customer sends `POST /api/v1/orders` with an `Idempotency-Key`, order lines, a shipping
   address snapshot, a contact email and a simulated payment method token.
5. Order Service asks Product Service for current names, prices and active status. It rejects
   invalid or inactive products and stores the priced lines. The client never supplies an
   authoritative price.
6. Order Service stores a `PENDING` order, its saga row and an outbox record in one local
   transaction. The response is `201 Created`; completion is asynchronous.
7. Inventory Service reserves every line or none. Success moves the order to
   `AWAITING_PAYMENT`. Insufficient stock cancels the order without a payment attempt.
8. Payment Service captures the exact stored total through the simulated provider. A definite
   success moves the order to `PROCESSING` while stock confirmation is attempted. A definite
   decline cancels the order after the stock hold is released. An unknown outcome stays
   pending and is reconciled instead of being treated as a decline.
9. Inventory confirms the reservation. Success moves the order to `CONFIRMED`. If confirmation
   fails, the order remains `CANCELLING` until the stock release and full refund are settled.
   Only then does it become `CANCELLED`.
10. An administrator marks a `CONFIRMED` order `FULFILLED`. The state change, history and
    `OrderFulfilled` event commit together.
11. Notification Service consumes customer-visible order events and records one delivery per
    message and template. Simulated email runs outside the order path and never rolls an order
    back.
12. Administrators read order summaries from Order Service and payment diagnostics from
    Payment Service. Each read uses its owning service and never joins another service's data.

Articles 08 and 10 build a deliberately synchronous predecessor that exposes partial-failure
gaps. Article 16 replaces it with the reliable saga and outbox while keeping the public
resources compatible.

## 5. Functional requirements

Each requirement has an identifier for use in code, tests and articles. The mapping to
components and verification is in [traceability.md](traceability.md).

| ID | Requirement | Article(s) |
|---|---|---|
| FR-01 | A customer can register and sign in through the configured OIDC provider. | 07, 17 |
| FR-02 | An authenticated customer can read and update their own profile and addresses. Passwords and realm roles are never stored in the application. | 07, 17 |
| FR-03 | Public users can list, page, filter and search active products, browse the category tree and read product detail. | 05, 06, 11 |
| FR-04 | An administrator can create and update products, including SKU, name, price and publication status. | 05, 06, 07, 17 |
| FR-05 | An administrator can load stock and record stock adjustments. Every movement is audited with a reason. | 08, 11, 17 |
| FR-06 | A client can query whether a product is currently available without receiving exact stock quantities. | 08 |
| FR-07 | A customer can submit an order with one or more lines, a contact email and an address snapshot. The server calculates totals from Product Service prices. | 08, 17 |
| FR-08 | Repeating an order request with the same customer and idempotency key returns the original order. The same key with a different body is rejected. | 08, 15, 16 |
| FR-09 | The platform reserves every order line or none. It never oversells under concurrent requests. | 08, 11, 16, 19 |
| FR-10 | Payment is attempted only after a successful reservation and only for the stored total and currency. | 10, 16 |
| FR-11 | A declined payment cancels the order and releases its stock hold. An unknown payment outcome stays unresolved for reconciliation and can lead to a refund if capture later succeeds. | 10, 13, 15, 16, 19 |
| FR-12 | A captured payment followed by successful stock confirmation produces `CONFIRMED` and an auditable history. A captured payment that cannot be confirmed is fully refunded before `CANCELLED`. | 16, 19 |
| FR-13 | An administrator can mark a `CONFIRMED` order `FULFILLED`. Repeated identical calls do not create a second event; invalid transitions are rejected. | 12, 16, 17 |
| FR-14 | A customer can list and read their own orders and status history. Foreign orders are not disclosed. | 08, 17 |
| FR-15 | Each customer-visible order event produces at most one notification record per event or message and template. Failed email attempts are recorded and retried without blocking order state. | 12, 16 |
| FR-16 | Administrators can read order counts by status and confirmed-order value for a date range. | 16, 17, 25 |
| FR-17 | Operators can inspect reservation state, payment and refund state, saga age, outbox backlog and dead-letter records through staff endpoints, logs or metrics. | 16, 17, 20, 21, 25 |
| FR-18 | Stuck or failed sagas, refund failures, outbox backlog and dead letters have a documented recovery path. | 16, 20, 21, 25 |
| FR-19 | Money uses `DECIMAL(19,2)` and `BigDecimal`; API and event amounts are decimal strings. Timestamps are UTC and identifiers are UUIDs. | 04, 06, 08, 16 |
| FR-20 | API failures return a consistent, non-sensitive Problem Details response with a correlation identifier. | 05, 09, 20 |
| FR-21 | A payment captured while an order is cancelling, or a refund that cannot complete, stays visibly unresolved and is never reported as a clean terminal success. | 10, 13, 16, 25 |

## 6. Business rules and invariants

| ID | Rule | Enforced by |
|---|---|---|
| BR-01 | Only an `ACTIVE` product can be ordered. | Order preflight against Product and Product state rules |
| BR-02 | The client cannot set unit price or total. Order stores a name and price snapshot from Product at order time. | Order application and database |
| BR-03 | Every quantity is a positive integer within the configured per-line limit. Duplicate SKUs are merged or rejected before reservation. | Order validation and normalisation |
| BR-04 | An order has at least one line and no more than the configured line limit. | Order validation |
| BR-05 | A reservation holds all requested lines or none. A failed line rolls back the reservation transaction. | Inventory local transaction and constraints |
| BR-06 | At every committed point, `on_hand >= reserved >= 0`. | MariaDB check constraints and conditional updates |
| BR-07 | Repeated order submission and repeated stock or payment commands do not repeat their effect. | Unique natural keys, inbox, state guards and provider keys |
| BR-08 | Payment is requested only in the expected saga state and for exactly the stored amount and currency. | Order state guard and Payment validation |
| BR-09 | A decline or proven failure cannot become confirmed. An unknown or late payment result is not treated as a decline. | Payment and Order state machines; reconciliation |
| BR-10 | A confirmed order can move only to `FULFILLED`. Terminal states do not change. | Order state machine and optimistic locking |
| BR-11 | A customer can read or change only resources owned by their token subject. Admin routes require `ADMIN`. Foreign order identifiers return `404`. | Resource-server authorization and ownership queries |
| BR-12 | The platform never stores or logs raw card numbers or security codes. It accepts only simulated provider tokens. | Request validation, data model and logging policy |
| BR-13 | A customer-visible event produces at most one notification record per event or message and template. Email may be duplicated after a crash between send and record; no delivery guarantee is claimed. | Notification unique key and sender semantics |
| BR-14 | Order total equals the sum of quantity times stored unit price. Currency is USD, with no tax, shipping, discount or rounding surprises. | Pricing calculation and tests |
| BR-15 | Stock adjustments are append-audited and cannot reduce `on_hand` below `reserved`. | Inventory application and movement table |
| BR-16 | No database transaction spans services. Cross-service consistency comes from the saga, outbox, inbox and idempotent messages. | Architecture and review |
| BR-17 | `CANCELLED` is allowed only when no stock hold remains and no captured payment remains unrefunded. | Order obligation flags and compensation commands |
| BR-18 | There is at most one reservation, payment and refund per order. | Unique constraints and state guards |
| BR-19 | Published article tags are immutable. A source correction uses a new versioned tag. | Repository policy in CONTRIBUTING.md |
| BR-20 | Every transition into `CANCELLED` writes `OrderCancelled` once in the same outbox transaction. Entering `CANCELLING` does not send a cancellation notification. | Order saga transaction and outbox |

## 7. Non-functional requirements

These are design requirements for an educational system, not production service-level
agreements. Article 25 defines and measures performance targets on documented hardware.

| ID | Requirement | Acceptance or evidence |
|---|---|---|
| NFR-01 | Security is enforced at the edge and at every resource server. | Tests cover missing, expired, malformed, wrong-audience and wrong-role tokens. A customer cannot use internal routes or read another customer's order. |
| NFR-02 | The system cannot oversell stock. | Concurrent reservation tests with demand above stock keep `on_hand >= reserved >= 0` and create at most one reservation per order. |
| NFR-03 | Duplicate requests and messages do not duplicate business effects. | A repeated order request returns one order. Replayed or re-keyed messages produce one stock effect, payment and notification record. |
| NFR-04 | Failures are bounded and visible. | HTTP clients have connect and read timeouts. Retries are bounded and jittered. Only safe calls are retried. Circuit breakers open and recover. An unknown payment remains `PENDING`. |
| NFR-05 | Data ownership is unambiguous. | Each service owns its schema and credentials. There are no cross-schema queries, foreign keys or shared entities. |
| NFR-06 | Every deployed service is observable. | Health and readiness, structured logs with correlation and trace identifiers, HTTP/JVM/business metrics and a trace across gateway, services and Kafka. |
| NFR-07 | A tagged commit is reproducible. | Maven Wrapper, pinned tool and image versions, Flyway migrations, configuration examples, documented commands and a clean checkout pass. |
| NFR-08 | No secret or sensitive payment data enters version control or logs. | Scanning, review, Vault runtime secrets, redaction tests and synthetic test data. |
| NFR-09 | APIs are contract-first and errors are consistent. | OpenAPI 3.1 contracts precede implementation. Problem Details responses contain no internals. |
| NFR-10 | The system degrades without corrupting state. | Redis loss falls back to MariaDB. Product loss prevents order acceptance instead of guessing a price. Notification loss does not block orders. Consumer failures reach a visible dead-letter topic. |
| NFR-11 | Operational state is inspectable and recoverable. | Runbooks cover dead-letter replay, stuck saga, outbox backlog, payment reconciliation, refund failure and a database restore drill. |
| NFR-12 | CI uses checks appropriate to the current milestone. | Required checks grow with capabilities and no workflow requires absent infrastructure. |
| NFR-13 | Educational assets remain accurate. | Code examples match the article tag. Style lint and editorial review pass. Evidence comes from executed tests. Links are verified before handoff. |
| NFR-14 | The stack has a maintenance path. | Versions are pinned. Dependabot and dependency review are active. Refresh triggers are reviewed when supported lines change. |

## 8. Data ownership and reporting

| Data | Owner | Note |
|---|---|---|
| Login credentials and realm roles | Keycloak | The application never sees passwords. |
| Name, contact details and delivery addresses | User Service | The token subject links identity to the profile. |
| Product names, SKUs, categories and prices | Product Service | The order-time price snapshot is authoritative for an order. |
| Stock, movements and reservations | Inventory Service | No authority over product name or price. |
| Orders, snapshots, status history, saga, outbox and inbox | Order Service | Owns totals, lifecycle and fulfilment state. |
| Payments, refunds and provider references | Payment Service | Simulated tokens only. No card number or security code. |
| Notification records and attempts | Notification Service | Minimum order information; no tokens. |
| Logs, metrics and traces | Observability stack | Redact secrets, tokens and full addresses. |

The admin order summary reports order counts by current status and the value of orders that
reached `CONFIRMED` or later, filtered by order creation date in UTC. It is a read model over
Order Service data, not a financial ledger.

## 9. Verification and change control

The requirement tables define the accepted v1 baseline. Implementation, test evidence and
article mapping are planned in [traceability.md](traceability.md). At `article-01`, build and
application tests are not applicable because no application code exists.

Changes follow three rules:

1. A change to scope, actors, business rules or a non-functional requirement needs owner
   approval before implementation.
2. A change to an accepted architectural decision is recorded in a new or superseding ADR.
3. A requirement is not marked verified until the relevant article contains an executed test
   or a documented non-code check.

## 10. Related documents

- [Architecture overview](architecture/overview.md)
- [Requirements traceability](traceability.md)
- [ADR-0002: v1 scope and component boundary](adr/0002-v1-scope-and-component-boundary.md)
- [Article milestone ledger](articles/article-milestones.yml)
- [Article 01 source manifest](articles/01-project-foundation/source-manifest.md)
- [Repository README](../README.md)
- [Contributing guide](../CONTRIBUTING.md)
