# ADR-0001: Record architecture decisions

**Status:** Accepted  
**Date:** 2026-12-26  
**Deciders:** Repository owner  
**Related articles:** 01

> **Note, 28 December 2026.** Written for the first 25-article plan. In the current plan the series has 28 articles, and the saga
> mentioned as Article 16 is Article 24. The decision is unchanged.

## Context

The project is a 25-article series built around one evolving application. Decisions about
service boundaries, data ownership, communication, security and deployment are made at
different milestones. A reader who joins at Article 16 must be able to see why the code is
shaped this way without reading every earlier article.

Conversation, issue threads and code alone do not preserve the alternatives a team rejected.
Without a durable record, later articles can contradict an earlier choice or repeat the same
debate. The teaching goal also requires an honest distinction between a decision and evidence
that the decision works.

## Decision

Use architecture decision records stored in `docs/adr/`. An ADR captures the context, one
decision, the alternatives considered, the consequences and the evidence available at the
time.

The record belongs to the article that introduces or changes the decision. Article 01 records
the process and the initial scope boundary. Later articles add, and when necessary supersede,
records for their own decisions. An accepted record is binding for the milestone that accepts
it until another accepted ADR replaces it.

The repository owner approves decisions affecting scope, service boundaries, data ownership,
public contracts, security or deployment. The article author drafts the record and links the
requirements and evidence. Passing tests support a decision, but a test does not replace it.

## Alternatives considered

| Alternative | Why it was not chosen |
|---|---|
| Record decisions only in commit messages and pull requests | Commit history is detailed but hard to read as a decision index. Alternatives and consequences are easily lost in review threads. |
| Maintain one large architecture document | The file becomes a moving document that mixes current design with history. A settled decision is difficult to identify and easy to rewrite. |
| Defer all records until the architecture is final | The series is built incrementally. Late records would rationalise choices after the code has already fixed them and would not help readers of earlier milestones. |

## Consequences

### Positive

- Each major choice has one short, linkable explanation with its trade-offs.
- Later articles can cite a stable decision instead of repeating the rationale.
- Readers can distinguish a design choice from a measured or tested result.

### Negative and accepted costs

- An ADR adds writing and review work at the milestone where a decision is made.
- A record can be wrong. It is corrected by a superseding ADR, not by silently editing the
  original decision.
- The collection can feel heavy if it records trivial implementation details. Only decisions
  that affect boundaries, contracts, security, data or long-term maintenance belong here.

### Follow-up and verification

- Each new ADR is reviewed with the article pull request that introduces it.
- The index in [README.md](README.md) is updated when a record is accepted or superseded.
- A decision that depends on unverified technology stays marked as a target until its article
  records the evidence.

## References

- [ADR index](README.md)
- [v1 scope and component boundary](0002-v1-scope-and-component-boundary.md)
- [Requirements overview](../requirements.md)
