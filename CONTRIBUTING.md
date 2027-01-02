# Contributing

Found a mistake, or something that does not work as described? Open an issue. Name the article or
requirement, say what you expected and what happened, and leave out passwords and personal data.

For a larger change, open an issue before writing code. The series follows a planned order, and the
[requirements](docs/requirements.md) limit what the first version includes.

## Setting up

The project is developed on Ubuntu 24.04, running under WSL 2 on Windows. Run the project commands in a
Linux shell.

| From article | You need |
|---|---|
| 01 | Git and a text editor |
| 03 | JDK 25; Maven comes with the wrapper |
| 08 | Docker Engine 29 with Docker Compose 5 |
| 11 | Docker with about 3 GB free for Keycloak, MariaDB and both services; the Keycloak image is pulled automatically |
| 12 | Docker with about 3.5 GB free for Keycloak, MariaDB and three services; the Keycloak image is pulled automatically |
| 25 | kubectl and kind 0.33 |

## Making a change

Branch from the latest `main` and keep the branch to one subject. An article branch is named after its
article, such as `article/02-microservices-architecture`. A correction branch looks like
`correction/article-05-paging`.

Commit messages use the form `type(scope): description`:

```text
docs(adr): explain why stock is reserved before payment
test(inventory-service): cover two orders for the last item
```

The types are `feat`, `fix`, `test`, `docs`, `refactor`, `build`, `ci`, `infra` and `chore`. If the
reason for a change is not obvious, explain it in the message body in a sentence or two.

In the pull request, say what changed, why, and how you checked it. Paste the commands you ran and what
they returned. If you could not test something, say so. Pull requests are merged with a normal merge
commit.

## Code and tests

Follow the package layout already used by the service you are changing. Test the failure as well as the
success, because most of this series is about what happens when something goes wrong.

The [testing conventions](docs/testing/README.md) help you choose the kind of test.
From Article 08 onward, run `./mvnw -B -ntp verify` with Docker available: the MariaDB migration and
constraint tests use Testcontainers. From Article 11 it also starts one Keycloak container for the real
sign-in test. Article 12 adds three MariaDB containers for the inventory schema, the stock race demos and
the locking comparison. The smaller `./mvnw test` command skips those container tests.

Use made-up data. Never commit passwords, tokens, private keys, card numbers or real personal data. An
`.env.example` file may show the names of settings, without real values.

A service, tool or folder is added in the article that needs it, so please do not add one early.

## Design decisions

The repository owner approves changes to the scope, service boundaries, data ownership, public APIs,
security and deployment. Record such a decision in `docs/adr/`, starting from the
[template](docs/adr/0000-template.md). If it replaces an accepted record, write a new one and link the
two.

Requirement numbers never change. A new requirement gets a new number and a row in the
[traceability page](docs/traceability.md).

## Writing

Write the way you would explain the change to a colleague. This applies to documentation, commit
messages, pull requests and release notes.

- Use short, direct sentences and explain a term the first time it appears.
- Choose headings that fit the subject. Two documents do not need the same set of sections.
- Say each thing in one place and link to it from elsewhere.
- Leave out sales language, summaries that repeat the page, and dashes used as punctuation.
- Give exact versions, commands and results, and only the ones you have seen yourself.

## Tags and releases

The repository owner merges an article, tags the merge commit and publishes a GitHub Release. Tags run
from `article-01` to `article-28` and never move. If a released article needs a code fix, the fix gets a
new tag such as `article-05-v1.1`, and the old tag stays.

A tag cannot contain its own commit hash or Release link. Those are added to `main` afterwards, in the
[release records](docs/articles/article-milestones.yml) and in the article's source manifest under
`docs/articles/`. An empty field, written as `null`, means the fact does not exist yet. Please do not
fill one in with a guess.

## License

Contributions are accepted under the [MIT License](LICENSE). By sending a change, you confirm that you
have the right to share it under that license.
