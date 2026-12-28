# Requirements Traceability

Pick a requirement from the [requirements overview](requirements.md) and this page shows its
subject and the articles that build and test it. Functional requirements and business rules also
name the component or components responsible.

The component columns list the services involved in a requirement. The
[requirement ownership map](architecture/ownership.md) names the single accountable owner entry
for each of the 55 requirements and keeps collaborators separate.

The article numbers are a plan. Only Article 01 is released so far, and it contains no code, so no
requirement has been tested yet. Once an article is released, its source manifest records the tests
that ran and their results.

## Functional requirements

| Requirement | Subject | Components involved | Articles |
|---|---|---|---|
| FR-01 | Registration and sign-in | Keycloak, User Service | 11 |
| FR-02 | Own profile and addresses | User Service, Keycloak | 11 |
| FR-03 | Browse and search products | Product Service | 04, 05, 09 |
| FR-04 | Create and update products | Product Service | 05, 09, 11 |
| FR-05 | Load and adjust stock | Inventory Service | 12 |
| FR-06 | Product availability | Inventory Service | 12 |
| FR-07 | Submit an order | Order Service, Product Service | 13 |
| FR-08 | Repeated order requests | Order Service | 13, 17, 24 |
| FR-09 | Reserve all lines or none | Inventory Service, Order Service | 12, 24 |
| FR-10 | Payment after reservation | Order Service, Payment Service | 16, 24 |
| FR-11 | Declined and unknown payments | Payment Service, Order Service | 16, 19, 24 |
| FR-12 | Confirmation or full refund | Order, Payment and Inventory Services | 24 |
| FR-13 | Fulfill an order | Order Service | 18, 23 |
| FR-14 | Own orders and history | Order Service | 13 |
| FR-15 | Notifications | Notification Service | 18, 23 |
| FR-16 | Order report | Order Service | 24 |
| FR-17 | Inspect operational state | All services | 21, 22, 24 |
| FR-18 | Recovery paths | Order, Inventory, Payment and Notification Services | 23, 24, 28 |
| FR-19 | Money, time and identifiers | All services | 03, 08, 13 |
| FR-20 | Error responses | API Gateway and all services with an API | 06, 15 |
| FR-21 | Unresolved captures and refunds | Payment Service, Order Service | 16, 19, 24, 28 |

## Business rules

| Rule | Subject | Components involved | Articles |
|---|---|---|---|
| BR-01 | Only active products | Order Service, Product Service | 13 |
| BR-02 | Price comes from the server | Order Service, Product Service | 13 |
| BR-03 | Valid quantities | Order Service | 13 |
| BR-04 | Number of order lines | Order Service | 13 |
| BR-05 | Reservation in one transaction | Inventory Service | 12 |
| BR-06 | Stock limits | Inventory Service | 12 |
| BR-07 | Repeats have no second effect | Order, Inventory, Payment and Notification Services | 13, 16, 18, 23, 24 |
| BR-08 | Payment amount and state | Order Service, Payment Service | 16, 24 |
| BR-09 | Unknown is not declined | Order Service, Payment Service | 16, 19, 24 |
| BR-10 | Final states | Order Service | 18, 24 |
| BR-11 | Ownership and admin access | API Gateway and all services with an API | 11, 13, 15 |
| BR-12 | No card data | Payment Service | 16, 21 |
| BR-13 | One notification per event | Notification Service | 18, 23 |
| BR-14 | Order total | Order Service | 13 |
| BR-15 | Audited stock adjustments | Inventory Service | 12 |
| BR-16 | No transaction across services | All services | 23, 24 |
| BR-17 | When an order is canceled | Order, Inventory and Payment Services | 24 |
| BR-18 | One reservation, payment and refund | Order, Inventory and Payment Services | 12, 16, 24 |
| BR-19 | Published tags never move | Repository | Every article |
| BR-20 | One cancellation event | Order Service | 24 |

## Non-functional requirements

| Requirement | Subject | Articles |
|---|---|---|
| NFR-01 | Security at the edge and in each service | 11, 13, 15 |
| NFR-02 | No overselling | 12, 24 |
| NFR-03 | Duplicate requests and messages | 13, 16, 18, 23, 24 |
| NFR-04 | Bounded, visible failures | 13, 16, 17, 19 |
| NFR-05 | Data ownership | 08, 09, 11 |
| NFR-06 | Health, logs, metrics and traces | 21, 22, 25 |
| NFR-07 | Reproducible tags | 03, 08, 10, 27 |
| NFR-08 | No secrets in Git or logs | 10, 11, 16, 21, 26 |
| NFR-09 | API contracts and errors | 06, 14, 15 |
| NFR-10 | Working through an outage | 17, 18, 20, 28 |
| NFR-11 | Runbooks and recovery | 23, 24, 28 |
| NFR-12 | CI that fits the current code | 03, 08, 10, 14, 25, 27 |
| NFR-13 | Accurate articles | Every article |
| NFR-14 | Maintained versions | 03, 27 |
