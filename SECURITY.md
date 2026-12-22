# Security Policy

## Supported versions

| Version | Supported |
|---|---|
| 1.x (`construcao` / main line) | Yes |

## Reporting a vulnerability

Report suspected vulnerabilities privately through GitHub's private vulnerability reporting on this repository (Security → Report a vulnerability). Do not open a public issue with exploit details, credentials or customer data. Include the affected endpoint or screen, reproduction steps and the impact you observed. Reports are reviewed before any public disclosure.

Never include real passwords, tokens, API keys, webhook secrets or `.env` contents in issues, commits, logs or screenshots.

## Security model

- **Authentication** — stateless JWT signed with HMAC using `RAKVEL_JWT_SECRET` (minimum 32 bytes; generate with `openssl rand -base64 48`). The development fallback secret exists only for local setup and must be replaced in production. Passwords are stored as BCrypt hashes.
- **First-run setup** — `POST /api/v1/auth/setup` creates the first administrator only while the user table is empty; afterwards it refuses requests. Production deployments should complete setup right after installation.
- **Authorization** — role-based access control (`ADMIN`, `SUPERVISOR`, `OPERATOR`, `FINANCE`, `DEPOSITOR`) on the API and route guards in the frontend. Depositor portal users can only read their own stock, orders and invoices; this isolation is enforced server side and covered by tests (`RbacIsolationTest`).
- **API keys** — integration keys (`rkvl_...`) are bound to one depositor, limited to explicit scopes (`asn:write`, `orders:write`, `stock:read`), stored only as SHA-256 hashes, shown in full once at creation and can be deactivated. The key's depositor is used for ownership checks instead of trusting the request body.
- **Webhooks** — every subscription has its own `whsec_...` secret, shown once; payloads are signed with `HMAC-SHA256(secret, timestamp + "." + rawBody)` and delivered with `X-Rakvel-Signature` and `X-Rakvel-Timestamp`. Consumers must verify the signature in constant time and reject stale timestamps. Delivery attempts and failures are logged.
- **HTTP surface** — stateless sessions, CSRF disabled for the token-based API (no session cookies are used), CORS restricted to `RAKVEL_FRONTEND_URL` and the local development origin, Actuator exposes only `health` and `info`.
- **Secrets** — database, SMTP, payment provider keys and JWT secret are read from environment variables. `.env` is ignored by git; `.env.example` contains placeholders only. Never commit real credentials or generated local files. Payment providers and SMTP fail with visible errors when credentials are missing instead of simulating success.
- **Demo seed** — off by default (`RAKVEL_SEED_DEMO=false`), creates clearly labeled sample data and sample accounts for local exploration only; never enable it in production.
- **Input and files** — request bodies are validated with Bean Validation, monetary and quantity calculations use `BigDecimal`, and the frontend renders all user data through Angular template binding (the only trusted HTML injection is the locally generated Code 128 SVG label preview).

## Hardening checklist for deployments

1. Use a unique, high-entropy `RAKVEL_JWT_SECRET` stored in a secret manager and rotate it if exposed.
2. Serve the application over HTTPS behind a TLS-terminating reverse proxy; restrict direct access to PostgreSQL and backend ports.
3. Keep `RAKVEL_SEED_DEMO=false`, disable Swagger UI/OpenAPI in production if not needed, and restrict `/actuator` to internal monitoring.
4. Use a least-privilege database user and schedule encrypted backups with tested restores.
5. Review the audit trail and webhook delivery log; deactivate unused API keys and webhook subscriptions.
6. Keep Java 17, Node.js and dependencies patched; run `./mvnw test`, `npm test`, `npm run build` and `bash scripts/e2e.sh` before releases.
