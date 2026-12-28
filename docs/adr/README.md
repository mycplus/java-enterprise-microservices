# Architecture Decision Records

Each record here covers one decision: the problem, the choice, the options that were turned down and
what the choice costs. A record is written when an article needs the decision, so the list grows with
the series.

| Record | Decision | Status |
|---|---|---|
| [ADR-0001](0001-record-architecture-decisions.md) | Record architecture decisions | Accepted, 26 December 2026 |
| [ADR-0002](0002-v1-scope-and-component-boundary.md) | Scope of the first version and its components | Accepted, 26 December 2026 |
| [ADR-0003](0003-service-set-and-boundaries.md) | Service set and boundaries | Proposed, 28 December 2026 |
| [ADR-0004](0004-no-discovery-or-config-server.md) | No discovery or config server | Proposed, 28 December 2026 |
| [ADR-0005](0005-order-saga-orchestration.md) | Order Service orchestrates the order saga | Proposed, 28 December 2026 |

## Adding a record

Copy [the template](0000-template.md) to `NNNN-short-title.md`, using the next number, and add a row to
the table. A new record is `Proposed` until the repository owner accepts or rejects it.

Accepted records are kept as they were written. If a decision changes, add a new record, mark the old
one `Superseded` and link the two. A short dated note is fine when something around the decision
changes, such as article numbers.
