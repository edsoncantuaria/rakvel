# Rakvel

**[English](README.md)** · [Português](README.pt-BR.md) · [Español](README.es.md)

Multi-warehouse WMS for 3PL logistics operators. Rakvel runs the whole path from the dock to the invoice: receiving against an ASN with barcode reading and directed putaway, address-level stock with lot/expiry control and kardex, wave picking along a serpentine route, packing with Code 128/ZPL labels and dispatch, blind cycle counts and 3PL billing with a line-by-line calculation memory. Multiple warehouses, multiple depositors and role-based access are enforced server side.

![Rakvel system at 1440 px](capturas/sistema-1440.png)

## Modules

| Area | What it does |
|---|---|
| Multi-warehouse & addresses | Warehouses, zones (receiving, reserve, picking, quarantine, shipping, refrigerated), hierarchical addresses `Warehouse-Street-Building-Level-Position` (e.g. `SP1-R03-P02-N1-A`) with weight/volume/temperature limits, status (free, occupied, blocked, inventory) and batch generation by range. |
| Depositors & contracts | 3PL client registry and contracts with tariff lines: pallet-day and m³-day storage, receiving per unit/pallet, picking per line/unit, handling/VAS, monthly minimum and validity. |
| SKU catalogue | Per-depositor SKUs with GTIN/EAN check digit validation, unit, cubage, weight, lot/expiry control, thermal range, minimum stock and calculated ABC curve. |
| Docks & receiving (ASN) | Docks per warehouse, dock-window scheduling with conflict detection, ASN with expected items, conference by reading SKU barcode + lot + expiry + good/damaged quantities; divergences go to quarantine with reason; directed putaway suggests a compatible free address and is confirmed by reading the address. |
| Stock & traceability | Balance by address/lot/depositor/status (available, reserved, quarantine, damaged, blocked), internal transfer, lot block/unblock (recall), FEFO expiry alerts (30/60/90 days), full kardex by SKU/lot. |
| Outbound orders, waves & picking | Manual or API orders, wave formation by carrier/window/priority, automatic FEFO/FIFO allocation, reservation, serpentine pick route ordered by street/building/level, pick confirmation by reading address + SKU and short-pick handling. |
| Packing & shipping | Conference of picked orders, volume assembly (weight/dimensions), volume label with Code 128 preview and ZPL download, carrier/dock manifest and dispatch that reduces stock and closes the order. |
| Cycle counting | Campaigns by zone/address/ABC curve, blind counts, automatic recount when divergence exceeds tolerance, supervisor-approved adjustment with mandatory reason and audit trail. |
| 3PL billing | Calculation per period and depositor from real movements and daily occupancy (pallet-day/m³-day, IN, OUT, VAS, monthly minimum), preview showing the math line by line, invoice issue, 2–12 installments, partial payments and outstanding balance, e-mail sending by SMTP. |
| Integrations | OpenAPI v1 (`/api/v1/docs`), per-depositor API keys with scopes (`asn:write`, `orders:write`, `stock:read`), outbound webhooks signed with HMAC-SHA256 for `asn.received`, `order.shipped`, `invoice.issued`, `stock.expiring`, retry with backoff and delivery log. |
| Audit & search | Audit trail of relevant changes (who, when, before/after) and global search (Ctrl/Cmd+K) across SKU, EAN, address, lot, order, ASN, depositor and invoice with keyboard navigation. |
| Warehouse panel | Visual occupancy map by rack elevation (buildings × levels colored by occupancy/status, click opens the address content), dock windows of the day, receiving/putaway queue, running waves and upcoming expiries. Indicators use real calculated data only. |
| Depositor portal | Read-only portal for depositor users: own stock balances, own orders and own invoices only, enforced in the API. |

| Receiving (ASN) | Stock | Waves & picking |
|---|---|---|
| <img src="capturas/recebimento-1440.png" alt="Dock receiving against an ASN with barcode reading" width="440"> | <img src="capturas/estoque-1440.png" alt="Address-level stock with lot and expiry control" width="440"> | <img src="capturas/ondas-1440.png" alt="Wave picking along the serpentine route" width="440"> |
| <img src="capturas/packing-1440.png" alt="Packing with Code 128 volume labels" width="440"> | <img src="capturas/faturamento-1440.png" alt="3PL billing with line-by-line calculation memory" width="440"> | <img src="capturas/landing-inicial-1440.png" alt="Public landing page" width="440"> |

| System (390 px) | Landing (390 px) |
|---|---|
| <img src="capturas/sistema-390.png" alt="System at 390 px" width="200"> | <img src="capturas/landing-390.png" alt="Landing page at 390 px" width="200"> |

### Roles (RBAC)

| Role | Access |
|---|---|
| Administrator | Everything, including warehouses, depositors/contracts, users, integrations, audit and settings. |
| Warehouse supervisor | Operations, inventory adjustments (approval), billing screens and audit. |
| Operator | Inbound, putaway, picking, packing, shipping and stock operations. |
| Finance | Billing preview, invoices, payments, VAS entries and e-mail. |
| Depositor portal | Read-only access to the depositor's own stock, orders and invoices. |

## Architecture

- **Backend** — Java 17, Spring Boot 3.5, Maven Wrapper (`backend/mvnw`), Spring Web, Validation, Data JPA, Flyway, Spring Security with stateless JWT and RBAC, Actuator health, springdoc-openapi and Spring Mail. PostgreSQL 16 in production/development (`docker-compose.yml`, host port `55487`), H2 in tests. API under `/api/v1`. Flyway migration in `backend/src/main/resources/db/migration/V1__init.sql`.
- **Frontend** — Angular 19 standalone components with signals, strict TypeScript, lazy-loaded routes, own i18n (EN default, pt-BR, es — flag picker persisted in `localStorage`), own controls (combobox with search and keyboard, calendar/date range, numeric field with steps, switch, check, radio, accessible modal/drawer with focus trap and Esc, toast, menu, sortable/paginated table, confirm dialog). Icons from `lucide-angular` plus one own rack icon. Fonts bundled locally via `@fontsource-variable/mona-sans` and `@fontsource-variable/martian-mono` (no CDN).
- **Design language** — pallet-rack structure: concrete floor `#DEDCD6`, surfaces `#FFFFFF`/`#F6F5F2`, ink `#15181C`/`#545A62`, steel-blue upright `#1D4270` (flow rail, occupancy map, section titles), orange beam `#D2561A` (active fillet, focus, attention), label yellow `#F2C230` (address/lot labels only), ok `#2D6A4F`, error `#A1301F`. Top flow rail segments the operation: Inbound › Storage › Outbound › Billing, with warehouse selector on the left, Ctrl/Cmd+K search and user menu on the right; collapsible contextual index below it; bottom bar with 4 stages + search on mobile.
- **Tests** — JUnit 5 + Spring Boot Test + MockMvc in `backend/src/test`; Karma/Jasmine unit specs for the custom controls and i18n in `frontend/src/app/**/*.spec.ts`; Playwright E2E in `e2e/journey.spec.ts`.
- **Screenshots** — real captures generated by `scripts/capturas.mjs` in `capturas/`.

Repository layout:

```
backend/            Spring Boot API, Maven Wrapper, Flyway migration, tests
frontend/           Angular application, custom controls, i18n, unit specs
e2e/                Playwright end-to-end journey
scripts/            dev.sh, e2e.sh, capturas.mjs
capturas/           generated screenshots (1440 and 390)
docs/relatorio.md   identity, references, decisions, QA and ecosystem report
docker-compose.yml  PostgreSQL 16 (host port 55487)
.env.example        documented environment variables
```

## Requirements

- Java 17 (OpenJDK 17 works; no global Maven needed — use `backend/mvnw`).
- Node.js 24 and npm 11.
- Docker with Compose (PostgreSQL 16 on host port `55487`).
- For E2E and captures: Playwright Chromium (`npx playwright install chromium` if not already installed).
- For frontend unit tests: a Chrome/Chromium binary available to Karma; set `CHROME_BIN` if it is not in a standard path.

## Quick start

```bash
# 1. Database (host port 55487)
docker compose up -d postgres

# 2. Environment (optional: the defaults match docker-compose for local dev)
cp .env.example .env

# 3. Backend on http://localhost:8187
cd backend && ./mvnw spring-boot:run

# 4. Frontend on http://localhost:4287 (proxies /api to 8187)
cd frontend && npm ci && npm start
```

Alternatively run the whole stack with one command (after `docker compose` and frontend dependencies are installed):

```bash
npm ci
npm run dev
```

On the first run, open `http://localhost:4287/login`. When no user exists yet, the login screen shows the administrator setup form (name, e-mail, password ≥ 8 chars). After setup, create warehouses/zones/addresses, depositors, contracts and SKUs from the interface or with the demo seed described below. The designed local ports are backend `8187` and frontend `4287`; `frontend/proxy.conf.json` forwards `/api` to the backend.

To reset the local database: `docker compose down -v && docker compose up -d postgres` (Flyway recreates the schema on the next backend start).

## Environment variables

Copy `.env.example` to `.env` and adjust. Never commit `.env`.

| Variable | Default | Purpose |
|---|---|---|
| `RAKVEL_DB_URL` | `jdbc:postgresql://localhost:55487/rakvel` | PostgreSQL JDBC URL. |
| `RAKVEL_DB_USER` | `rakvel` | Database user. |
| `RAKVEL_DB_PASSWORD` | `rakvel` | Database password. |
| `RAKVEL_JWT_SECRET` | dev-only placeholder | HMAC signing key for JWT tokens. **Required in production**; use at least 32 bytes, e.g. `openssl rand -base64 48`. |
| `RAKVEL_JWT_EXPIRATION_HOURS` | `12` | Token lifetime in hours. |
| `RAKVEL_SMTP_HOST` | empty | SMTP host. When empty, invoice e-mail actions fail with an honest error in the interface. |
| `RAKVEL_SMTP_PORT` | `587` | SMTP port. |
| `RAKVEL_SMTP_USER` | empty | SMTP username (also enables SMTP auth when set). |
| `RAKVEL_SMTP_PASS` | empty | SMTP password. |
| `RAKVEL_SMTP_FROM` | `no-reply@rakvel.example` | Sender address. |
| `RAKVEL_SMTP_STARTTLS` | `true` | Enables STARTTLS. |
| `RAKVEL_PAYMENT_PROVIDER` | `manual` | Payment provider for invoice charges: `asaas`, `mercadopago` or `manual`. |
| `RAKVEL_ASAAS_API_KEY` | empty | Asaas API key (`access_token` header). Without it, charge returns a visible error. |
| `RAKVEL_ASAAS_BASE_URL` | `https://api.asaas.com/v3` | Asaas API base URL (`POST {base}/payments`). |
| `RAKVEL_MERCADOPAGO_ACCESS_TOKEN` | empty | Mercado Pago access token (`Authorization: Bearer ...`). Without it, charge returns a visible error. |
| `RAKVEL_MERCADOPAGO_BASE_URL` | `https://api.mercadopago.com` | Mercado Pago API base URL (`POST {base}/v1/payments`). |
| `RAKVEL_SEED_DEMO` | `false` | Loads sample data (clearly labeled as sample) on an empty database. Never enable in production. |
| `RAKVEL_FRONTEND_URL` | `http://localhost:4287` | Allowed CORS origin for the frontend. |

Webhooks do not use an environment variable: each subscription created in **Integrations** receives its own `whsec_...` signing secret, shown once and stored hashed in the database. Delivery retries use built-in backoff (1 min, 5 min, 15 min, 60 min; up to 5 attempts) and every attempt is recorded in the delivery log.

Other runtime variables used only by scripts/tests:

| Variable | Purpose |
|---|---|
| `BASE_URL` | Overrides the base URL used by `scripts/capturas.mjs` (default `http://localhost:4287`). |
| `CHROME_BIN` | Path to Chrome/Chromium for Karma frontend unit tests. |

Without SMTP or payment provider credentials, the interface shows the provider error honestly; in `manual` payment mode the charge action explains that payments received outside the system must be registered with **Register payment**.

## Demo seed (sample data)

Set `RAKVEL_SEED_DEMO=true` and start the backend against an empty database. The seed creates a sample warehouse (`Galpão Guarulhos (example)`), sample depositors/SKUs explicitly marked as sample, sample ASN/order, docks and addresses, plus sample users:

| User | Password | Role |
|---|---|---|
| `admin@rakvel.local` | `admin1234` | Administrator |
| `supervisor@rakvel.local` | `supervisor1234` | Warehouse supervisor |
| `operador@rakvel.local` | `operador1234` | Operator |
| `financeiro@rakvel.local` | `financeiro1234` | Finance |
| `depositante@rakvel.local` | `depositante1234` | Depositor portal |

These are sample accounts for exploration only; every flow can also be created from scratch through the interface.

## Tests

```bash
# Backend unit/integration tests (H2)
cd backend && ./mvnw test

# Frontend unit tests (custom controls and i18n; headless Chrome)
cd frontend && npm test

# Production frontend build
cd frontend && npm run build

# Full E2E against real PostgreSQL + backend 8187 + frontend 4287
bash scripts/e2e.sh
```

`bash scripts/e2e.sh` **drops and recreates the `rakvel` database** on the Docker PostgreSQL, starts backend and frontend, runs the 14 Playwright tests and then regenerates the screenshots with `scripts/capturas.mjs`. The journey covers landing + flag language switch, first-run admin setup, warehouse/zones, batch address generation, dock, depositor + contract + SKU, ASN → conference with lot/expiry → putaway, order → wave with serpentine route → pick, packing with Code 128 label + dispatch, billing calculation memory + invoice + partial payment, persistence after reload, depositor portal isolation and 390px overflow check.

To regenerate screenshots only (with the stack running and data already created through the E2E or interface): `npm run capturas`. The captures written to `capturas/` are `landing-inicial-1440.png`, `sistema-1440.png`, `sistema-390.png`, `landing-390.png`, `recebimento-1440.png`, `ondas-1440.png`, `packing-1440.png`, `faturamento-1440.png` and `estoque-1440.png`.

Backend tests cover directed putaway (thermal range, capacity, read confirmation), dock window conflict, FEFO/FIFO allocation and lot block, serpentine route, blind count with recount and approval, billing with monthly minimum and VAS, installments and partial payments, HMAC signature, Code 128 and RBAC/depositor isolation.

## API and webhooks

- Interactive API reference: `/swagger-ui.html`; OpenAPI document: `/api/v1/docs` (e.g. `http://localhost:8187/api/v1/docs`). Health: `/actuator/health`.
- Authentication: JWT obtained at `POST /api/v1/auth/login` (`Authorization: Bearer <token>`). First administrator: `POST /api/v1/auth/setup` while no user exists.
- Integration keys: create in **Integrations** (Administrator) for one depositor and chosen scopes. The full key (`rkvl_...`) is shown once. Send it in the `X-API-Key` header; the key acts only on its own depositor's data and scopes.

Integration endpoints with an API key:

| Method | Path | Scope | Body (JSON) |
|---|---|---|---|
| `POST` | `/api/v1/integration/asns` | `asn:write` | `{"warehouseId":1,"carrierName":"Carrier","expectedAt":"2026-12-23T10:00:00Z","reference":"PO-1","items":[{"skuId":1,"expectedQty":10}]}` |
| `POST` | `/api/v1/integration/orders` | `orders:write` | `{"warehouseId":1,"carrierName":"Carrier","priority":"NORMAL","shipWindow":"2026-12-24T10:00:00Z","items":[{"skuId":1,"qty":5}]}` |
| `GET` | `/api/v1/integration/stock` | `stock:read` | — |

`depositorId` is optional for key callers (the key's depositor is used) and required for staff JWT callers. Example:

```bash
curl -X POST http://localhost:8187/api/v1/integration/orders \
  -H "X-API-Key: rkvl_xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx" \
  -H "Content-Type: application/json" \
  -d '{"warehouseId":1,"carrierName":"Carrier","items":[{"skuId":1,"qty":5}]}'
```

### Webhook events and HMAC verification

Subscriptions are created in **Integrations** (Administrator) with a target URL, a depositor and one or more events. Delivered events: `asn.received`, `order.shipped`, `invoice.issued`, `stock.expiring`.

Each delivery is a `POST` with JSON body and headers:

```
X-Rakvel-Event: order.shipped
X-Rakvel-Timestamp: 1790000000
X-Rakvel-Signature: sha256=<hex>
```

The signature is `HMAC-SHA256(secret, timestamp + "." + rawBody)` in hex, where `secret` is the subscription's `whsec_...` secret and `rawBody` is the exact request body. Verify it before parsing/trusting the event and reject timestamps outside a short tolerance window:

```js
import crypto from 'node:crypto';

export function verifyRakvelWebhook(secret, timestamp, rawBody, signatureHeader, toleranceSeconds = 300) {
  const now = Math.floor(Date.now() / 1000);
  if (Math.abs(now - Number(timestamp)) > toleranceSeconds) return false;
  const expected = 'sha256=' + crypto
    .createHmac('sha256', secret)
    .update(`${timestamp}.${rawBody}`)
    .digest('hex');
  const a = Buffer.from(expected);
  const b = Buffer.from(signatureHeader || '');
  return a.length === b.length && crypto.timingSafeEqual(a, b);
}
```

Failed deliveries (non-2xx or network error) are retried with backoff (1 min, 5 min, 15 min, 60 min) up to 5 attempts and appear in the delivery log with status, attempts, last response and signature.

## Payment and e-mail behavior

- `RAKVEL_PAYMENT_PROVIDER=manual` (default) — charge returns manual instructions; received payments are registered in the invoice drawer (**Register payment**) with method and optional note. Partial payments reduce the outstanding balance and update installment statuses (`PENDING`, `PARTIAL`, `PAID`).
- `asaas` — calls `POST {RAKVEL_ASAAS_BASE_URL}/payments` with `access_token`; requires `RAKVEL_ASAAS_API_KEY`.
- `mercadopago` — calls `POST {RAKVEL_MERCADOPAGO_BASE_URL}/v1/payments` with `Authorization: Bearer <token>`; requires `RAKVEL_MERCADOPAGO_ACCESS_TOKEN`.
- Missing credentials or provider rejection surface as a visible error toast in the interface.
- Invoice e-mail uses `RAKVEL_SMTP_*`. Without `RAKVEL_SMTP_HOST` the send action returns a clear error explaining which settings are missing.

## Production deployment checklist (documented, not executed)

1. Provision PostgreSQL 16 (managed or container) and create a dedicated database/user; apply Flyway on backend start.
2. Set production environment: `RAKVEL_DB_*`, a strong `RAKVEL_JWT_SECRET` (≥32 bytes, kept in a secret manager), `RAKVEL_FRONTEND_URL` pointing to the public HTTPS origin, `RAKVEL_SMTP_*` and the chosen payment provider keys. Keep `RAKVEL_SEED_DEMO=false`.
3. Build artifacts: `cd backend && ./mvnw -DskipTests package` (jar in `backend/target/`) and `cd frontend && npm ci && npm run build` (static files in `frontend/dist/frontend/browser`).
4. Run the backend jar behind a TLS-terminating reverse proxy, exposing `/api` to port `8187` (or the configured server port). Serve the frontend static build from the same origin or from `RAKVEL_FRONTEND_URL`, proxying `/api` to the backend.
5. Verify `/actuator/health`, perform the first-run administrator setup through the login page, then disable open setup by having at least one user (the setup endpoint refuses once a user exists).
6. Configure backups for PostgreSQL, log retention and monitoring of webhook deliveries. Rotate API keys and webhook subscriptions from the Integrations screen when needed.

## Documentation

- [pt-BR README](README.pt-BR.md) · [README en español](README.es.md)
- [CHANGELOG.md](CHANGELOG.md)
- [SECURITY.md](SECURITY.md)
- [docs/relatorio.md](docs/relatorio.md) — identity, references, decisions, traceability, QA and ecosystem report
- [projeto.json](projeto.json) — project metadata and fingerprint
- [LICENSE](LICENSE) — MIT
