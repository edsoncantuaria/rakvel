# Changelog

All notable changes to Rakvel are documented here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses semantic versioning.

## [1.0.0] — 2026-12-22

### Added

- **Backend (Spring Boot 3.5, Java 17, Maven Wrapper, Flyway, PostgreSQL/H2)** — full `/api/v1` API with JWT authentication, first-run administrator setup, RBAC roles and depositor isolation.
- **Multi-warehouse addressing** — warehouses, zones (receiving, reserve, picking, quarantine, shipping, refrigerated), hierarchical addresses with weight/volume/temperature limits, status and batch generation.
- **Depositors, contracts and SKU catalogue** — contracts with tariff lines and monthly minimum, SKUs with EAN check digit validation, lot/expiry control, thermal range and ABC curve.
- **Docks and receiving** — dock registry, appointment windows with conflict detection, ASN creation, receiving conference by SKU/lot/expiry/damaged quantities, divergences to quarantine and directed putaway with address-read confirmation.
- **Stock and traceability** — balance per address/lot/status, internal transfer, lot block for recall, FEFO expiry alerts (30/60/90 days) and kardex.
- **Outbound** — orders, wave formation, FEFO/FIFO allocation, serpentine pick route, pick confirmation by address + SKU, short picks, packing volumes, Code 128 label preview and ZPL download, manifests and dispatch with stock reduction.
- **Cycle counting** — blind count campaigns, automatic recount on divergence, supervisor-approved adjustments with mandatory reason and audit trail.
- **3PL billing** — calculation preview with line-by-line memory (pallet-day, m³-day, IN, OUT, VAS, monthly minimum), invoice issue with 2–12 installments, partial payments and balance, SMTP invoice sending, payment provider selection (`asaas`, `mercadopago`, `manual`) with honest errors when credentials are missing.
- **Integrations** — OpenAPI documentation (`/api/v1/docs`, `/swagger-ui.html`), scoped API keys per depositor (`asn:write`, `orders:write`, `stock:read`), signed outbound webhooks (`asn.received`, `order.shipped`, `invoice.issued`, `stock.expiring`) with HMAC-SHA256, exponential backoff retries and delivery log.
- **Audit and global search** — audit trail and Ctrl/Cmd+K search with keyboard navigation.
- **Warehouse panel** — occupancy map by rack elevation, daily docks, receiving/putaway queues, running waves and near-expiry indicators from real data.
- **Depositor portal** — read-only views of own stock, orders and invoices.
- **Frontend (Angular 19 standalone + signals)** — top flow rail with warehouse tag, contextual index, global search, user menu; mobile bottom bar and slide-over index; own custom controls (combobox, calendar/date range, numeric field, switch, check, radio, modal/drawer, toast, menu, table, confirm); trilingual i18n (EN default, pt-BR, es) with flag picker persisted in `localStorage`; locally bundled Mona Sans and Martian Mono; custom rack mark and SVG favicon.
- **Landing page** — animated rack-street pallet putaway protagonist, flow segments, billing calculation memory example, API/webhook section, FAQ and single CTA; static fallback under reduced motion; no horizontal overflow at 1440 and 390.
- **Tests** — 21 backend tests (putaway, dock conflict, FEFO/FIFO allocation, serpentine route, lot block, count/recount/approval, billing minimum and VAS, installments and partial payments, HMAC, Code 128, RBAC isolation); 24 frontend unit tests (custom controls and i18n); 14 Playwright E2E tests covering the full journey and 390px checks.
- **Delivery assets** — `docker-compose.yml` for PostgreSQL 16 (host port 55487), documented `.env.example`, scripts (`dev`, `build`, `test`, `test:fe`, `test:e2e`, `capturas`), regenerated real screenshots in `capturas/`, README in English, pt-BR and Spanish, SECURITY.md, LICENSE, `projeto.json` and `docs/relatorio.md`.

### Fixed

- Login now loads the warehouse store after authentication, and the dashboard waits for it, so occupancy indicators and the rack map render on first load and after reload.
- Shipping now consumes reserved stock before available stock at the same address/lot, keeping the balance consistent after picking and dispatch.
- Number field no longer reformats while focused; comma decimals are accepted and out-of-range values clamped on blur.
- ASN conference displays receipt lines; packing loads volumes from the API; the order modal hides while the label preview is open; the wave drawer closes before a pick modal opens.
- Landing API section and snippet no longer overflow horizontally at 390px.
- Angular production build completes with zero warnings.
