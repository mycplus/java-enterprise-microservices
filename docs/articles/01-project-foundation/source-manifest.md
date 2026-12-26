# Article 01 Source Manifest

**Article:** 01, Building an Enterprise Java Microservices Application: Project Overview and Requirements  
**Canonical slug:** `enterprise-java-microservices-project-overview`  
**Branch:** `article/01-project-foundation`  
**Base commit (`main` before this branch):** `b3db6c8f50bdef37cc7ecf72e6239e65f3d9a4fe`  
**Planned tag:** `article-01`  
**Document state:** Source-manifest draft on the article branch. Post-tag facts are recorded
after the tag and Release exist.  
**Prepared:** 2026-12-26

## 1. Snapshot facts

| Fact | Recorded value |
|---|---|
| Repository | `https://github.com/mycplus/java-enterprise-microservices` |
| Default branch | `main` |
| Base `main` SHA | `b3db6c8f50bdef37cc7ecf72e6239e65f3d9a4fe` |
| Article branch | `article/01-project-foundation` |
| Tag | `article-01` (planned) |
| Tagged merge commit | Pending. Recorded after merge. |
| Pull request | Pending. Recorded after merge. |
| GitHub Release | Pending. Recorded after tag verification. |
| Snapshot URL | Pending. Recorded after tag push. |
| Comparison URL | Pending. Baseline is the initial commit `b3db6c8f50bdef37cc7ecf72e6239e65f3d9a4fe`, labelled as the initial repository state. |
| ZIP URL | Pending. Recorded after tag push. |
| Canonical article URL | Pending. The article is not published. |
| Verification date | Pending. |
| Test status | `NOT_APPLICABLE_DOCS` for application build and tests. Documentation checks are recorded in section 4. |

This manifest is part of the tagged snapshot. It cannot contain the SHA of the commit that
creates the tag or the Release URL created from the tag. Those facts are added in a post-tag
documentation commit, which is deliberately not part of `article-01`.

## 2. Snapshot scope

`article-01` is a documentation-only milestone. It contains no Maven wrapper, `pom.xml`, Java
source, database migration, Dockerfile, Compose file, application workflow or dependency.

Files changed for this milestone:

| Path | Purpose |
|---|---|
| `README.md` | Project and series entry point, seven components, roadmap and navigation |
| `CONTRIBUTING.md` | Scope, ADR, branch, commit, PR, documentation and evidence rules |
| `.gitattributes` | LF normalisation and binary/Windows exception rules |
| `.editorconfig` | Shared text, Java, Markdown, YAML and SQL editor rules |
| `.gitignore` | Build output, environment, IDE, secret and local data ignore rules |
| `.github/pull_request_template.md` | Required article PR fields and owner sign-off record |
| `docs/requirements.md` | Actors, scope, workflow, FR, BR and NFR baseline |
| `docs/traceability.md` | Capability, requirement, owner, article and verification mapping |
| `docs/architecture/overview.md` | Target direction, ownership, communication and current-state boundary |
| `docs/adr/README.md` | ADR status model, ownership, naming and accepted index |
| `docs/adr/0000-template.md` | ADR template |
| `docs/adr/0001-record-architecture-decisions.md` | Decision process record |
| `docs/adr/0002-v1-scope-and-component-boundary.md` | Accepted v1 scope and component boundary |
| `docs/articles/README.md` | Ledger and source-manifest conventions, including the self-reference rule |
| `docs/articles/article-milestones.yml` | Initial central ledger for all 25 milestones |
| `docs/articles/01-project-foundation/source-manifest.md` | This file |

No application service, contract, infrastructure directory or dependency is added.

## 3. Article-to-source map

| Article section or claim | Source at the tag |
|---|---|
| Scope boundary and non-goals | `docs/requirements.md` sections 1 and 2; `docs/adr/0002-v1-scope-and-component-boundary.md` |
| Actors and permissions | `docs/requirements.md` section 3; `docs/architecture/overview.md` section 6 |
| Order-to-fulfilment workflow | `docs/requirements.md` section 4; target only |
| Numbered requirements | `docs/requirements.md` sections 5 to 7 |
| Component ownership and traceability | `docs/traceability.md` sections 2 and 3; `docs/architecture/overview.md` sections 2 and 3 |
| Decision records | `docs/adr/README.md`, `docs/adr/0001-record-architecture-decisions.md`, `docs/adr/0002-v1-scope-and-component-boundary.md` |
| Tag, ledger and metadata rule | `docs/articles/README.md`; `docs/articles/article-milestones.yml` entry `01`; this manifest |
| "Docs only, no code yet" | This manifest, `README.md`, `CONTRIBUTING.md`; repository file inventory |
| Figure 1 and Figure 2 | Editorial workspace figures derived from `docs/traceability.md` and `docs/requirements.md`; not application diagrams and not repository source files |

**Code examples:** none. There are no executable snippets at this milestone.

## 4. Verification

**Application build:** not applicable, no build exists.  
**Application tests:** not applicable, no code or test framework exists.  
**Documentation checks:** run before the branch is merged; actual results are recorded here and
in the editorial `test-evidence.md`.

Checks:

1. Parse the milestone ledger and confirm 25 unique article IDs, titles, branches, tags and
   source-manifest paths.
2. Confirm the Article 01 entry matches the roadmap row for title, slug, branch, tag and
   source manifest, and that observed Git fields are `null` before the tag.
3. Confirm every FR, BR and NFR identifier from `docs/requirements.md` appears in
   `docs/traceability.md`.
4. Check relative links and anchors in all reader-facing Markdown files.
5. Confirm required files exist and that no Maven, Java, Docker, Compose or workflow file exists.
6. Run the maintained MYCPLUS style linter against the final article draft and save the actual
   output in the editorial package.

Actual results on the article branch (2026-12-26):

- Ledger parse and uniqueness: **PASS**. 25 milestones; article IDs, branches, tags and
  source-manifest paths are unique; Article 01 observed Git fields are `null` before the tag.
- Requirement coverage: **PASS**. FR-01 to FR-21, BR-01 to BR-20 and NFR-01 to NFR-14 all
  appear in both `docs/requirements.md` and `docs/traceability.md`.
- Relative links and anchors: **PASS**. 77 relative links and anchors checked, 0 broken.
- README roadmap: **PASS**. All 25 canonical titles appear in order in the series table.
- File inventory and docs-only boundary: **PASS**. 12 Markdown files; no `pom.xml`, Maven
  Wrapper, Java source, Dockerfile, Compose file or workflow exists.
- Markdown punctuation: **PASS**. No em dashes or en dashes in repository Markdown.
- Source-manifest file list: **PASS**. All listed files exist and are listed.
- Article draft style lint: **Not applicable at this tag**. The article is written after the
  tag; its actual lint output is recorded in the editorial package and handoff.

## 5. Clean-checkout verification

Pending. After the tag is pushed:

```text
git clone https://github.com/mycplus/java-enterprise-microservices.git
cd java-enterprise-microservices
git switch --detach article-01
git switch -c my-experiment
```

Expected result: clone succeeds, detached tag checkout succeeds, a new local branch succeeds,
the file set matches this manifest and all relative documentation links resolve. Build and
application tests remain not applicable.

## 6. Post-tag metadata

This section is completed by the post-tag documentation pull request. It records the observed
commit SHA, PR number and URL, tag verification, Release URL, snapshot, comparison and ZIP
probes, canonical article URL when available and the final documentation-check results. That
commit is not part of `article-01`.

## 7. Limitations

- No application behaviour is implemented or tested at this milestone.
- Site taxonomy and link evidence were checked on 2026-12-26. Recheck before WordPress
  publication.
- The technology pins named in the article are design targets. No project build validates them
  yet; compatibility is tested starting at Article 04.
