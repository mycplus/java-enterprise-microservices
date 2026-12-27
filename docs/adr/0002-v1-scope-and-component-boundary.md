# ADR-0002: v1 scope and component boundary

**Status:** Accepted  
**Date:** 2026-12-26  
**Deciders:** Repository owner  
**Related articles:** 01, 02, 07 to 16

> **Note, 28 December 2026.** This record uses the article numbers of the first plan. The data model is now Article 08, and the
> components and order saga are built in Articles 03 to 24. The decision is unchanged.
>
> **Spelling, 28 December 2026.** The spelling in this record was changed to US English. The decision and its wording are otherwise unchanged.

## Context

The series needs a realistic business that exercises distributed-system problems without
becoming a product platform. A wider marketplace would add tax, shipping, promotions,
warehouse allocation, returns and customer service. Those features would lengthen every
article and obscure the core lessons about service ownership, reliable messaging and
recovery.

The supplied project brief names seven components: API Gateway, User Service, Product
Service, Inventory Service, Order Service, Payment Service and Notification Service. It also
allows supporting infrastructure when justified. The boundary must be explicit before later
articles bind public contracts to it.

## Decision

The first release implements one API-first platform for a fictional single-warehouse
enterprise seller. A customer signs in, manages a profile and addresses, browses products and
places an order. Inventory reserves the requested stock. Payment captures the exact order total
through a simulated provider. An administrator fulfills a confirmed order.

The seven components are:

| Component | Role |
|---|---|
| API Gateway | Single HTTP entry point, edge token validation, routing and correlation |
| User Service | Profiles, addresses and mapping to the token subject |
| Product Service | Products, categories, prices and publication status |
| Inventory Service | Stock, stock movements and reservations |
| Order Service | Orders, price and address snapshots, lifecycle, saga state and reporting |
| Payment Service | Payments, refunds and provider references |
| Notification Service | Asynchronous notification records and simulated email attempts |

Keycloak is the external OpenID Connect identity provider. The payment provider is external
and is represented by WireMock in local environments. Neither is an eighth business service.
There is no separate fulfillment, cart, search, reporting or notification-delivery service.

The first release uses USD only, one warehouse, manual `CONFIRMED -> FULFILLED` fulfillment,
simulated email, one payment charge and full-order refunds for automatic compensation. It
excludes a customer UI, real card processing, customer cancellation or returns, partial
refunds, carrier tracking, tax, shipping charges, promotions, multiple currencies,
recommendations, a data warehouse and production SLAs.

The target deployment is local Docker Compose plus a local kind Kubernetes learning topology.
Paid cloud infrastructure is out of scope.

## Alternatives considered

| Alternative | Why it was not chosen |
|---|---|
| Add more business services, such as fulfillment and reporting | More deployables add operational work and distract from the service-ownership and saga lessons. Reporting stays a read model over Order data. |
| Include customer cancellation, returns and partial refunds | These add policy, state and accounting cases that need their own careful design. Automatic compensation for a captured payment that cannot be confirmed is enough for the first release. |
| Support multiple currencies, tax and shipping | Money rounding, exchange rates and pricing rules would dominate the requirements. One currency and a stored price snapshot keep the correctness focus on totals and refunds. |
| Treat Keycloak and the payment simulator as ordinary project microservices | Keycloak owns credentials and protocol concerns outside the platform domain. The provider simulator represents an external boundary and should not become a service the project owns. |

## Consequences

### Positive

- Every requirement and later service belongs to one coherent order-to-fulfillment flow.
- The scope still includes the hard cases: partial failure, duplicate delivery, a payment with
  an unknown outcome and a captured payment that must be refunded.
- Non-goals are visible early, which limits scope changes during later articles.

### Negative and accepted costs

- The platform is not a complete storefront. A real deployment would need a UI, real payment
  handling and a policy for returns.
- Single-warehouse stock is simpler than a real allocation problem. The stock invariants remain
  meaningful for the series.
- Manual fulfillment avoids a carrier integration. It still gives an administrator an audited
  terminal transition.

### Follow-up and verification

- Article 02 evaluates service boundaries, communication and the target architecture.
- Article 03 defines the data ownership and invariants behind the component table.
- Articles 07 to 16 implement the components and the order saga. A change to the component
  boundary requires a new or superseding ADR before code changes.

## References

- [Requirements overview](../requirements.md)
- [Requirements traceability](../traceability.md)
- [ADR-0001](0001-record-architecture-decisions.md)
