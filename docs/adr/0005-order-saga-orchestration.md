# ADR-0005: Order Service orchestrates the order saga

**Status:** Accepted  
**Date:** 2026-12-28  
**Deciders:** Repository owner  
**Related articles:** 02, 13, 16, 17, 23, 24

## Context

Placing an order crosses Order, Inventory and Payment. No database transaction can span those
services, so a failure can leave one service committed while another has not acted. The
platform needs a stated way to coordinate the work and a clear place to see an order that is
still being undone.

Order Service already owns the order aggregate, status, history, request idempotency and the
decision to accept or cancel. Inventory owns stock. Payment owns the provider interaction and
refund records. The target order process can keep those ownership lines while Order coordinates
the steps.

Articles 13 and 16 first build a synchronous chain from Order to Inventory and Payment. That
chain makes partial failure easy to see and is not the final target. Article 24 adds the saga and
removes the synchronous write calls.

## Decision

Order Service is the orchestrator for the order process. It is the only process manager and the
only writer of order status. Inventory Service and Payment Service are participants: they handle
commands, own their data and emit replies. They do not call each other.

In the target, Order sends stock and payment commands through Kafka and receives replies. Order
also sends customer-visible order events to Kafka, which Notification consumes. The target uses
an outbox for reliable publishing and an inbox for idempotent consumption. Delivery is at least
once with idempotent effects; there is no end-to-end exactly-once transaction.

The only synchronous service-to-service data call is Order to Product for the current name, price
and status before an order is accepted. The API Gateway routes synchronous HTTP requests from
clients. Payment calls its external provider synchronously with a bounded timeout and a stable
key. Those are separate from the order coordination pattern.

Do not add a separate orchestrator service. Do not use choreography for the order process.
Do not use XA or two-phase commit across services. A definitive decline and an unknown payment
outcome remain different cases. State names, commands, deadlines and compensation rules belong
to Article 24; this record fixes the owner, the target style and the alternatives.

## Alternatives considered

| Alternative | Why it was not chosen |
|---|---|
| Choreography | Each service would react to events without one owner of the order flow. Compensation and diagnosis would be spread across participants. Article 24 compares the two approaches; this target chooses orchestration. |
| A separate orchestrator service | It would need order state, a store and its own failure handling while Order already owns the outcome. That duplicates ownership. |
| Synchronous Order to Inventory and Payment calls | Articles 13 and 16 use them as a teaching baseline because the failure gap is easy to see. Holding a request open across both writes couples availability and makes compensation harder. They are replaced at Article 24. |
| XA or two-phase commit | It would couple service availability and add a distributed transaction protocol the local learning target does not need. |
| No compensation | A captured payment or held stock could remain after an order is canceled, which violates the scope rules. |

## Consequences

### Positive

- One service owns the order outcome, status history and compensation decisions.
- An order that is waiting or being undone has a visible state.
- Participants keep their own data and can be tested through commands and replies.
- Notification can fail or retry without blocking the order.

### Negative and accepted costs

- Order Service is critical to the order flow and needs its own recovery path.
- Participants must handle duplicate, late and out-of-order messages idempotently.
- Debugging a distributed flow is harder than debugging local calls.
- The target needs Kafka, an outbox and an inbox. Articles 18 and 23 introduce them.
- A saga does not provide ACID isolation and does not roll back other services automatically.
  Compensation is a deliberate business action.

## Follow-up and verification

- Article 13 builds the first order flow and the synchronous Product price lookup.
- Article 16 adds the payment baseline. Articles 13 and 16 use synchronous Inventory and Payment
  calls; Article 24 removes those calls.
- Article 17 adds bounded retries and circuit breakers to calls.
- Article 18 introduces Kafka events; Article 23 adds the outbox; Article 24 implements the
  orchestrated saga, compensation and refunds.
- [The communication matrix](../architecture/communication.md) records each target call and
  failure direction. Its diagram edges and labels must agree with this record.

## References

- [Requirements overview](../requirements.md)
- [Service boundaries](../architecture/service-boundaries.md)
- [Communication matrix](../architecture/communication.md)
- [ADR-0003](0003-service-set-and-boundaries.md)
- Microsoft Azure Architecture Center, [Saga distributed transactions pattern](https://learn.microsoft.com/en-us/azure/architecture/patterns/saga)
