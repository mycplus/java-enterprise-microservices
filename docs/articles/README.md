# Article Milestones and Source Manifests

This directory records the facts that connect the 25 articles to exact repository states.
There are two related artifacts:

| Artifact | Scope |
|---|---|
| [article-milestones.yml](article-milestones.yml) | The central ledger for all 25 milestones: branch, tag, observed Git facts, article URL, status and corrections |
| `docs/articles/<NN>-<label>/source-manifest.md` | The detailed proof for one milestone: base, tag, commit, PR, Release, clean-checkout result, verification and source paths |

The ledger is a compact index. The source manifest is the reviewer's evidence for one tagged
snapshot. Both are reader-facing repository documents, not private planning notes.

## 1. What is observed and what is planned

`null` means a fact has not been observed or created yet. A planned branch, tag or future
manifest path is a plan, not evidence. Never enter a guessed commit SHA, pull request number,
Release URL, test count or article URL.

At `article-01` only the Article 01 snapshot exists. Later tags in the ledger are planned
names. The ledger does not claim that those tags exist.

## 2. The self-reference rule

A Git commit cannot contain its own SHA. A tag cannot contain the URL of the Release created
from that tag. The project resolves this without moving tags:

1. The article branch contains the code, reader documentation and a source-manifest draft with
   only known facts. Unknown SHA, PR, Release and article fields are `null`.
2. The pull request is reviewed, approved under the single-account model and merged with a
   normal merge commit.
3. The annotated tag is created on that exact merge commit. No commit is added to the tag for
   metadata.
4. Post-merge validation runs and the GitHub Release is created.
5. A small post-tag documentation pull request records the commit SHA, PR URL, Release URL,
   verification dates and article URL in the ledger and source manifest. That commit is not
   part of the tag and changes no application code.

Readers must use the tag for the article's code and the post-tag metadata commit for external
facts. The difference is intentional and is stated in each manifest.

## 3. Ledger fields

The schema is YAML version 1. Each item under `milestones` uses the following fields.

| Field | Meaning |
|---|---|
| `article_id` | Two-digit roadmap identifier, `01` to `25` |
| `title`, `phase`, `priority`, `delivery_milestone`, `effort_days_min`, `effort_days_max` | Roadmap identity and estimate |
| `slug` | Canonical article URL slug |
| `branch` | Short-lived article branch name |
| `tag` | Immutable milestone tag, `article-01` to `article-25` |
| `previous_ref`, `compare_base` | Planned comparison baseline. For Article 01 this is the initial repository commit |
| `commit_sha` | Full merge commit SHA recorded after the tag exists |
| `merge_date` | UTC date and time of the accepted merge |
| `pull_request_number`, `pull_request_url` | Merged article pull request |
| `github_release_url` | Release created from the tag |
| `release_verified_at` | Date the tag, Release and URLs were verified |
| `article_url` | Canonical published MYCPLUS URL, or `null` before publication |
| `changed_modules` | Paths actually changed by the milestone, recorded after verification |
| `planned_modules` | Expected scope from the roadmap; not evidence |
| `lifecycle_status` | Current article status from the series status model |
| `test_status` | `NOT_STARTED`, `IN_PROGRESS`, `PASSED`, `FAILED` or `NOT_APPLICABLE_DOCS` |
| `verification_summary` | Short factual summary of checks actually run; required when verification exists |
| `publication_status` | `NOT_PUBLISHED`, `SCHEDULED`, `PUBLISHED`, `NEEDS_UPDATE` or `ARCHIVED` |
| `prerequisites` | Article IDs that must precede this milestone |
| `source_manifest` | Repository path of the detailed source manifest |
| `corrections` | Versioned correction tags and their links, when any exist |

An entry is updated by a reviewed documentation pull request. A source correction needs a new
versioned tag; it does not rewrite the original entry silently. Record the superseded version
and the correction in `corrections`.

## 4. Source manifest requirements

Every milestone that exists has one manifest at
`docs/articles/<NN>-<label>/source-manifest.md`. Do not create empty manifests for future
milestones.

The manifest contains:

1. article identity, canonical slug, branch, tag, base commit and accepted merge commit;
2. PR, Release, snapshot, comparison, ZIP and article links, or `pending` before they exist;
3. a list of files and modules changed at the tag;
4. the exact build, test and documentation commands run, their environment and actual results;
5. a section-to-source map for the article's examples and figures;
6. the clean-checkout verification result and any limitations;
7. a post-tag metadata note recording what this file's current version includes and which
   fields were recorded after the tag.

The exact commands and outputs for a code milestone belong in its verification section. A
docs-only milestone records build and application tests as **not applicable** and reports only
the checks that were actually run.

## 5. Current entries

| Article | Manifest | State |
|---|---|---|
| 01 | [01-project-foundation/source-manifest.md](01-project-foundation/source-manifest.md) | Tagged at `article-01`; post-tag metadata recorded on `main` |
| 02 to 25 | Not created | Planned; each manifest is created when its article starts |

The [central ledger](article-milestones.yml) is the authoritative index.

## 6. Related documents

- [Requirements traceability](../traceability.md)
- [Contributing guide](../../CONTRIBUTING.md)
- [Repository README](../../README.md)
