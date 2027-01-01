# Threat Model: Keycloak and the Resource Servers

This threat model covers the identity and authorization path in Article 11 of the series: Keycloak 26.8.4,
the public client `mycplus-swagger`, Product Service and User Service. It names the control in the current
code and the later article that closes a remaining gap. The allowed callers and exact status outcomes are in
the [Permission Matrix](permission-matrix.md); schema ownership is in
[Data Ownership and Schemas](../architecture/data-ownership.md). The system is still local and direct:
there is no Gateway, no service client and no TLS. Production needs TLS and proper host names.

## Assets and trust boundaries

- The Keycloak realm: the `CUSTOMER` and `ADMIN` roles, the two demo users, the `mycplus-swagger` client and
  the realm signing keys. Control of these is control of every role decision.
- Access tokens and authorization codes. A bearer access token is a replayable credential until it expires.
- `user_db`: the caller's email, addresses and default-address pointer. These are personal data.
- `product_db`: catalog content and publication state. Administrators change it through
  `/api/v1/admin/**`.
- Local credentials: demo passwords, the Keycloak bootstrap administrator and database passwords, held in
  the ignored `.env` file.

The browser talks to Keycloak at the public HTTP address and to each service on its loopback port. In
Compose, services fetch realm keys from the internal address; a local Maven run uses the public loopback
address. Each service talks only to its own MariaDB schema and user; Keycloak owns `keycloak_db`; no
application service reads it. There is no gateway and no `/internal/**` route yet.

## Controls that apply throughout

- Both services are stateless resource servers: no cookie login, no form login, HTTP Basic or logout, and
  no login flow creates an HTTP session. The CSRF matcher requires a token only for unsafe requests that
  carry a `JSESSIONID` cookie, and Spring Security exempts requests that carry a bearer token from CSRF.
  A cookie-bearing unsafe request that fails CSRF can make the default session-backed token repository
  create a session before it is rejected; the bearer API path does not. Bearer tokens are sent explicitly
  in the `Authorization` header, so another site cannot attach them. A missing, malformed, expired or
  unverifiable token is rejected before authorization.
- Authorization is deny by default. Health is open, Swagger and OpenAPI are enabled only in the `local`
  profile, public catalog reads are GET only, and every unmatched path is denied.
- Authorization uses only `realm_access.roles` (only `CUSTOMER` and `ADMIN` are mapped), the exact public
  issuer, audience `mycplus-api`, RS256 signatures from the realm JWK set, timestamps with 60 seconds of skew
  and, for User Service, a nonblank subject. User identity comes only from `sub`.
- 401 and 403 use Problem Details with `type`, `title`, `status`, `detail`, `instance`, `code` and
  `correlationId`. A 401 carries `WWW-Authenticate: Bearer realm="mycplus"`, with
  `error="invalid_token"` when a rejected bearer token was supplied. A 403 has no challenge. Neither body
  contains a token, claim or exception text.
- An unsafe request carrying a `JSESSIONID` cookie without a bearer token is rejected by the CSRF filter
  with 403 `ACCESS_DENIED` before authorization. No login flow creates such a session; a cookie-only
  unsafe request can make the CSRF filter create a session to hold its token before rejecting it. An API
  call carrying a bearer token is exempt from CSRF. A cookie-free unsafe request without a token still
  reaches the resource-server entry point and gets 401, so the documented missing-token behavior is
  unchanged.
- The `mycplus` realm has a public `mycplus-swagger` client with Authorization Code and PKCE S256, exact
  redirect URIs and web origins, no implicit flow, no direct access grants, no service account and no client
  secret. The audience mapper adds `mycplus-api` to access tokens only. Registration and password reset are
  disabled; the realm ships two demo users; the bootstrap administrator is separate and environment-only.

## Trust assumptions

The controls hold only while these assumptions hold:

- Keycloak 26.8.4 is the only issuer. Its signing keys, admin account and realm state are not compromised.
- The realm in effect is the checked-in `mycplus` realm plus environment-supplied passwords. Changes made
  later through the Keycloak admin console are trusted administrative actions.
- `localhost:8180` and `keycloak:8080` resolve to the intended processes, and the loopback ports and Compose
  network are a trusted local boundary.
- `.env`, the host, the browser and Swagger UI are not compromised. Anyone with local host or browser access
  can read local secrets or tokens.
- MariaDB applies the schema grants: `user_app` only on `user_db`, `keycloak_app` only on `keycloak_db` and
  `product_app` only on `product_db`. No broader grant exists.
- Service and Keycloak clocks stay within the 60-second skew. The realm keeps RS256 signing, the
  `mycplus-api` audience mapper on access tokens and the default 5-minute access token lifetime.
- Spring Security and Nimbus JOSE perform the token validation as documented; no custom parser replaces
  them.

## Request path and control points

1. The client sends `Authorization: Bearer <access token>`. A missing header is accepted only on public
   routes. Any supplied token goes through the bearer filter before authorization.
2. The decoder accepts RS256 only and verifies the signature with the JWK set, then the issuer, the audience,
   the timestamps and, at User Service, the subject. A failure returns 401 before authorization.
3. The authentication converter maps only `CUSTOMER` and `ADMIN` from `realm_access.roles` to `ROLE_*`.
   Missing or malformed values leave no authorities.
4. Authorization applies the route rules: health and local documentation are open; public catalog reads are
   GET only; admin paths require ADMIN; `/me` paths require CUSTOMER; every other path is denied.
5. At User Service, the controller reads `sub` from the validated JWT. No path or body supplies a user id.
   The application loads the profile by `keycloak_subject` and each address by the caller's profile id plus
   the address id.
6. A missing profile or a foreign or unknown address becomes a 404 problem. A default-address change happens
   only after the address was found for the caller.
7. The response is either the resource or a Problem Details error. Security errors never echo the token, its
   claims or exception text; a 401 carries the bearer challenge.

## Identity and token threats

| Threat | Control in Article 11 | Residual risk and later closure |
|---|---|---|
| Spoofed or forged identity headers. A caller sends `X-User-Id`, `X-Roles`, `X-Ext-Auth-Request-*` or similar headers, or a proxy forwards an unverified identity header. | No route, controller or role rule reads identity or authority from a request header. The subject comes from the validated JWT `sub`; roles come only from `realm_access.roles`. Changing these headers does not change a result. There is no gateway in this stage, so no header is treated as an edge assertion. | The services must never start trusting forwarding headers after the Gateway arrives. Article 15 adds the Gateway, which strips untrusted headers and relays the token; each service still validates the token itself. Article 13 gives service-to-service calls their own tokens. |
| Forged or altered token, `alg:none`, algorithm confusion, or a token signed with a different key. | The decoder is pinned to RS256 and verifies the signature with a key from the configured JWK set before claims are used. `alg:none`, another algorithm and a signature from a different key are rejected with 401. Token parsing and signature or key-retrieval failures are mapped to an invalid bearer token, not a 500. The token is never logged. | The JWK endpoint and Keycloak's signing keys are trust anchors. Locally the JWK set is fetched over HTTP inside the Compose network. Article 15 adds TLS and a proper edge and host layout; production must fetch keys over a trusted TLS endpoint and protect Keycloak's signing keys. RS256 is pinned, so a realm signing change needs a matching service change. Key management or HSM use is out of scope. |
| Wrong or missing issuer or audience, or an ID token presented as an access token. | The issuer must equal `http://localhost:8180/realms/mycplus` and `aud` must contain `mycplus-api`. ID tokens do not get that audience, so they are not API credentials. A token minted through an internal hostname has the wrong issuer and is rejected. Both services set the issuer and JWK-set addresses explicitly. | All user access tokens share the single `mycplus-api` audience, so audience does not separate Product from User or administrator from customer. Realm roles and ownership do. Fine-grained user scopes are not enforced; Swagger requests only `openid` and `profile`, and services ignore `scope` and `scp`. Article 13 adds per-target service audiences and scopes for internal calls. The Gateway in Article 15 does not replace the checks in each service. |
| Token theft or replay, and stale authorization after a role or user change. | Access tokens are short-lived: the realm does not override Keycloak's default 5-minute lifespan, and the decoder allows 60 seconds of clock skew. The API accepts bearer tokens in the `Authorization` header. Error bodies and security logs omit tokens and claims. Roles are read from each validated token, so a role change appears only in a newly issued token. Services do not call introspection or a revocation endpoint. | Anyone who obtains a valid access token can replay it until it expires, plus the skew. There is no instant revocation, token introspection, sender-constrained token such as DPoP or mTLS, or refresh-token handling in the API. A disabled user or removed role remains effective in an already issued token until expiry. Local HTTP makes theft easier if traffic leaves loopback. TLS arrives in Article 15; MFA and production token and session policy are out of scope. Short lifetime is the main limiting control. |
| Authorization code interception or redirect abuse against the public client. | `mycplus-swagger` is public and uses Authorization Code with PKCE S256. Redirect URIs and web origins are exact `localhost` values with no wildcard. Implicit flow, direct access grants and service accounts are disabled. The client has no secret to leak. Self-registration and password reset are disabled. | The code and verifier still cross the browser and Swagger UI. Local HTTP does not protect them from a local on-path attacker. Production needs TLS and deliberately configured redirect and client settings (Article 15); Swagger is a local demonstration, not a production customer UI. Social login, MFA and registration are out of scope. |
| Credential guessing or reuse of demo passwords against the Keycloak login. | Authentication happens only at Keycloak through Authorization Code and PKCE; direct access grants are disabled, so `mycplus-swagger` is not a password-grant client. The `mycplus` realm has only two demo users, their passwords come from `.env`, and registration and password reset are disabled. The stack is loopback-only for local development. | The realm file sets no password policy or MFA requirement, and the project configures no login attempt limit. Demo accounts and the bootstrap admin are not production identities. Production password policy, lockout, MFA and identity lifecycle are out of scope; Vault in Article 26 addresses secret storage, not login policy. |
| JWKS outage or an unreachable Keycloak. | The decoders are built from the explicit JWK-set URL, so services start without calling Keycloak discovery. When Keycloak cannot supply an uncached signing key, the token is rejected with 401 `UNAUTHENTICATED` and `error="invalid_token"`, not with a 500 and not with access. The public catalog without a token and health stay available. The decoder logs a generic warning when the key source fails. | During an outage, requests that need an uncached key fail closed. This is an availability risk, not an authorization bypass. Keys already in the decoder cache follow Spring Security's JWK cache behavior and do not widen authorization. High availability, monitoring and probes arrive with Articles 21, 22 and 25. The Gateway adds safe error mapping in Article 15. |
| Stale or invalid bearer token on a public route. | The bearer filter validates any supplied token before authorization. An expired or invalid token on public catalog, health or local documentation returns 401 with `error="invalid_token"`; a request with no bearer token remains anonymous and allowed. A valid token is also allowed. | No access bypass. A client that keeps a stale token gets 401 instead of anonymous data and must omit the header for public reads. This behavior is intentional and documented in the permission matrix and error catalog. |

## Object access and privilege threats

| Threat | Control in Article 11 | Residual risk and later closure |
|---|---|---|
| Broken object-level authorization or IDOR. A customer reads or changes another customer's profile or address, or makes a foreign address the default. | The API has no user id in a path or body. `GET` and `PUT /api/v1/users/me` use the token `sub`; addresses are looked up by the caller's profile id and the address id. A foreign and a nonexistent address produce the same 404 `ADDRESS_NOT_FOUND` and the same detail pattern; GET, PUT and DELETE are scoped the same way. Address `PUT` updates only. The `default` flag changes the pointer only after the owned-address lookup. Admin product access is role-wide by design. | The guarantee depends on every new query staying scoped by the caller's profile or subject. New resources, such as orders in Article 13 and later, must repeat the ownership query and the 404 rule; BR-11 requires a foreign order id to return 404. Admin product routes are intentionally not object-scoped: any ADMIN token can read, edit, publish, unpublish and archive any product. The default-address foreign key proves the address row exists, not that it belongs to the same profile; the service transaction enforces ownership. No timing equality is claimed for 404 responses. |
| Privilege escalation through realm roles or role mapping. A caller gains `ADMIN` or `CUSTOMER` from a scope, a client role, a crafted `realm_access` value or a default mapping. | The only authority source is `realm_access.roles`, and only exact `CUSTOMER` and `ADMIN` values become `ROLE_*`. A `roles` claim, `scope` or `scp`, client roles, request fields and headers are ignored. Missing or malformed `realm_access` yields no authorities and 403, not a 500. At Product Service, `/api/v1/admin/**` requires ADMIN; at User Service, `/api/v1/users/me/**` requires CUSTOMER. There is no role hierarchy, so ADMIN alone cannot read `/me`; both roles are needed to use both families. Registration is disabled and the realm has only the two demo users. | Role assignment and the Keycloak admin console are the authority. A Keycloak administrator, stolen bootstrap credentials or a stolen signing key can grant or mint any role. The bootstrap admin is a development credential in `.env`; no MFA or separation of duties is configured. Secret storage arrives in Article 26, Kubernetes deployment in Article 25; MFA, social login and a production identity lifecycle are out of scope. Role changes take effect at the next token, not retroactively. |
| Broken function-level authorization on product administration. A customer publishes or archives a product, or an admin function is left unprotected. | At Product Service, `/api/v1/admin/**` is restricted to ADMIN for every method. `/api/v1/admin/products/**` has read, create, update and publish, unpublish and archive handlers. Public product reads are GET only and return ACTIVE products only; draft and archived products return 404 on public routes. Role checks run before the controller. The catch-all denies every path without a rule. | In Product Service, the ADMIN role is broad and covers all current and future `/api/v1/admin/**` paths. A stolen ADMIN token can change the public catalog before it expires. No step-up authentication, MFA, four-eyes approval or per-product ownership is configured. The Product Service does not keep an application audit trail of administrator catalog changes in this stage. Future admin resources in later services must add their own role rules; deny-all is the backstop. Edge rate limits and request limits arrive with Article 15. |

## Secrets, logs and trust anchors

| Threat | Control in Article 11 | Residual risk and later closure |
|---|---|---|
| Secret disclosure in Git, the realm file, logs, error responses or Swagger. A password, client secret, private key, access token or personal data is exposed. | The realm file has environment placeholders for demo passwords and no bootstrap admin or client secret. `.env` is ignored; `.env.example` contains placeholders. The `mycplus-swagger` client is public with no secret, and the Swagger initializer carries only public OAuth settings. Security error bodies and security logs contain code, status, path and correlation id only; they omit tokens, claims, headers and exception text. Error handlers do not log request bodies. Health shows status only. Application schemas and `keycloak_db` have separate users and grants; no application reads `keycloak_db`. | `.env` holds local database, demo and bootstrap passwords; anyone with local file or console access can read them. Production must use real secret management. Central log redaction and search rules arrive in Article 21; Vault in Article 26; Kubernetes Secret handling in Article 25. Swagger UI and the browser hold access tokens while in use, and local HTTP does not protect them; TLS arrives in Article 15. A compromised host or browser can read tokens. The realm file contains synthetic demo identities only. |
| Compromise of the Keycloak trust anchor: signing keys, realm administrator, bootstrap administrator or the JWK endpoint. | Services trust only tokens with the exact issuer and audience, verified with keys from the configured JWK set. The Keycloak admin identity is separate from the demo application users; `mycplus-swagger` is public with no secret and no service account. The realm file has no admin user or password; bootstrap credentials are environment-only; demo user passwords are placeholders. | A party controlling Keycloak can mint valid tokens or assign ADMIN; the resource servers cannot tell that a valid token came from a compromised issuer. Protect Keycloak's admin credentials, signing keys, `keycloak_db` and the JWK endpoint. TLS and trust in the JWK endpoint arrive in Article 15; Vault handles application and database secrets in Article 26; Keycloak key management or HSM and production IAM hardening are out of scope. The local bootstrap admin and demo users are not production controls. |
| Personal data exposure at rest. Email and address data in `user_db` could be read through database access, backups or over-retention. | User Service owns `user_db`, and `user_app` has grants only on that schema. Other services and Keycloak do not query it. The API exposes only the caller's own profile and addresses; logs and errors omit request bodies and tokens. Keycloak credentials and roles are not copied into `user_db`. | The local MariaDB is a single server without disk encryption, backup policy or retention controls in this stage. A database administrator or anyone with local files can read the data. Local use should rely on synthetic data; production privacy, backup and retention controls are outside Article 11. The shared local server is also one failure domain. |

## Local development and edge limits

| Threat | Control in Article 11 | Residual risk and later closure |
|---|---|---|
| Plain HTTP, a split public and internal Keycloak address, or exposed development ports. | The stack uses `start-dev`, an HTTP issuer and `sslRequired: none` for local development. Compose publishes the service, Keycloak and MariaDB ports on `127.0.0.1`. The browser uses public `localhost:8180`; services fetch keys from `keycloak:8080` inside Compose; tokens carry the public issuer. Exact issuer validation rejects an internal-address issuer. | HTTP exposes authorization codes, access tokens and API payloads if traffic leaves the loopback path; the JWK fetch is plain HTTP inside Compose. Do not expose this stack to an untrusted network. Production needs TLS and proper host names with separated `api` and `auth` hosts (Article 15); cluster ingress and probes arrive in Article 25. Certificate management is not part of this stage. |
| Local demo users, a bootstrap administrator or local Swagger treated as production identity. | The realm contains only the `customer` and `admin` demo users with environment-provided passwords; registration and password reset are disabled. The bootstrap Keycloak administrator is separate and environment-only. Swagger and OpenAPI are enabled only in the `local` profile; outside it springdoc is off and the documentation paths return 404. No MFA, social login or customer UI is configured. | Anyone with the local demo passwords can sign in; the demo `admin` can manage products; the bootstrap admin can control the realm. Local Swagger is a demonstration surface. Demo users and the bootstrap admin must not be used in production; production identity lifecycle, MFA, social login and registration are out of scope. Documentation endpoints must remain off outside local. Article 26 covers secret storage; Article 25 covers deployment. |
| Direct access without a Gateway or edge controls. | Each service validates tokens and enforces role and ownership itself. Ports are loopback; public catalog and health are the only open paths; every other path is denied. No service trusts client-supplied identity headers. | No edge rate limit, request-size limit, centralized token relay, CORS policy or header-stripping gateway is present. Article 15 adds the Gateway with those controls and keeps `/internal/**` off the public edge. Services remain the authorization boundary. Article 25 adds cluster ingress and probes. Direct loopback access bypasses future edge controls, but not the service checks. |
| A future internal route exposed without service identity, or a user or admin token used as a service credential. | No `/internal/**` route, client-credentials client or service account exists in Article 11. `/internal/**` matches no rule and falls to the catch-all; anonymous callers get 401 and valid user tokens get 403. `mycplus-swagger` has service accounts disabled. | Until Article 13 adds per-caller confidential clients, target audiences, narrow scopes and service tokens, there is no service-to-service authorization design to use. Do not add internal routes under the current rules. Article 13 adds the service identity; Article 15 keeps `/internal/**` unrouted at the public edge. |

## Detection and response

- The security handler writes 401 and 403 at DEBUG level with code, status, path and correlation id. The
  default INFO logging level can suppress these events, so a rejected request may be visible only in the
  response and in an access log outside the application.
- The decoder wrapper logs key-retrieval failures at WARN and other generic verification failures at DEBUG.
  Neither message includes the token. Error handlers do not log request bodies.
- The application does not configure an access log for successful requests. The Product Service does not keep
  an application audit trail of administrator catalog changes, and the realm file does not configure
  Keycloak login or admin event logging.
- No security dashboard, alert, lockout counter or rate-limit metric exists in this stage. Articles 21 and 22
  add structured logs, redaction, traces and metrics; Article 25 adds probes.
- Incident response starts from the correlation id, path, time and status. A token cannot be recovered from
  application logs. If one is exposed, treat it as compromised; blocking the Keycloak account or session does
  not revoke an access token that was already issued, which remains accepted until it expires.

## Invariants to preserve in later changes

- Every request matches an explicit permit or role rule or reaches `anyRequest().denyAll()`. New rules go
  before the catch-all. Unmatched paths keep returning 401 anonymously and 403 with a valid token.
- The subject comes only from the validated token `sub`. No user id, subject or role is accepted from a path,
  query parameter or body. Ownership queries use the caller's profile id and the resource id.
- Roles come only from `realm_access.roles`; only `CUSTOMER` and `ADMIN` map to authorities, and no default
  scope-to-role mapping is introduced. ADMIN never implies CUSTOMER.
- Foreign and unknown addresses keep the same 404 status, code and detail pattern. New owned resources must
  follow BR-11: a foreign id is not disclosed. The default-address pointer is changed only for an owned
  address.
- A missing or invalid bearer token stays 401 before authorization, including on public routes. A valid token
  without the route role stays 403. A 403 never carries a bearer challenge.
- 401 and 403 bodies stay Problem Details with no token, claim, header or exception text. Security logs do
  not contain tokens or request bodies.
- Health stays open, only the health actuator endpoint is exposed, and Swagger and OpenAPI stay limited to
  the `local` profile.
- The realm keeps two roles, the public PKCE client and the `mycplus-api` audience unless the contracts,
  code and this model change together. Service-to-service audiences and scopes are added only with
  Article 13.
- No secret, real password or signing private key is added to Git, the realm file or Swagger configuration.

## Out of scope

- Service-to-service tokens, confidential clients, per-caller audiences and scopes, and the `/internal/**`
  API (Article 13).
- The Gateway, edge token relay, header stripping, CORS allowlist, request-size and time limits, separate
  `api` and `auth` hosts and TLS (Article 15).
- Vault secret storage and rotation (Article 26); Kubernetes deployment, probes, cluster ingress, temporary
  cluster secrets and cluster hardening (Article 25).
- MFA, social login, self-service registration, password reset and a customer web UI. The realm disables
  registration and password reset and ships demo users only.
- Instant token or role revocation, token introspection, refresh-token handling in the API and
  sender-constrained tokens (DPoP or mTLS).
- Fine-grained OAuth scopes for user routes. Audience, realm roles and ownership are enforced; service-token
  scopes arrive with Article 13.
- Production Keycloak mode, high availability, backup and restore, monitoring, centralized log storage and
  retention.
- Host compromise, browser extensions, dependency and image vulnerabilities, supply-chain attacks, database
  administrator abuse and physical access. These need host, build and operational controls outside this
  model.
- Real payment data, PCI scope and the other business services. This model covers the two resource servers
  and Keycloak in Article 11.

## Residual risks accepted in this stage

- A valid access token is a replayable bearer credential until it expires, with up to 60 seconds of skew.
  There is no instant revocation, and role or user changes apply at the next token.
- The local stack uses HTTP on loopback, plain HTTP for the internal JWK fetch, demo users and a bootstrap
  administrator. It is not a production deployment.
- Authorization is coarse: one user audience (`mycplus-api`), two realm roles and no fine-grained scopes.
  Admin product routes are role-wide, so any valid ADMIN token can change the catalog.
- Keycloak is the single trust anchor for identity and roles. The local bootstrap administrator and demo
  passwords live in `.env`; there is no MFA for them, and the realm file sets no password policy or login
  attempt limit.
- Keycloak 26.8.4 lists MariaDB 11.8, 11.4, 10.11 and 10.6 as supported. Local development uses MariaDB
  12.3.4. The owner accepted testing that combination; it is not officially supported, and production should
  use a supported version unless the risk is accepted with evidence.
- `user_db` stores email and address data without local disk encryption or retention controls. Local use
  should rely on synthetic data.
- Authentication and authorization rejections are logged at DEBUG and may be absent at the default INFO
  level, except key-retrieval failures at WARN. Administrator catalog changes have no application audit
  trail, and the application has no security alerting in this stage.

## Related documents

- [Permission Matrix](permission-matrix.md)
- [API Versioning Rule](../api/versioning.md)
- [API Error Codes](../api/error-codes.md)
- [Data Ownership and Schemas](../architecture/data-ownership.md)
- [Project README](../../README.md) for the local stack and Swagger sign-in
