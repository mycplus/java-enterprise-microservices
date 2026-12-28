# Architecture Diagrams

**Status:** Article 02 target diagrams. They describe the design; nothing shown is deployed at this milestone.  
**Palette:** Background `#F4F5F7`, blue `#1A6FD4`, green `#467F40`, ink `#1F2937`, gray `#9CA3AF`, amber `#B8860B`, red `#B03030`.

Both diagrams are hand-built SVG with scoped CSS, unique root ids, a `<title>`, a `<desc>` and an `aria-labelledby` pair. They are copied into the article's `figures/` directory for the WordPress Custom HTML blocks. The article package uses the same caption and alt text as the notes below.

## 1. System context

- **File:** [system-context.svg](system-context.svg)
- **Question answered:** Who uses the platform, and which external systems sit outside its boundary?
- **Placement:** Article section "The platform in context", after the introduction of the actor groups.
- **Alt text:** Context diagram with four actor groups on the left, the order platform in the center, and Keycloak and a simulated payment provider on the right.
- **Caption:** Figure 1. System context. Four actor groups use the platform; Keycloak and the simulated payment provider sit outside the boundary.
- **What to notice:** The platform boundary contains the six business services and the API Gateway. Customer, Administrator, API client and Platform operator use the platform. Keycloak and the payment provider simulator are external. The public REST APIs carry an OAuth 2.0 token; the identity handshake and JWKS validation are detailed on the [communication](../communication.md) page. The platform calls the payment provider once, with no provider-initiated call back into the platform.
- **Accuracy check:** Compared with [context.md](../context.md) and the actor table in [requirements.md](../../requirements.md) section 3. The four actor groups are present once; Keycloak and the payment provider simulator are outside the platform rectangle. There is one outbound platform-to-provider edge and no reverse provider edge. All seven edges carry explicit `data-from`, `data-to` and `data-style` attributes.

## 2. Target containers after Article 24

- **File:** [containers-target.svg](containers-target.svg)
- **Question answered:** Which containers own the work, which stores hold their data and which calls cross a boundary?
- **Placement:** Article section "Inside the platform", after the sentence that introduces the target container view.
- **Alt text:** Container diagram of six services, an API Gateway, Kafka, Keycloak, a payment provider simulator, and supporting infrastructure. Clients sign in through Keycloak; the Gateway and every service fetch JWKS. Order Service calls Product Service synchronously and uses Kafka for Inventory, Payment and Notification; the target is not built yet.
- **Caption:** Figure 2. Target containers after Article 24. The API Gateway routes synchronous HTTP requests to five services. Order Service calls Product Service for prices, coordinates Inventory and Payment through Kafka, and sends events to Notification Service. Clients sign in through Keycloak; the Gateway and every service fetch JWKS to validate tokens. Each service owns its schema.
- **What to notice:** The title and a "Target, not built" label mark the view as a target. Clients sign in to Keycloak; the API Gateway and every service fetch JWKS and validate tokens themselves. The six services are grouped by a dashed boundary for that grouped JWKS edge. The API Gateway routes sync HTTP to User, Product, Inventory, Order and Payment; it does not call Notification. Order Service calls Product Service synchronously for price lookup. Inventory, Payment and Notification connect to Kafka; Notification has no reply path. Payment Service calls the external provider. Each service card names its own schema. One local MariaDB server hosts all six schemas. Footer text marks the Articles 13 and 16 synchronous baseline.
- **Accuracy check:** Compared with [service-boundaries.md](../service-boundaries.md), [communication.md](../communication.md), [ownership.md](../ownership.md), [ADR-0003](../../adr/0003-service-set-and-boundaries.md) and [ADR-0005](../../adr/0005-order-saga-orchestration.md). All seven components appear once. The target has no synchronous Order-to-Inventory or Order-to-Payment edge. Gateway routes, the Order-to-Product lookup, the Kafka participants, the provider call and identity traffic match the communication matrix. No edge leaves Keycloak: clients, the Gateway and the six services fetch from it. The grouped JWKS edge names all six services in `data-members`.

## 3. Data attributes for checks

The visible labels are the interface. The attributes make the diagrams machine-checkable without changing what a reader sees.

- Component nodes carry `data-component="<name>"` with the exact canonical component or service name.
- External nodes carry `data-external` or `data-node` attributes; support nodes use `data-infrastructure`.
- Call edges carry `data-from`, `data-to` and `data-style` attributes. Styles are `Synchronous HTTP`, `Asynchronous Kafka`, `OIDC`, `JWKS`, or `Operations`.
- The grouped JWKS edge lists the six service names in `data-members`. The service boundary carries `data-group="resource-servers"`.
- The context diagram also carries `data-actor` on the four actor groups and `data-node="platform"` on the platform boundary.

The check script lives in the editorial workspace; no generated checker is committed to the source repository. It verifies the component list, styles, target labels, identity edges, the single outbound provider edge and absence of the baseline synchronous writes. The command and its actual output are recorded in Article 02's evidence.

## 4. Render and inspect

```bash
rsvg-convert -w 1280 java-enterprise-microservices/docs/architecture/diagrams/containers-target.svg -o /tmp/containers.png
rsvg-convert -w 1200 java-enterprise-microservices/docs/architecture/diagrams/system-context.svg -o /tmp/context.png
```

Both images were inspected at 1200 pixels wide (1280 for the container view) and at 390 pixels wide on 2026-12-28. The context view has short labels and no overlap. The container view is wide by design. The WordPress-ready HTML blocks preserve the full SVG and place it in a horizontal scroll wrapper with a 900-pixel minimum for the context view and 1080 pixels for the container view. A Chrome 159 preview at desktop width and in a 390-pixel wide column confirmed that the figure scrolls inside its wrapper, the caption stays within the page width and the first screen remains readable. The 390-pixel standalone PNGs show the compressed overview. The labels, target markers and external boundary were checked against the tables before publication.
