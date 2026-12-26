# Article 01 Source Manifest

**Article:** 01, Building an Enterprise Java Microservices Application: Project Overview and Requirements  
**Canonical slug:** `enterprise-java-microservices-project-overview`  
**Branch:** `article/01-project-foundation`  
**Base commit (`main` before this branch):** `b3db6c8f50bdef37cc7ecf72e6239e65f3d9a4fe`  
**Tagged snapshot:** `article-01` (annotated tag)  
**Document state:** Post-tag metadata completed 2026-12-26 on `main`. The tagged tree contains
the earlier source-manifest draft, which cannot contain its own SHA or Release URL. This file
records the observed facts; the post-tag commit is not part of the tag.  
**Prepared:** 2026-12-26

## 1. Snapshot facts

| Fact | Recorded value |
|---|---|
| Repository | `https://github.com/mycplus/java-enterprise-microservices` |
| Default branch | `main` |
| Base `main` SHA | `b3db6c8f50bdef37cc7ecf72e6239e65f3d9a4fe` |
| Article branch | `article/01-project-foundation` |
| Tag | `article-01` (annotated, immutable) |
| Tagged merge commit | `789c62d0b249f8502faa389b79423f5f485445e2` |
| Merge date | 2026-12-26 13:53:10 UTC |
| Pull request | [#1](https://github.com/mycplus/java-enterprise-microservices/pull/1) |
| GitHub Release | [article-01](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-01) |
| Snapshot URL | [tree/article-01](https://github.com/mycplus/java-enterprise-microservices/tree/article-01) |
| Comparison URL | [initial commit...article-01](https://github.com/mycplus/java-enterprise-microservices/compare/b3db6c8f50bdef37cc7ecf72e6239e65f3d9a4fe...article-01); baseline is the initial repository state |
| ZIP URL | [article-01.zip](https://github.com/mycplus/java-enterprise-microservices/archive/refs/tags/article-01.zip) |
| Tagged tree SHA | `b48df9a5fe98681955b8540c6b21a7a4195c7831` |
| Canonical article URL | Pending. The article is not published. |
| Verification date | 2026-12-26 |
| Test status | `NOT_APPLICABLE_DOCS` for application build and tests. Documentation checks are recorded in section 4. |

The annotated tag object `28e4c057e224d2372f68c7b33449b62d277c5a1f` points to merge commit
`789c62d0b249f8502faa389b79423f5f485445e2`, which is reachable from `main`. The tagged tree
cannot contain its own commit SHA or the Release URL created from the tag. Those facts were
added in a post-tag documentation commit, which is deliberately not part of `article-01`.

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
  source-manifest paths are unique. The pre-tag draft in the tagged tree keeps Article 01
  observed Git fields as `null`; the post-tag ledger on `main` records the observed facts.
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

Verified 2026-12-26 from a fresh clone of the public repository:

```text
git clone https://github.com/mycplus/java-enterprise-microservices.git
cd java-enterprise-microservices
git switch --detach article-01
git switch -c my-experiment
```

Actual result: **PASS**. The detached checkout reported HEAD
`789c62d0b249f8502faa389b79423f5f485445e2`; creating `my-experiment` succeeded; the file set
matched the manifest (16 milestone files plus `LICENSE`); the documentation validator passed on
the clone with 12 Markdown files and 77 relative links and anchors. Build and application tests
remain not applicable. The temporary clone was removed after verification.

## 6. Post-tag metadata

Recorded by the post-tag documentation pull request on `main` on 2026-12-26:

- annotated tag `article-01` created on merge commit `789c62d0b249f8502faa389b79423f5f485445e2`;
- pull request [#1](https://github.com/mycplus/java-enterprise-microservices/pull/1) merged at 2026-12-26 13:53:10 UTC;
- GitHub Release published at 2026-12-26 13:54:00 UTC;
- snapshot, comparison, ZIP and Release URLs returned HTTP 200 on 2026-12-26;
- tag object, peeled commit, reachability from `main` and tree equality with the merged article branch verified;
- the Article 01 ledger entry and this manifest updated with the observed facts;
- the canonical article URL remains `null` until publication.

This commit is not part of `article-01`. The tag remains on the original merge commit.

## 7. Limitations

- No application behaviour is implemented or tested at this milestone.
- Site taxonomy and link evidence were checked on 2026-12-26. Recheck before WordPress
  publication.
- The technology pins named in the article are design targets. No project build validates them
  yet; compatibility is tested starting at Article 04.
- The editorial article, figures, hero and independent review are produced from this tag after
  the Release. They are not in the tagged snapshot. The canonical article URL is added after
  publication.
