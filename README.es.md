# Rakvel

[English](README.md) · [Português](README.pt-BR.md) · **[Español](README.es.md)**

WMS multi-almacén para operadores logísticos 3PL. Rakvel cubre todo el trayecto del muelle a la factura: recepción contra ASN con lectura de código de barras y putaway dirigido, stock por dirección con lote/vencimiento y kardex, picking en olas con ruta en serpentina, packing con etiqueta Code 128/ZPL y despacho, inventario cíclico ciego y facturación 3PL con memoria de cálculo línea por línea. Varios almacenes, varios depositantes y control de acceso por rol se aplican en el servidor.

![Sistema Rakvel a 1440 px](capturas/sistema-1440.png)

## Módulos

| Área | Qué hace |
|---|---|
| Multi-almacén y direccionamiento | Almacenes, zonas (recepción, reserva, picking, cuarentena, despacho, refrigerada), direcciones jerárquicas `Almacén-Calle-Edificio-Nivel-Posición` (ej.: `SP1-R03-P02-N1-A`) con límites de peso/volumen/temperatura, estado (libre, ocupado, bloqueado, inventario) y generación en lote por rango. |
| Depositantes y contratos | Registro de clientes 3PL y contratos con tabla tarifaria: almacenamiento pallet-día y m³-día, recepción por unidad/pallet, picking por línea/unidad, manipulación/VAS, mínimo mensual y vigencia. |
| Catálogo de SKUs | SKUs por depositante con validación de dígito EAN/GTIN, unidad, cubicaje, peso, control de lote/vencimiento, rango térmico, stock mínimo y curva ABC calculada. |
| Muelles y recepción (ASN) | Muelles por almacén, agenda de ventanas con detección de conflicto, ASN con ítems previstos, conferencia leyendo código del SKU + lote + vencimiento + cantidades buenas/dañadas; divergencias van a cuarentena con motivo; el putaway dirigido sugiere una dirección libre compatible y exige confirmación por lectura de la dirección. |
| Stock y trazabilidad | Saldo por dirección/lote/depositante/estado (disponible, reservado, cuarentena, dañado, bloqueado), transferencia interna, bloqueo/desbloqueo de lote (recall), alertas de vencimiento FEFO (30/60/90 días) y kardex completo por SKU/lote. |
| Pedidos, olas y picking | Pedidos manuales o por API, formación de olas por transportista/ventana/prioridad, asignación automática FEFO/FIFO, reserva, ruta de separación en serpentina ordenada por calle/edificio/nivel, confirmación por lectura de dirección + SKU y tratamiento de faltante (short pick). |
| Packing y despacho | Conferencia del pedido separado, armado de volúmenes (peso/dimensiones), etiqueta de volumen con vista previa Code 128 y descarga ZPL, manifiesto por muelle/transportista y despacho que descuenta stock y cierra el pedido. |
| Inventario cíclico | Campañas por zona/dirección/curva ABC, conteo ciego, reconteo automático cuando la divergencia supera la tolerancia, ajuste aprobado por supervisor con motivo obligatorio y auditoría. |
| Facturación 3PL | Cálculo por período y depositante desde movimientos reales y ocupación diaria (pallet-día/m³-día, IN, OUT, VAS, mínimo mensual), vista previa mostrando la memoria de cálculo línea por línea, emisión de factura, cuotas de 2 a 12 veces, pagos parciales y saldo pendiente, envío por SMTP. |
| Integraciones | OpenAPI v1 (`/api/v1/docs`), claves de API por depositante con alcances (`asn:write`, `orders:write`, `stock:read`), webhooks salientes firmados con HMAC-SHA256 para `asn.received`, `order.shipped`, `invoice.issued`, `stock.expiring`, reintentos con backoff y log de entregas. |
| Auditoría y búsqueda | Trazabilidad de cambios relevantes (quién, cuándo, antes/después) y búsqueda global (Ctrl/Cmd+K) por SKU, EAN, dirección, lote, pedido, ASN, depositante y factura con navegación por teclado. |
| Panel del almacén | Mapa visual de ocupación por elevación de calle (edificios × niveles coloreados por ocupación/estado, click abre el contenido de la dirección), ventanas de muelle del día, cola de recepción/putaway, olas en curso y vencimientos próximos. Los indicadores usan solo datos reales calculados. |
| Portal del depositante | Portal de solo lectura para usuarios del depositante: solo su propio stock, pedidos y facturas, garantizado en la API. |

| Recepción (ASN) | Stock | Olas y picking |
|---|---|---|
| <img src="capturas/recebimento-1440.png" alt="Recepción en muelle contra ASN con lectura de código de barras" width="440"> | <img src="capturas/estoque-1440.png" alt="Stock por dirección con control de lote y vencimiento" width="440"> | <img src="capturas/ondas-1440.png" alt="Picking en olas con ruta en serpentina" width="440"> |
| <img src="capturas/packing-1440.png" alt="Packing con etiqueta de volumen Code 128" width="440"> | <img src="capturas/faturamento-1440.png" alt="Facturación 3PL con memoria de cálculo línea por línea" width="440"> | <img src="capturas/landing-inicial-1440.png" alt="Landing pública" width="440"> |

| Sistema (390 px) | Landing (390 px) |
|---|---|
| <img src="capturas/sistema-390.png" alt="Sistema a 390 px" width="200"> | <img src="capturas/landing-390.png" alt="Landing a 390 px" width="200"> |

### Roles (RBAC)

| Rol | Acceso |
|---|---|
| Administrador | Todo, incluidos almacenes, depositantes/contratos, usuarios, integraciones, auditoría y ajustes. |
| Supervisor de almacén | Operación, aprobación de ajustes de inventario, facturación y auditoría. |
| Operador | Recepción, putaway, picking, packing, despacho y movimientos de stock. |
| Finanzas | Vista previa de cálculo, facturas, pagos, registros VAS y e-mail. |
| Portal del depositante | Solo lectura de su propio stock, pedidos y facturas. |

## Arquitectura

- **Backend** — Java 17, Spring Boot 3.5, Maven Wrapper (`backend/mvnw`), Spring Web, Validation, Data JPA, Flyway, Spring Security con JWT stateless y RBAC, Actuator health, springdoc-openapi y Spring Mail. PostgreSQL 16 en producción/desarrollo (`docker-compose.yml`, puerto del host `55487`), H2 en pruebas. API en `/api/v1`. Migración Flyway en `backend/src/main/resources/db/migration/V1__init.sql`.
- **Frontend** — Angular 19 con componentes standalone y signals, TypeScript estricto, rutas lazy, i18n propio (EN predeterminado, pt-BR, es — cambio por banderas persistido en `localStorage`), controles propios (combobox con búsqueda y teclado, calendario/rango de fechas, campo numérico con paso, interruptor, casilla, radio, modal/cajón accesibles con foco atrapado y Esc, toast, menú, tabla con ordenamiento/paginación y diálogo de confirmación). Íconos de `lucide-angular` más un ícono propio de porta-pallet. Fuentes incluidas localmente vía `@fontsource-variable/mona-sans` y `@fontsource-variable/martian-mono` (sin CDN).
- **Lenguaje visual** — estructura porta-pallet: piso de concreto `#DEDCD6`, superficies `#FFFFFF`/`#F6F5F2`, tinta `#15181C`/`#545A62`, azul-montante `#1D4270` (riel de flujo, mapa de ocupación, títulos de sección), naranja-viga `#D2561A` (filete activo, foco, atención), amarillo-etiqueta `#F2C230` (solo etiquetas de dirección/lote), ok `#2D6A4F`, error `#A1301F`. Riel de flujo superior con las etapas de la operación: Entrada › Almacenamiento › Salida › Facturación, selector de almacén a la izquierda, búsqueda Ctrl/Cmd+K y menú de usuario a la derecha; índice contextual colapsable debajo; en el celular, barra inferior con 4 etapas + búsqueda.
- **Pruebas** — JUnit 5 + Spring Boot Test + MockMvc en `backend/src/test`; Karma/Jasmine para controles propios e i18n en `frontend/src/app/**/*.spec.ts`; Playwright E2E en `e2e/journey.spec.ts`.
- **Capturas** — imágenes reales generadas por `scripts/capturas.mjs` en `capturas/`.

Estructura del repositorio:

```
backend/            API Spring Boot, Maven Wrapper, migración Flyway, pruebas
frontend/           aplicación Angular, controles propios, i18n, pruebas unitarias
e2e/                recorrido punta a punta con Playwright
scripts/            dev.sh, e2e.sh, capturas.mjs
capturas/           capturas generadas (1440 y 390)
docs/relatorio.md   informe de identidad, referencias, decisiones, QA y ecosistema
docker-compose.yml  PostgreSQL 16 (puerto del host 55487)
.env.example        variables de entorno documentadas
```

## Requisitos

- Java 17 (OpenJDK 17; sin Maven global — usar `backend/mvnw`).
- Node.js 24 y npm 11.
- Docker con Compose (PostgreSQL 16 en el puerto del host `55487`).
- Para E2E y capturas: Chromium de Playwright (`npx playwright install chromium` si no está instalado).
- Para pruebas unitarias del frontend: Chrome/Chromium disponible para Karma; definir `CHROME_BIN` si no está en una ruta estándar.

## Inicio rápido

```bash
# 1. Base de datos (puerto del host 55487)
docker compose up -d postgres

# 2. Entorno (opcional: los valores por defecto coinciden con docker-compose en desarrollo local)
cp .env.example .env

# 3. Backend en http://localhost:8187
cd backend && ./mvnw spring-boot:run

# 4. Frontend en http://localhost:4287 (proxy de /api a 8187)
cd frontend && npm ci && npm start
```

O levantar todo el stack con un comando (después de `docker compose` y dependencias del frontend instaladas):

```bash
npm ci
npm run dev
```

En el primer acceso, abrir `http://localhost:4287/login`. Cuando aún no existe ningún usuario, la pantalla de login muestra el formulario de configuración del administrador (nombre, e-mail, contraseña de al menos 8 caracteres). Después, crear almacenes/zonas/direcciones, depositantes, contratos y SKUs desde la interfaz o con el seed de demostración de abajo. Los puertos locales previstos son backend `8187` y frontend `4287`; `frontend/proxy.conf.json` reenvía `/api` al backend.

Para reiniciar la base local: `docker compose down -v && docker compose up -d postgres` (Flyway recrea el esquema en el siguiente arranque del backend).

## Variables de entorno

Copiar `.env.example` a `.env` y ajustar. Nunca commitear `.env`.

| Variable | Valor por defecto | Finalidad |
|---|---|---|
| `RAKVEL_DB_URL` | `jdbc:postgresql://localhost:55487/rakvel` | URL JDBC de PostgreSQL. |
| `RAKVEL_DB_USER` | `rakvel` | Usuario de la base. |
| `RAKVEL_DB_PASSWORD` | `rakvel` | Contraseña de la base. |
| `RAKVEL_JWT_SECRET` | valor solo para desarrollo | Clave HMAC que firma los JWT. **Obligatoria en producción**; usar al menos 32 bytes, ej.: `openssl rand -base64 48`. |
| `RAKVEL_JWT_EXPIRATION_HOURS` | `12` | Validez del token en horas. |
| `RAKVEL_SMTP_HOST` | vacío | Host SMTP. Vacío hace fallar el envío de facturas por e-mail con un error honesto en la interfaz. |
| `RAKVEL_SMTP_PORT` | `587` | Puerto SMTP. |
| `RAKVEL_SMTP_USER` | vacío | Usuario SMTP (cuando está definido, habilita autenticación SMTP). |
| `RAKVEL_SMTP_PASS` | vacío | Contraseña SMTP. |
| `RAKVEL_SMTP_FROM` | `no-reply@rakvel.example` | Dirección remitente. |
| `RAKVEL_SMTP_STARTTLS` | `true` | Habilita STARTTLS. |
| `RAKVEL_PAYMENT_PROVIDER` | `manual` | Proveedor de cobro de facturas: `asaas`, `mercadopago` o `manual`. |
| `RAKVEL_ASAAS_API_KEY` | vacío | Clave de API Asaas (cabecera `access_token`). Sin ella, el cobro devuelve error visible. |
| `RAKVEL_ASAAS_BASE_URL` | `https://api.asaas.com/v3` | URL base de la API Asaas (`POST {base}/payments`). |
| `RAKVEL_MERCADOPAGO_ACCESS_TOKEN` | vacío | Token de acceso Mercado Pago (`Authorization: Bearer ...`). Sin él, el cobro devuelve error visible. |
| `RAKVEL_MERCADOPAGO_BASE_URL` | `https://api.mercadopago.com` | URL base de la API Mercado Pago (`POST {base}/v1/payments`). |
| `RAKVEL_SEED_DEMO` | `false` | Carga datos de ejemplo (claramente identificados) en base vacía. Nunca habilitar en producción. |
| `RAKVEL_FRONTEND_URL` | `http://localhost:4287` | Origen permitido en CORS para el frontend. |

Los webhooks no usan variable de entorno: cada suscripción creada en **Integraciones** recibe su propio secreto `whsec_...`, mostrado una única vez y guardado en la base. Los reintentos usan backoff incorporado (1 min, 5 min, 15 min, 60 min; hasta 5 intentos) y cada intento queda en el log de entregas.

Otras variables usadas solo por scripts/pruebas:

| Variable | Finalidad |
|---|---|
| `BASE_URL` | Sobrescribe la URL base de `scripts/capturas.mjs` (por defecto `http://localhost:4287`). |
| `CHROME_BIN` | Ruta de Chrome/Chromium para las pruebas unitarias del frontend (Karma). |

Sin credenciales de SMTP o del proveedor de pagos, la interfaz muestra el error del proveedor con honestidad; en modo `manual`, la acción de cobro explica que los pagos recibidos fuera del sistema deben registrarse con **Registrar pago**.

## Seed de demostración (datos de ejemplo)

Definir `RAKVEL_SEED_DEMO=true` e iniciar el backend con base vacía. El seed crea almacén de ejemplo (`Galpão Guarulhos (example)`), depositantes/SKUs de ejemplo claramente rotulados, ASN/pedido de ejemplo, muelles y direcciones, además de usuarios de ejemplo:

| Usuario | Contraseña | Rol |
|---|---|---|
| `admin@rakvel.local` | `admin1234` | Administrador |
| `supervisor@rakvel.local` | `supervisor1234` | Supervisor de almacén |
| `operador@rakvel.local` | `operador1234` | Operador |
| `financeiro@rakvel.local` | `financeiro1234` | Finanzas |
| `depositante@rakvel.local` | `depositante1234` | Portal del depositante |

Son cuentas de ejemplo solo para exploración; todos los flujos también pueden crearse desde cero por la interfaz.

## Pruebas

```bash
# Pruebas de backend (H2)
cd backend && ./mvnw test

# Pruebas unitarias del frontend (controles propios e i18n; Chrome headless)
cd frontend && npm test

# Build de producción del frontend
cd frontend && npm run build

# E2E completo contra PostgreSQL real + backend 8187 + frontend 4287
bash scripts/e2e.sh
```

`bash scripts/e2e.sh` **elimina y recrea la base `rakvel`** en el PostgreSQL de Docker, inicia backend y frontend, ejecuta las 14 pruebas Playwright y después regenera las capturas con `scripts/capturas.mjs`. El recorrido cubre landing + cambio de idioma por bandera, configuración inicial del administrador, almacén/zonas, generación de direcciones en lote, muelle, depositante + contrato + SKU, ASN → conferencia con lote/vencimiento → putaway, pedido → ola con ruta en serpentina → picking, packing con etiqueta Code 128 + despacho, memoria de cálculo de facturación + factura + pago parcial, persistencia tras recarga, aislamiento del portal del depositante y verificación de overflow en 390px.

Para regenerar solo las capturas (con el stack corriendo y datos ya creados por el E2E o la interfaz): `npm run capturas`. Las imágenes guardadas en `capturas/` son `landing-inicial-1440.png`, `sistema-1440.png`, `sistema-390.png`, `landing-390.png`, `recebimento-1440.png`, `ondas-1440.png`, `packing-1440.png`, `faturamento-1440.png` y `estoque-1440.png`.

Las pruebas de backend cubren putaway dirigido (rango térmico, capacidad, confirmación por lectura), conflicto de ventana de muelle, asignación FEFO/FIFO y bloqueo de lote, ruta en serpentina, conteo ciego con reconteo y aprobación, facturación con mínimo mensual y VAS, cuotas y pagos parciales, firma HMAC, Code 128 y RBAC/aislamiento de depositante.

## API y webhooks

- Referencia interactiva: `/swagger-ui.html`; documento OpenAPI: `/api/v1/docs` (ej.: `http://localhost:8187/api/v1/docs`). Health: `/actuator/health`.
- Autenticación: JWT obtenido en `POST /api/v1/auth/login` (`Authorization: Bearer <token>`). Primer administrador: `POST /api/v1/auth/setup` mientras no existe usuario.
- Claves de integración: crear en **Integraciones** (Administrador) para un depositante y los alcances elegidos. La clave completa (`rkvl_...`) se muestra una única vez. Enviar en la cabecera `X-API-Key`; la clave actúa solo sobre los datos y alcances de su depositante.

Endpoints de integración con clave de API:

| Método | Ruta | Alcance | Cuerpo (JSON) |
|---|---|---|---|
| `POST` | `/api/v1/integration/asns` | `asn:write` | `{"warehouseId":1,"carrierName":"Carrier","expectedAt":"2026-12-23T10:00:00Z","reference":"PO-1","items":[{"skuId":1,"expectedQty":10}]}` |
| `POST` | `/api/v1/integration/orders` | `orders:write` | `{"warehouseId":1,"carrierName":"Carrier","priority":"NORMAL","shipWindow":"2026-12-24T10:00:00Z","items":[{"skuId":1,"qty":5}]}` |
| `GET` | `/api/v1/integration/stock` | `stock:read` | — |

`depositorId` es opcional para llamadas con clave de API (se usa el depositante de la clave) y obligatorio para llamadas con JWT de personal. Ejemplo:

```bash
curl -X POST http://localhost:8187/api/v1/integration/orders \
  -H "X-API-Key: rkvl_xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx" \
  -H "Content-Type: application/json" \
  -d '{"warehouseId":1,"carrierName":"Carrier","items":[{"skuId":1,"qty":5}]}'
```

### Eventos de webhook y verificación HMAC

Las suscripciones se crean en **Integraciones** (Administrador) con URL de destino, depositante y uno o más eventos. Eventos entregados: `asn.received`, `order.shipped`, `invoice.issued`, `stock.expiring`.

Cada entrega es un `POST` con cuerpo JSON y cabeceras:

```
X-Rakvel-Event: order.shipped
X-Rakvel-Timestamp: 1790000000
X-Rakvel-Signature: sha256=<hex>
```

La firma es `HMAC-SHA256(secret, timestamp + "." + rawBody)` en hexadecimal, donde `secret` es el `whsec_...` de la suscripción y `rawBody` es el cuerpo exacto de la petición. Verificar antes de interpretar/confiar en el evento y rechazar timestamps fuera de una tolerancia corta:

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

Las entregas fallidas (no 2xx o error de red) se reintentan con backoff (1 min, 5 min, 15 min, 60 min) hasta 5 intentos y aparecen en el log de entregas con estado, intentos, última respuesta y firma.

## Comportamiento de pago y e-mail

- `RAKVEL_PAYMENT_PROVIDER=manual` (por defecto) — el cobro devuelve orientación manual; los pagos recibidos se registran en el cajón de la factura (**Registrar pago**) con método y nota opcional. Los pagos parciales reducen el saldo pendiente y actualizan el estado de las cuotas (`PENDING`, `PARTIAL`, `PAID`).
- `asaas` — llama a `POST {RAKVEL_ASAAS_BASE_URL}/payments` con `access_token`; requiere `RAKVEL_ASAAS_API_KEY`.
- `mercadopago` — llama a `POST {RAKVEL_MERCADOPAGO_BASE_URL}/v1/payments` con `Authorization: Bearer <token>`; requiere `RAKVEL_MERCADOPAGO_ACCESS_TOKEN`.
- Credenciales ausentes o rechazo del proveedor aparecen como toast de error visible en la interfaz.
- El e-mail de factura usa `RAKVEL_SMTP_*`. Sin `RAKVEL_SMTP_HOST`, la acción de envío devuelve un error claro explicando qué falta configurar.

## Checklist de despliegue en producción (documentado, no ejecutado)

1. Aprovisionar PostgreSQL 16 (gestionado o contenedor) y crear base/usuario dedicados; Flyway aplica el esquema al iniciar el backend.
2. Definir el entorno de producción: `RAKVEL_DB_*`, `RAKVEL_JWT_SECRET` fuerte (≥32 bytes, guardado en gestor de secretos), `RAKVEL_FRONTEND_URL` apuntando al origen público HTTPS, `RAKVEL_SMTP_*` y las claves del proveedor de pagos elegido. Mantener `RAKVEL_SEED_DEMO=false`.
3. Generar los artefactos: `cd backend && ./mvnw -DskipTests package` (jar en `backend/target/`) y `cd frontend && npm ci && npm run build` (archivos estáticos en `frontend/dist/frontend/browser`).
4. Ejecutar el jar del backend detrás de un proxy inverso con TLS, exponiendo `/api` al puerto `8187` (o el configurado). Servir el build estático del frontend en el mismo origen o en `RAKVEL_FRONTEND_URL`, reenviando `/api` al backend.
5. Verificar `/actuator/health`, hacer la configuración inicial del administrador en la pantalla de login (el endpoint de setup rechaza cuando ya existe usuario).
6. Configurar backup de PostgreSQL, retención de logs y monitoreo de entregas de webhook. Rotar claves de API y suscripciones de webhook desde Integraciones cuando sea necesario.

## Documentación

- [README en inglés](README.md) · [README em português](README.pt-BR.md)
- [CHANGELOG.md](CHANGELOG.md)
- [SECURITY.md](SECURITY.md)
- [docs/relatorio.md](docs/relatorio.md) — identidad, referencias, decisiones, trazabilidad, QA y ecosistema
- [projeto.json](projeto.json) — metadatos y fingerprint del proyecto
- [LICENSE](LICENSE) — MIT
