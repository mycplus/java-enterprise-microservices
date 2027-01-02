# Architecture Overview

This page describes the platform the series is working toward. Most of it is still a plan; the
[README](../../README.md) shows what has been released. Decisions that needed an argument have their
own [decision record](../adr/README.md).

The diagrams, responsibility matrix and communication rules for the first boundary decision are in
[system context](context.md), [service boundaries](service-boundaries.md), [communication](communication.md)
and [requirement ownership](ownership.md).

## 1. The main idea

Six services each own part of the business data, and an API Gateway gives clients one address. An
order needs three of those services to agree: Order, Inventory and Payment. They cannot share a
database transaction, so most of the design deals with what happens when one of them is slow, down or
answers twice.

## 2. Components and the data they own

| Component | Data it owns | What it does |
|---|---|---|
| API Gateway | None | Routes requests, checks tokens at the edge, adds a correlation ID |
| User Service | Profiles and addresses | Links the token subject to a customer |
| Product Service | Products, categories and prices | Publishes the catalog and the current price |
| Inventory Service | Stock, movements and reservations | Reserves, confirms and releases stock |
| Order Service | Orders, snapshots, history, saga state, outbox and inbox | Accepts orders, runs the order process, reports on orders |
| Payment Service | Payments, refunds and provider references | Calls the payment provider |
| Notification Service | Notification records and attempts | Records simulated emails for order events |

A service reads and writes only its own schema. There are no queries or foreign keys across services,
and an API never returns a persistence entity.

The [Product Service adapter boundary](diagrams/jpa-adapter.svg) shows the pattern: the web layer calls
application services through the `CatalogRepository` port, and only the JPA adapter and its entities
know Hibernate.

Two examples show what this means in practice. Order Service copies the product name and price when an
order is placed, so a later price change cannot alter an old order. The admin report counts orders from
Order Service data alone and does not join customer or payment tables.

Other software supports these components without owning business data:

| Software | Used for |
|---|---|
| Keycloak | Sign-in, credentials, clients and roles, in its own database |
| MariaDB | One server with a separate schema and user for each service |
| Kafka | Commands and events between services |
| Redis | A product cache that can be rebuilt, and locks for scheduled jobs |
| Vault | Secrets at run time |
| WireMock | The external payment provider, simulated |
| `grafana/otel-lgtm` | Logs, metrics and traces in one local container |

A new component has to own data of its own and have a reason to be deployed separately. Similar code in
two services is not enough to justify a shared domain library.

## 3. How an order travels

Order Service makes one synchronous call to another service, asking Product Service for the current
name, price and status. If Product Service is down, the order is rejected and the client can retry.
Guessing a price would be worse.

After that, Order Service coordinates Inventory and Payment through Kafka commands and replies. Each
state change and its outgoing message are saved in one local transaction, using an outbox table. A
relay then publishes the messages in order. Kafka can deliver a message more than once, so consumers
record what they have processed in an inbox and ignore repeats.

The payment provider is outside the platform. When a call to it times out, the money may or may not
have been taken. Such a payment stays pending until a later status check settles it.

### The simpler version that comes first

Articles 13 and 16 use direct calls from Order Service to Inventory and Payment. That is easier to
follow, and it shows where partial failures hurt. Article 23 adds the outbox, and Article 24 replaces
the direct calls with the saga. Code checked out at `article-16` therefore still has the gaps that
Article 24 closes.

## 4. Order states

An order can be `PENDING`, `AWAITING_PAYMENT`, `PROCESSING`, `CONFIRMED`, `FULFILLED`, `CANCELLING` or
`CANCELLED`.

`CANCELLING` tells the customer that something is still being undone. The order becomes `CANCELLED`
only when no stock is held and any captured payment has been refunded. If a refund cannot complete, the
order stays in `CANCELLING`, where an operator can see it.

A crash between sending an email and recording it can produce a duplicate email. The project accepts
that and makes no delivery promise.

## 5. APIs and messages

REST resources live under `/api/v1`, and errors use Problem Details with a correlation ID. Kafka
messages carry an ID, type, version, order ID, correlation ID and timestamp. The order ID is the
message key, which keeps the messages of one order in sequence.

Amounts are `DECIMAL(19,2)` in the database, `BigDecimal` in Java and decimal strings in JSON.
Timestamps are UTC and identifiers are UUIDs.

## 6. Security

Users sign in through Keycloak with the Authorization Code flow and PKCE. The two roles are `CUSTOMER`
and `ADMIN`. The gateway checks each token, and every service with an API checks it again along with
the role and the owner of the resource. Headers such as `X-User-Id` are never trusted as proof of identity.

Articles 11 and 12 implement that check in User Service, Product Service and Inventory Service. The browser signs in through the
public PKCE client `mycplus-swagger`; the access token carries the audience `mycplus-api` and the realm
roles. Each service validates the signature against the realm keys, the public issuer, the audience
and the timestamps, then maps `realm_access.roles` to `ROLE_CUSTOMER` and `ROLE_ADMIN`. The public
catalog and inventory availability stay anonymous, admin product and stock routes need `ADMIN`, and the
customer profile and addresses need `CUSTOMER`. A missing or invalid token gets `401`; a valid token without the role gets `403`; a
foreign address gets the same `404` as an unknown one. The full rules are in the
[permission matrix](../security/permission-matrix.md) and the [threat model](../security/threat-model.md).
Bearer tokens do not replace the owner check. The gateway, host names and TLS arrive in Article 15.

Services use client credentials for the calls they make to each other. The Order Service credential can
only look up products. Order reaches Inventory and Payment through Kafka, while customers and
administrators reach their public routes through the gateway with their own tokens. Notification Service
has no API, so it checks no tokens.

Passwords, card numbers, security codes and private keys are never stored, logged or committed. Logs
also leave out tokens and full addresses. The payment token is a made-up value. Accepting real cards
would need a provider's hosted payment page and compliance work that this project does not cover.

## 7. Running it

The Compose stack starts with the database in Article 08, adds Product Service in Article 10, and adds
User Service and Keycloak in Article 11. Article 12 adds Inventory Service and its schema. Later
articles add the other services. A local kind cluster follows, with Kustomize manifests, Gateway API
through NGINX Gateway Fabric, and secrets from Vault. Flyway creates each schema.

Logs, metrics and traces are optional on a laptop. The order flow works without them.

There is one database server and one Kafka broker, so losing either stops the platform. That is fine
for learning and unsuitable for production.

## 8. Where the details are decided

| Subject | Articles |
|---|---|
| Service boundaries and communication | 02: [context](context.md), [boundaries](service-boundaries.md), [communication](communication.md) |
| Data ownership, schemas and ER diagrams | 08: [data ownership](data-ownership.md) |
| Domain types | 03 |
| REST API, contracts and errors | 05, 06 |
| Schemas, migrations and persistence | 08: [data ownership](data-ownership.md); 09: [JPA adapter](diagrams/jpa-adapter.svg) |
| Sign-in, roles and service tokens | 11: [permission matrix](../security/permission-matrix.md), [threat model](../security/threat-model.md); 13; 15 |
| Stock under concurrent orders | 12 |
| Timeouts, retries and circuit breakers | 17 |
| Events, outbox and saga | 18, 23, 24 |
| Caching and locks | 20 |
| Logs, metrics and traces | 21, 22 |
| Containers, Kubernetes and secrets | 10, 25, 26 |

If this page disagrees with an accepted decision record or with released code, trust those and correct
this page.
