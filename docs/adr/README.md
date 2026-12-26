# Architecture Decision Records

This directory records the decisions that shape the Enterprise Order and Fulfilment Management
Platform. An architecture decision record (ADR) explains one decision, its context, the
alternatives considered and the consequences the team accepts.

The series is built in sequence. A decision is recorded when its article needs it, not in
advance as a placeholder. Article 01 records the decision process and the v1 scope boundary.
Article 02 and later milestones add the architecture, data, reliability and deployment
decisions they introduce.

## Status values

| Status | Meaning |
|---|---|
| Proposed | Under discussion. Not binding and may change after review. |
| Accepted | Approved and used for work at the recorded milestone. |
| Superseded | Replaced by a later ADR. The replacement is linked. |
| Deprecated | No longer recommended, with no direct replacement. |
| Rejected | Evaluated and not adopted. |

An accepted decision remains in the history even when it is superseded. Do not rewrite an old
ADR to match a newer design. Link the superseding record and explain the change.

## Ownership and approval

The repository owner approves decisions that change scope, service boundaries, data ownership,
public contracts, security or deployment. The article author drafts the record and links the
evidence. A decision record is not implementation evidence. It states what the project
chooses and what remains to be verified.

## Naming and structure

- File name: `NNNN-short-title.md`, using four digits. The first record is `0001`.
- Title: `# ADR-NNNN: Short decision title`.
- Required sections: status, date, context, decision, consequences, alternatives considered
  and references.
- Use `Proposed` until approval. Record the approval date and the person or role that approved
  the decision.
- Keep one decision per record. A long article can link several ADRs.

Copy [0000-template.md](0000-template.md) when creating a new record.

## Accepted records

| ADR | Decision | Status | Date | Scope |
|---|---|---|---|---|
| [ADR-0001](0001-record-architecture-decisions.md) | Record architecture decisions | Accepted | 2026-12-26 | Decision process |
| [ADR-0002](0002-v1-scope-and-component-boundary.md) | v1 scope and component boundary | Accepted | 2026-12-26 | Business scope and components |

Future architecture decisions, including service boundaries, identity, communication,
persistence and deployment, are added by the articles that own them. They are not accepted
until an ADR file exists here.

## References

- [Requirements overview](../requirements.md)
- [Architecture overview](../architecture/overview.md)
- [Requirements traceability](../traceability.md)
