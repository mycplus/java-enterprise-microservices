# Article 02 Source Manifest

**Article:** 02, Microservices Architecture: Service Boundaries, Communication and When to Keep a Monolith  
**Canonical slug:** `microservices-architecture-service-boundaries`  
**Branch:** `article/02-microservices-architecture`  
**Base commit (`main` before this branch):** `1769493717ee7b59bbff5ddda231a229608e9a46`  
**Reader comparison base:** `article-01-v1.1` at the same commit  
**Planned tag:** `article-02`  
**Document state:** Source-manifest draft on the article branch. Post-tag facts are recorded after the tag and Release exist.  
**Prepared:** 2026-12-28

## 1. Snapshot facts

| Fact | Recorded value |
|---|---|
| Repository | `https://github.com/mycplus/java-enterprise-microservices` |
| Default branch | `main` |
| Base `main` SHA | `1769493717ee7b59bbff5ddda231a229608e9a46` |
| Article branch | `article/02-microservices-architecture` |
| Tag | `article-02` (planned) |
| Tagged merge commit | Pending. Recorded after merge. |
| Pull request | Pending. Recorded after merge. |
| GitHub Release | Pending. Recorded after tag verification. |
| Snapshot URL | Pending. Recorded after tag push. |
| ZIP URL | Pending. Recorded after tag push. |
| Canonical article URL | Pending. The article is not published. |
| Verification date | 2026-12-28, before the pull request was opened. Post-tag verification is recorded after merge. |
| Test status | `NOT_APPLICABLE_DOCS` for application build and tests. Documentation checks are recorded in section 4. |

This manifest is part of the tagged snapshot. It cannot contain the SHA of the commit that creates the tag or the Release URL created from the tag. Those facts are added in a post-tag documentation commit, which is deliberately not part of `article-02`.

## 2. Snapshot scope

`article-02` is a documentation-only design milestone. It adds architecture views, decision
records, matrices and this manifest. It contains no Maven wrapper, `pom.xml`, Java source,
database migration, Dockerfile, Compose file, application workflow or dependency.

Files added or changed for this milestone:

| Path | Purpose |
|---|---|
| `docs/adr/0003-service-set-and-boundaries.md` | Proposed decision for the six services, API Gateway and their boundaries |
| `docs/adr/0004-no-discovery-or-config-server.md` | Proposed decision to use platform DNS and configured values instead of a discovery or config server |
| `docs/adr/0005-order-saga-orchestration.md` | Proposed decision that Order Service orchestrates the target order process |
| `docs/adr/README.md` | Index of the three proposed records |
| `docs/architecture/context.md` | Actors, external systems and the platform boundary |
| `docs/architecture/service-boundaries.md` | Monolith decision, target containers, responsibilities and rejected services |
| `docs/architecture/communication.md` | Component call matrix, failure directions, external interactions and absent calls |
| `docs/architecture/ownership.md` | One accountable owner entry for each of the 55 requirements, with owner classes and collaborators |
| `docs/architecture/diagrams/system-context.svg` | System context source |
| `docs/architecture/diagrams/containers-target.svg` | Target container source |
| `docs/architecture/diagrams/README.md` | Diagram purpose, alt text, captions, attributes and render record |
| `docs/architecture/overview.md` | Links to the detailed architecture views |
| `docs/traceability.md` | Clarifies that component columns list participants and links the ownership map |
| `docs/articles/02-microservices-architecture/source-manifest.md` | This file |

No application service, contract, infrastructure directory or dependency is added.

The article's two figures are editorial copies of the SVG sources above. The package also holds
the WordPress HTML blocks, rendered PNG fallbacks and the hero image; no generated WordPress HTML
or image is committed to this repository.

## 3. Article-to-source map

| Article subject | Source at the tag |
|---|---|
| Wrong split and boundary rule | `docs/architecture/service-boundaries.md`; `docs/architecture/communication.md` |
| Monolith or microservices decision | `docs/architecture/service-boundaries.md`; `docs/adr/0003-service-set-and-boundaries.md` |
| Actors and external systems | `docs/architecture/context.md`; `docs/requirements.md` section 3 |
| Target containers and data ownership | `docs/architecture/service-boundaries.md`; `docs/architecture/diagrams/containers-target.svg` |
| One owner entry per requirement | `docs/architecture/ownership.md`; `docs/traceability.md` |
| Synchronous and asynchronous calls | `docs/architecture/communication.md`; `docs/adr/0005-order-saga-orchestration.md` |
| No discovery or config server | `docs/adr/0004-no-discovery-or-config-server.md`; `docs/architecture/communication.md` |
| Order orchestration | `docs/adr/0005-order-saga-orchestration.md`; `docs/architecture/communication.md` |
| Decisions on record | `docs/adr/README.md` and the three new records |

**Code examples:** none. This is a design milestone with no executable code.

## 4. Verification

**Application build:** not applicable, no build exists.  
**Application tests:** not applicable, no code or test framework exists.  
**Documentation checks:** run on 2026-12-28 in the editorial workspace (WSL2 Ubuntu, Linux
5.15.146.1-microsoft-standard-WSL2, Python 3.12.3), before the pull request was opened. The actual
results are recorded here, in the pull request and in Article 02's editorial `evidence.md`.

The checks cover:

1. Ownership coverage for 55 requirements, owner-class counts, service counts and evidence articles.
2. The communication matrix, including the single synchronous service call and the absent target writes.
3. Diagram component counts, edge sets, target labels, scoped styles and accessible metadata.
4. Repository relative links and anchors.
5. No application code, build file, workflow or infrastructure file in the milestone.

Actual results:

- Repository validation passed: 55 requirements with 21 FR, 20 BR and 14 NFR; 55 ownership rows,
  32 service-owned and 23 exception rows; owner classes Service 32, Shared 14, Repository 5,
  Operations 2, External identity 1 and Architecture 1; all 49 communication-matrix cells matched
  the target; seven component labels, 15 container edges and 7 context edges matched, including
  three identity edges and one outbound provider edge; ADR-0003 to ADR-0005 were indexed as
  Proposed; repository relative links and anchors resolved; no build or application-code files
  existed.
- Nine mutation checks on a scratch copy failed validation as expected while the restored baseline
  passed: a removed ownership row, a row with two owner entries, Order Service assigned to the
  repository requirement BR-19, an added target synchronous Order-to-Payment edge, a renamed
  visible Order Service label, a changed Order-to-Product matrix cell, a Keycloak-to-Gateway push
  edge, a grouped JWKS edge missing one of its six members, and a restored inbound provider edge.
  The exact failing messages are in the editorial evidence.
- `rsvg-convert` 2.58.0 rendered the context view at 1200 by 640 and the container view at 1280 by
  800. Both were inspected at desktop size and at 390 pixels wide. Chrome 159.0.8154.113 rendered
  the WordPress HTML blocks at 1280 pixels and in a 390-pixel wide column. The context and
  container blocks use 900-pixel and 1080-pixel scrollable minimum widths; captions stayed within
  the column and the horizontal scroll stayed inside the figure wrapper.
- The Article 02 draft had 0 style-lint mechanical violations and 3 long-sentence warnings, all
  produced by Markdown tables. `ARTICLES/pattern_check.py` was run and its heuristic lines were
  reviewed. The final draft links were probed: 22 unique targets, 15 live links returned HTTP 200,
  7 repository links on the planned tag returned HTTP 404 pending tag creation, and no live link
  failed. The figure HTML and hero records are in the editorial package.

No application build, application test or code-test result is claimed. The article has no code
examples, and the proposed ADRs remain Proposed at this milestone.
