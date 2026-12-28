# Requirement Ownership

The [traceability page](../traceability.md) lists the components involved in each requirement and the articles that will build and test it. This page adds the one accountable owner entry for each requirement. An owner is the component or role responsible for the requirement's outcome and evidence; collaborators take part but do not own the requirement.

**Source:** `docs/requirements.md` sections 5 to 7, `docs/traceability.md`, and the boundary decisions in [service boundaries](service-boundaries.md) and [ADR-0003](../adr/0003-service-set-and-boundaries.md).

## How to read the map

- **Service:** one of the six data-owning business services owns the requirement alone.
- **Shared:** the outcome needs several services or a service plus delivery tooling. The row names one shared owner entry and its collaborators.
- **External identity:** Keycloak owns registration and sign-in; User Service and the API Gateway collaborate.
- **Repository, operations and architecture:** these obligations belong to the repository, runbooks or review process. They are not forced onto a service that cannot enforce them.

A single owner for every requirement sounds tidy. It cannot hold for every row: 23 of the 55 requirements bind more than one service, an external provider, the repository or the operations process. This page gives every requirement one owner entry and keeps those shared and institutional obligations visible.

## Owner classes

| Owner class | Requirements | Count |
|---|---|---:|
| Service | FR-02, FR-03, FR-04, FR-05, FR-06, FR-07, FR-08, FR-09, FR-10, FR-11, FR-12, FR-13, FR-14, FR-15, FR-16, FR-21, BR-01, BR-02, BR-03, BR-04, BR-05, BR-06, BR-08, BR-09, BR-10, BR-12, BR-13, BR-14, BR-15, BR-17, BR-20, NFR-02 | 32 |
| Shared | FR-17, FR-19, FR-20, BR-07, BR-11, BR-18, NFR-01, NFR-03, NFR-04, NFR-05, NFR-06, NFR-08, NFR-09, NFR-10 | 14 |
| Repository | BR-19, NFR-07, NFR-12, NFR-13, NFR-14 | 5 |
| Operations | FR-18, NFR-11 | 2 |
| External identity | FR-01 | 1 |
| Architecture | BR-16 | 1 |

**Total:** 55 requirements; 32 have one service owner; 23 have a shared, external, repository, operations or architecture owner entry. No requirement is missing or appears twice.

## The map

| ID | Subject | Owner entry | Owner class | Collaborators | Evidence articles |
|---|---|---|---|---|---|
| FR-01 | Registration and sign-in | Keycloak | External identity | User Service, API Gateway | 11 |
| FR-02 | Own profile and addresses | User Service | Service | Keycloak, API Gateway | 11 |
| FR-03 | Browse and search products | Product Service | Service | API Gateway, Keycloak | 04, 05, 09 |
| FR-04 | Create and update products | Product Service | Service | API Gateway, Keycloak | 05, 09, 11 |
| FR-05 | Load and adjust stock | Inventory Service | Service | API Gateway, Keycloak, MariaDB | 12 |
| FR-06 | Product availability | Inventory Service | Service | API Gateway, Keycloak, MariaDB | 12 |
| FR-07 | Submit an order | Order Service | Service | Product Service, API Gateway, Keycloak | 13 |
| FR-08 | Repeated order requests | Order Service | Service | API Gateway, Keycloak, MariaDB | 13, 17, 24 |
| FR-09 | Reserve all lines or none | Inventory Service | Service | Order Service, Kafka, MariaDB | 12, 24 |
| FR-10 | Payment after reservation | Order Service | Service | Payment Service, Kafka | 16, 24 |
| FR-11 | Declined and unknown payments | Order Service | Service | Payment Service, Inventory Service, Kafka | 16, 19, 24 |
| FR-12 | Confirmation or full refund | Order Service | Service | Payment Service, Inventory Service, Kafka | 24 |
| FR-13 | Fulfill an order | Order Service | Service | API Gateway, Keycloak, Kafka | 18, 23 |
| FR-14 | Own orders and history | Order Service | Service | API Gateway, Keycloak | 13 |
| FR-15 | Notifications | Notification Service | Service | Order Service, Kafka | 18, 23 |
| FR-16 | Order report | Order Service | Service | API Gateway, Keycloak | 24 |
| FR-17 | Inspect operational state | Shared: Order Service, Inventory Service, Payment Service and Notification Service | Shared | Operations, observability, dead-letter consumers | 21, 22, 24 |
| FR-18 | Recovery paths | Operations and runbooks | Operations | Order Service, Inventory Service, Payment Service, Notification Service | 23, 24, 28 |
| FR-19 | Money, time and identifiers | Shared: User Service, Product Service, Inventory Service, Order Service, Payment Service and Notification Service | Shared | API Gateway, contracts | 03, 08, 13 |
| FR-20 | Error responses | Shared: API Gateway, User Service, Product Service, Inventory Service, Order Service and Payment Service | Shared | Contracts, error catalog, API clients | 06, 15 |
| FR-21 | Unresolved captures and refunds | Order Service | Service | Payment Service, Kafka, operations | 16, 19, 24, 28 |
| BR-01 | Only active products | Order Service | Service | Product Service, API Gateway | 13 |
| BR-02 | Price comes from the server | Order Service | Service | Product Service | 13 |
| BR-03 | Valid quantities | Order Service | Service | API Gateway | 13 |
| BR-04 | Number of order lines | Order Service | Service | API Gateway | 13 |
| BR-05 | Reservation in one transaction | Inventory Service | Service | Order Service, MariaDB | 12 |
| BR-06 | Stock limits | Inventory Service | Service | MariaDB | 12 |
| BR-07 | Repeats have no second effect | Shared: Order Service, Inventory Service, Payment Service and Notification Service | Shared | Kafka, inboxes, database constraints | 13, 16, 18, 23, 24 |
| BR-08 | Payment amount and state | Order Service | Service | Payment Service | 16, 24 |
| BR-09 | Unknown is not declined | Payment Service | Service | Order Service, payment provider simulator | 16, 19, 24 |
| BR-10 | Final states | Order Service | Service | API Gateway, Kafka | 18, 24 |
| BR-11 | Ownership and admin access | Shared: API Gateway, User Service, Product Service, Inventory Service, Order Service and Payment Service | Shared | Keycloak, API resource servers | 11, 13, 15 |
| BR-12 | No card data | Payment Service | Service | Payment provider simulator, all services, logging | 16, 21 |
| BR-13 | One notification per event | Notification Service | Service | Order Service, Kafka | 18, 23 |
| BR-14 | Order total | Order Service | Service | API Gateway | 13 |
| BR-15 | Audited stock adjustments | Inventory Service | Service | API Gateway, MariaDB | 12 |
| BR-16 | No transaction across services | Architecture review | Architecture | All six services | 23, 24 |
| BR-17 | When an order is canceled | Order Service | Service | Inventory Service, Payment Service | 24 |
| BR-18 | One reservation, payment and refund | Shared: Order Service, Inventory Service and Payment Service | Shared | MariaDB constraints, Kafka | 12, 16, 24 |
| BR-19 | Published tags never move | Repository and release process | Repository | Article maintainers | Every article |
| BR-20 | One cancellation event | Order Service | Service | Kafka, outbox | 24 |
| NFR-01 | Security at the edge and in each service | Shared: API Gateway and all six services | Shared | Keycloak, API resource servers | 11, 13, 15 |
| NFR-02 | No overselling | Inventory Service | Service | Order Service, Kafka, MariaDB | 12, 24 |
| NFR-03 | Duplicate requests and messages | Shared: Order Service, Inventory Service, Payment Service and Notification Service | Shared | Kafka, inboxes, database constraints | 13, 16, 18, 23, 24 |
| NFR-04 | Bounded, visible failures | Shared: API Gateway, Order Service and Payment Service | Shared | Product Service, external provider, resilience configuration | 13, 16, 17, 19 |
| NFR-05 | Data ownership | Shared: all six services | Shared | Architecture review, MariaDB | 08, 09, 11 |
| NFR-06 | Health, logs, metrics and traces | Shared: API Gateway and all six services | Shared | Observability stack | 21, 22, 25 |
| NFR-07 | Reproducible tags | Repository and delivery process | Repository | All services, Maven build, Docker | 03, 08, 10, 27 |
| NFR-08 | No secrets in Git or logs | Shared: API Gateway, all six services and delivery tooling | Shared | Vault, CI scanning, logging | 10, 11, 16, 21, 26 |
| NFR-09 | API contracts and errors | Shared: API Gateway, User Service, Product Service, Inventory Service, Order Service and Payment Service | Shared | Contracts, error catalog | 06, 14, 15 |
| NFR-10 | Working through an outage | Shared: Product Service, Order Service, Inventory Service, Payment Service and Notification Service | Shared | Redis, Kafka, operations | 17, 18, 20, 28 |
| NFR-11 | Runbooks and recovery | Operations and runbooks | Operations | Order Service, Inventory Service, Payment Service, Notification Service, observability | 23, 24, 28 |
| NFR-12 | CI that fits the current code | Repository and delivery process | Repository | All components | 03, 08, 10, 14, 25, 27 |
| NFR-13 | Accurate articles | Repository and editorial process | Repository | All components | Every article |
| NFR-14 | Maintained versions | Repository and delivery process | Repository | All components | 03, 27 |

## Checks on this map

- All 55 identifiers from `docs/requirements.md` appear exactly once.
- Every row has one owner entry and one owner class.
- A single-service owner is one of User, Product, Inventory, Order, Payment or Notification. The API Gateway has no single-service requirement; it participates in the shared obligations.
- The 32 service-owned rows break down as Order 18, Inventory 7, Product 2, Payment 2, Notification 2 and User 1.
- The 23 exception rows break down as shared 14, repository 5, operations 2, external identity 1 and architecture 1.
- The evidence articles match `docs/traceability.md`.

The counts above are checked against `docs/requirements.md` and `docs/traceability.md` whenever a requirement or an owner changes.
