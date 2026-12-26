# Contributing

Thank you for helping improve the MYCPLUS Enterprise Java Microservices series. The repository
is an educational, evolving application. Keep changes focused, evidence-based and consistent
with the approved scope.

Read the [requirements overview](docs/requirements.md), [architecture overview](docs/architecture/overview.md)
and [decision records](docs/adr/README.md) before proposing a change.

## 1. Development environment

The canonical environment is Ubuntu 24.04 under WSL 2 on Windows. Use a Linux shell or WSL 2
for all project commands, including Git, Maven, Docker and Kubernetes. Do not install or use
the project toolchain on the Windows host.

The toolchain grows with the series:

| Milestone | Tooling |
|---|---|
| Article 01 | Git and a text editor |
| Article 04 | JDK 25 and Maven Wrapper 3.10.3 |
| Article 06 | Docker Engine 29 and Docker Compose 5 |
| Article 23 | kubectl, kind 0.33 and Kustomize |

No build command exists at Article 01. Do not add a build system earlier than its article.

## 2. Scope and decision changes

The current v1 scope is recorded in [docs/requirements.md](docs/requirements.md) and
[ADR-0002](docs/adr/0002-v1-scope-and-component-boundary.md). Changing the scope, actors,
service boundaries, data ownership, public contracts, security or deployment model requires
owner approval before implementation.

Record an architectural decision in `docs/adr/` when a change affects one of those areas. Copy
[the ADR template](docs/adr/0000-template.md). Use the next four-digit number. Never rewrite an
accepted decision to match a new design; add a superseding record and link both.

Requirements use stable identifiers. Do not renumber an existing FR, BR or NFR. Add a new
identifier and update [docs/traceability.md](docs/traceability.md) when the owner approves a
change.

## 3. Branch and commit workflow

Create one short-lived branch from the current `main` for each article:

```text
article/01-project-foundation
article/02-microservices-architecture
```

Do not create all 25 branches in advance. Rebase or merge current `main` into your branch when
needed, rerun the checks, and open one pull request. The merge method is a normal merge commit:
do not squash away the milestone history.

Commit messages use `type(scope): description`. Permitted types are:

```text
feat, fix, test, docs, refactor, build, ci, infra, chore
```

Examples:

```text
docs(article-01): define v1 scope and requirements
docs(adr): record the ADR process and scope boundary
test(order-service): cover concurrent reservation attempts
```

A normal GitHub merge commit is the recorded exception to the commit-message convention. It
uses the pull request title.

Do not add AI attribution, generated-by trailers, co-author trailers for tools or signatures
that claim a person authored generated text. Commits use the repository identity
`Muhammad Saqib <mycplus@gmail.com>`.

## 4. Pull requests

Use the [pull request template](.github/pull_request_template.md) and the title format:

```text
Article 01: Building an Enterprise Java Microservices Application: Project Overview and Requirements
```

Every pull request records the article, objective, summary, files, architecture changes,
dependencies, exact test commands and results, documentation changes, known limitations,
related article, acceptance criteria and Git facts.

At a docs-only milestone, write **not applicable** for build and application tests, and list
the documentation checks that actually ran. Never write "tests passed" when no test exists.

The repository has one maintainer account. GitHub does not allow an author to approve their
own pull request. The owner records sign-off in the pull request conversation and merges, or
explicitly delegates the merge. Do not require an approving review count of one under this
single-account model.

## 5. Documentation style

Reader-facing documentation follows the MYCPLUS house style:

- use clear, direct English and active voice;
- define a term on first use;
- prefer concrete examples and tables over general claims;
- do not use em dashes or en dashes in prose or table cells;
- do not start list items with a bold label followed by a colon;
- do not use marketing words or generic conclusions;
- do not invent test results, versions or experience.

The article draft is checked mechanically with the maintained MYCPLUS style linter. Its command
and actual result are recorded in the article package.

## 6. Code, tests and evidence

When code arrives, follow the package and module conventions of the article that introduces
it. Keep one concept per pull request. Tests must cover both success and relevant failure
paths, and the pull request must report the command, environment and actual result.

The required checks grow progressively with the milestones. No workflow should require
infrastructure that the current milestone has not introduced. Test evidence belongs in the
article's `test-evidence.md` and its source manifest; generated reports are not committed.

Never commit secrets, tokens, private keys, real personal data, card numbers or security
codes. Use synthetic data and sanitised `.env.example` files only.

## 7. Tags and Releases

Only the repository owner or an explicit delegate creates tags and Releases. Tags follow
`article-01` through `article-25`, are annotated, and point to the accepted merge commit on
`main`.

Never move, delete or reuse a published article tag. Correct a defect with a new versioned tag
such as `article-05-v1.1` after a reviewed correction pull request. Record the correction in
the milestone ledger and source manifest.

Tags are immutable. Record post-tag facts in a separate documentation pull request; a tagged
tree cannot contain its own commit SHA.

## 8. Reporting issues and getting help

Use the repository issue tracker for a defect, a documentation correction or a proposal that
is inside the approved scope. Describe the requirement or article affected, the observed
behaviour, the expected behaviour and the evidence. Do not include secrets or personal data in
an issue.

## 9. Licence

Contributions are accepted under the repository [MIT License](LICENSE). By submitting a change,
you confirm that you have the right to contribute it under that licence.
