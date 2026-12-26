# Requirements Traceability

**Status:** Planning baseline for v1. No requirement is verified by an application test at
Article 01.  
**Sources:** [Requirements overview](requirements.md), [Architecture overview](architecture/overview.md),
[Milestone ledger](articles/article-milestones.yml)

## 1. How to read the matrix

The matrix connects four things:

1. a business capability and its requirement identifiers;
2. the component that owns the behaviour or data;
3. the article that first implements it; and
4. the article that is expected to provide verification evidence.

Article numbers in the last two columns are planned milestones. A number is not a test result.
The article that delivers the evidence records the command, environment and actual result in
its test evidence and source manifest.

The target sequence is deliberate. Articles 08 and 10 build a synchronous baseline. Article 16
replaces its cross-service writes with the saga and outbox. The "delivered by" column records
the first implementation and the reliability milestone together where the earlier version is
intentionally incomplete.

## 2. Capability to component to evidence

| Capability | Requirements | Owning component(s) | Delivered by | Verification planned in |
|---|---|---|---|---|
| Identity, sign-in and profile | FR-01, FR-02; BR-11; NFR-01, NFR-08 | Keycloak, User Service, Gateway | 07 thin seam; 09 Gateway; 17 hardening | 07, 09, 17, 19 |
| Catalogue, product administration and price | FR-03, FR-04; BR-01, BR-02; NFR-09 | Product Service | 04 domain; 05 REST; 06 persistence; 11 features | 04, 05, 06, 11, 17 |
| Stock, availability and reservations | FR-05, FR-06, FR-09; BR-05, BR-06, BR-15; NFR-02 | Inventory Service | 08; 11 reporting; 16 saga participants | 08, 11, 16, 19 |
| Order acceptance, snapshots and history | FR-07, FR-08, FR-14; BR-02, BR-03, BR-04, BR-07, BR-14; NFR-03 | Order Service, Product Service | 08; 15 resilience; 16 reliable flow | 08, 15, 16, 17, 19 |
| Payment, refunds and unresolved outcomes | FR-10, FR-11, FR-12, FR-21; BR-08, BR-09, BR-12, BR-17, BR-18, BR-20; NFR-04 | Order Service, Payment Service, provider simulator | 10; 13 reconciliation; 15 resilience; 16 saga | 10, 13, 15, 16, 19, 25 |
| Fulfilment and order reporting | FR-13, FR-16; BR-10 | Order Service | 12 fulfilment endpoint; 16 reporting view | 12, 16, 17, 25 |
| Notifications | FR-15; BR-13 | Notification Service | 12 | 12, 16, 19 |
| Operability, recovery and degradation | FR-17, FR-18; NFR-06, NFR-10, NFR-11 | All services; observability profile; operator runbooks | 16 recovery seeds; 20 logging; 21 metrics and traces; 22 to 25 deployment and operations | 16, 19, 20, 21, 22, 23, 25 |
| Data, API contracts and build quality | FR-19, FR-20; BR-16; NFR-05, NFR-07, NFR-09, NFR-12, NFR-13, NFR-14 | All services; Gateway; repository | 03 data model; 04 build; 05 API conventions; 06 migrations; 09 Gateway errors; 18 and 19 test depth; 24 delivery | 03, 04, 05, 06, 18, 19, 24 |
| Repository governance and article accuracy | BR-19; NFR-13, NFR-14 | Repository owner and contributing authors | 01 baseline; 04 first CI; 24 release automation | 01 docs checks; 04 onward CI; 18, 19, 24 |

## 3. Requirement ownership quick map

### 3.1 Functional requirements

| Requirement | Accountable component(s) | Primary article(s) |
|---|---|---|
| FR-01 | Keycloak, Gateway, User Service | 07, 17 |
| FR-02 | User Service, Keycloak | 07, 17 |
| FR-03 | Product Service | 05, 06, 11 |
| FR-04 | Product Service | 05, 06, 07, 17 |
| FR-05 | Inventory Service | 08, 11, 17 |
| FR-06 | Inventory Service | 08 |
| FR-07 | Order Service, Product Service | 08, 17 |
| FR-08 | Order Service | 08, 15, 16 |
| FR-09 | Inventory Service, Order Service | 08, 11, 16, 19 |
| FR-10 | Order Service, Payment Service | 10, 16 |
| FR-11 | Payment Service, Order Service | 10, 13, 15, 16, 19 |
| FR-12 | Order Service, Payment Service, Inventory Service | 16, 19 |
| FR-13 | Order Service | 12, 16, 17 |
| FR-14 | Order Service | 08, 17 |
| FR-15 | Notification Service | 12, 16 |
| FR-16 | Order Service | 16, 17, 25 |
| FR-17 | All services, observability profile, operations | 16, 17, 20, 21, 25 |
| FR-18 | Order, Inventory, Payment, Notification and runbooks | 16, 20, 21, 25 |
| FR-19 | All services and shared conventions | 04, 06, 08, 16 |
| FR-20 | Gateway and all API services | 05, 09, 20 |
| FR-21 | Payment Service, Order Service | 10, 13, 16, 25 |

### 3.2 Business rules

| Rule(s) | Primary safeguard | Owning component(s) |
|---|---|---|
| BR-01, BR-02 | Product active-state rule and order-time price snapshot | Product, Order |
| BR-03, BR-04 | Request validation and line normalisation | Order |
| BR-05, BR-06, BR-15 | Single-transaction reservation; check constraints; audited adjustment | Inventory |
| BR-07, BR-18 | Idempotency keys, state guards, unique natural keys and one row per effect | Order, Inventory, Payment, Notification |
| BR-08, BR-09 | Expected-state guard; unknown outcome is not failure | Order, Payment |
| BR-10 | Order state machine and optimistic locking | Order |
| BR-11, BR-12 | Token role/ownership checks; no card data | Gateway, services, Payment |
| BR-13 | Notification unique key and send semantics | Notification |
| BR-14 | BigDecimal pricing and stored unit price | Order |
| BR-16 | No cross-service transaction; saga, outbox and inbox | Architecture, all services |
| BR-17, BR-20 | Obligation flags and terminal-only `OrderCancelled` | Order, Inventory, Payment |
| BR-19 | Immutable tags and versioned corrections | Repository workflow |

### 3.3 Non-functional requirements

| Requirement | Main verification home |
|---|---|
| NFR-01 | 07, 09, 17, 19 |
| NFR-02 | 08, 11, 16, 19 |
| NFR-03 | 08, 12, 16, 19 |
| NFR-04 | 10, 13, 15, 16, 19 |
| NFR-05 | 03, 06, 07, 08, 19 |
| NFR-06 | 20, 21, 23 |
| NFR-07 | 04, 06, 22, 23, 24 |
| NFR-08 | 07, 17, 20, 23 |
| NFR-09 | 05, 09, 19 |
| NFR-10 | 14, 15, 16, 19, 20, 25 |
| NFR-11 | 16, 20, 21, 25 |
| NFR-12 | 04, 06, 19, 22, 23, 24 |
| NFR-13 | 01, 18, 19, every article handoff |
| NFR-14 | 04, 24, maintenance |

## 4. What Article 01 verifies

Article 01 is documentation only. Its traceability checks are:

- every FR, BR and NFR identifier in [requirements.md](requirements.md) appears in this
  document;
- every requirement names an accountable component and at least one future verification
  article;
- every one of the seven components has an owner and a planned implementation article;
- every milestone in the ledger maps to a distinct tag and branch;
- no document claims that a later requirement is implemented.

The test evidence for these checks is recorded in the Article 01 source manifest. No
application test is reported as passed.

## 5. From a requirement to a release

The chain is kept visible in four artifacts:

1. **Requirement:** a numbered row in [requirements.md](requirements.md).
2. **Decision:** an ADR when a boundary or trade-off needs explanation.
3. **Implementation:** a tagged repository snapshot; the article source manifest records the
   exact tag, commit and code paths.
4. **Evidence:** the test command and actual output in the article's `test-evidence.md`,
   linked to a CI run where one exists.

A changed requirement re-enters this chain. It does not silently rewrite an old tag or an old
article. See [CONTRIBUTING.md](../CONTRIBUTING.md) for the approval and tag rules.

## 6. Related documents

- [Requirements overview](requirements.md)
- [Architecture overview](architecture/overview.md)
- [ADR index](adr/README.md)
- [Article ledger](articles/article-milestones.yml)
- [Article 01 source manifest](articles/01-project-foundation/source-manifest.md)
