# Threat Model

What can go wrong around the login, what the code does about it, and what is still open. It covers
Keycloak, Product Service and User Service on a local machine. The route rules are in the
[permission matrix](permission-matrix.md).

## What we protect

- Customer emails and addresses in `user_db`.
- The product catalog, which only administrators may change.
- Access tokens. Whoever holds one can use it until it expires.
- Keycloak itself. Whoever controls it can create any user, role or token.

## Threats

| Threat | What stops it | Still open |
|---|---|---|
| A customer reads or changes another customer's data | No user id in the API. The subject comes from the token, and every address query includes the profile | Each new resource, such as orders, needs the same rule and its own test |
| A customer calls an admin route | `/api/v1/admin/**` needs `ADMIN`; routes without a rule are refused | Any `ADMIN` can change any product, and there is no record of who did |
| A forged or changed token | Signature, issuer, audience and time are checked; only RS256 is accepted | The keys travel over plain HTTP inside Compose |
| A token for another application, or an ID token, is sent | The audience must be `mycplus-api` | Both services share one audience. Article 13 separates service calls |
| Identity headers such as `X-User-Id` are forged | No code reads them | The gateway in Article 15 must not change that |
| A stolen access token | Five-minute lifetime; tokens are never logged | It cannot be withdrawn. A disabled user keeps access until the token expires |
| A stolen authorization code | PKCE, exact redirect addresses, no implicit or password login | Plain HTTP. TLS comes with the gateway in Article 15 |
| Another website sends requests in the user's browser (CSRF) | The API reads the token from the `Authorization` header, which a browser does not add by itself | A future route with a login cookie needs the CSRF check |
| Guessing a password | No registration or password reset; ports open on `127.0.0.1` only | The realm sets no password policy, lockout or second factor |
| Keycloak is down | Protected routes answer 503. The catalog and health stay available | Keys already loaded keep working for a while, so some calls still succeed |
| Secrets in Git or logs | `.env` is ignored; the realm file has placeholders; CI searches the logs for tokens | `.env` is plain text. Vault comes in Article 26 |

## Local only

`start-dev` turns off the protections Keycloak has in production. It uses plain HTTP, keeps its data in a
development database, and the realm accepts requests without TLS. The two demo users and the bootstrap
administrator exist only for this setup. Do not open these ports to a network.

For production, run Keycloak with `start`, TLS, real host names and a database from its
[supported list](https://www.keycloak.org/server/db).

## Rules for later changes

- Every route has its own rule. `anyRequest().denyAll()` stays last.
- The user comes from the token's subject, never from a path, body or header.
- A foreign id and an unknown id give the same answer.
- Tokens, passwords and request bodies are not logged.
