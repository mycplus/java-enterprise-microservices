# Article 01: Source Manifest

*Building an Enterprise Java Microservices Application: Project Overview and Requirements*

The [published article](https://www.mycplus.com/software-development/enterprise-java-microservices-project-overview/) links to the tag `article-01-v1.1`.

| Item | Value |
|---|---|
| Tag | [`article-01-v1.1`](https://github.com/mycplus/java-enterprise-microservices/tree/article-01-v1.1), annotated, object `b58511c128cd49fcf78affba6d0c35388180a4e5` |
| Commit | `1769493717ee7b59bbff5ddda231a229608e9a46`, from pull requests [3](https://github.com/mycplus/java-enterprise-microservices/pull/3) and [4](https://github.com/mycplus/java-enterprise-microservices/pull/4) |
| Tree | `8a7b60841ed357660144febfd6e4a229e48236d5` |
| Changes | [Since `article-01`](https://github.com/mycplus/java-enterprise-microservices/compare/article-01...article-01-v1.1) |

The newer tag updates the article numbers to the 28-article plan, shortens the documents and uses US
spelling. The requirement numbers are the same.

## The first tag

`article-01` holds the documents as first released. Its facts and checks are from 26 December 2026. The
copy of this page inside the tag is an earlier draft, because a commit cannot contain its own hash or
Release link.

| Item | Value |
|---|---|
| Tag | [`article-01`](https://github.com/mycplus/java-enterprise-microservices/tree/article-01), annotated, object `28e4c057e224d2372f68c7b33449b62d277c5a1f` |
| Commit | `789c62d0b249f8502faa389b79423f5f485445e2` |
| Tree | `b48df9a5fe98681955b8540c6b21a7a4195c7831` |
| Branch | `article/01-project-foundation`, from `b3db6c8f50bdef37cc7ecf72e6239e65f3d9a4fe` |
| Merged | [Pull request 1](https://github.com/mycplus/java-enterprise-microservices/pull/1), 2026-12-26 13:53:10 UTC |
| Release | [article-01](https://github.com/mycplus/java-enterprise-microservices/releases/tag/article-01), 2026-12-26 13:54:00 UTC |
| Changes | [From the first commit to the tag](https://github.com/mycplus/java-enterprise-microservices/compare/b3db6c8f50bdef37cc7ecf72e6239e65f3d9a4fe...article-01) |
| Download | [article-01.zip](https://github.com/mycplus/java-enterprise-microservices/archive/refs/tags/article-01.zip) |

## Where the article's content comes from

| Subject in the article | File at either tag |
|---|---|
| Scope, actors, order flow and numbered requirements | `docs/requirements.md` |
| Components and planned articles for each requirement | `docs/traceability.md` |
| Data ownership and planned design | `docs/architecture/overview.md` |
| Decisions and the reasons for them | `docs/adr/0001-record-architecture-decisions.md`, `docs/adr/0002-v1-scope-and-component-boundary.md` |

The article's only code example clones this repository and searches for FR-08. Its figure of the order
states follows section 4 of the architecture overview and is not stored here.

## What was checked

There is no application at `article-01`, so there was nothing to build or test. The checks covered the
documentation, on the article branch and again in a fresh clone of the tag:

- All 77 relative links and anchors in the 12 Markdown files worked.
- FR-01 to FR-21, BR-01 to BR-20 and NFR-01 to NFR-14 appeared in both the requirements and the
  traceability file.
- The list of 25 planned articles matched the README, with no repeated number, branch or tag.
- The fresh clone was at the commit above and contained the 16 files of the milestone and `LICENSE`.
- The tag, comparison, ZIP and Release links returned HTTP 200.

The Java, Spring Boot and Spring Cloud versions named in the article had not been built or tested at
that tag. The article numbers in its files belong to the first plan; the
[README](../../../README.md#the-series) has the current list.
