# Rakvel

[English](README.md) · **[Português](README.pt-BR.md)** · [Español](README.es.md)

WMS multi-galpão para operadores logísticos 3PL. O Rakvel cobre o caminho inteiro da doca à fatura: recebimento contra ASN com leitura de código de barras e putaway dirigido, estoque por endereço com lote/validade e kardex, separação em ondas com rota em serpentina, packing com etiqueta Code 128/ZPL e expedição, inventário cíclico cego e faturamento 3PL com memória de cálculo linha a linha. Vários galpões, vários depositantes e controle de acesso por papel são aplicados no servidor.

![Sistema Rakvel em 1440 px](capturas/sistema-1440.png)

## Módulos

| Área | O que faz |
|---|---|
| Multi-galpão e endereçamento | Galpões, zonas (recebimento, pulmão, picking, quarentena, expedição, refrigerada), endereços hierárquicos `Galpão-Rua-Prédio-Nível-Posição` (ex.: `SP1-R03-P02-N1-A`) com limites de peso/volume/temperatura, status (livre, ocupado, bloqueado, inventário) e geração em lote por faixa. |
| Depositantes e contratos | Cadastro de clientes 3PL e contratos com tabela tarifária: armazenagem palete-dia e m³-dia, recebimento por unidade/palete, separação por linha/unidade, manuseio/VAS, mínimo mensal e vigência. |
| Catálogo de SKUs | SKUs por depositante com validação de dígito EAN/GTIN, unidade, cubagem, peso, controle de lote/validade, faixa térmica, estoque mínimo e curva ABC calculada. |
| Docas e recebimento (ASN) | Docas por galpão, agendamento de janela com detecção de conflito, ASN com itens previstos, conferência lendo código do SKU + lote + validade + quantidades boas/avariadas; divergências vão para quarentena com motivo; putaway dirigido sugere endereço livre compatível e exige confirmação pela leitura do endereço. |
| Estoque e rastreabilidade | Saldo por endereço/lote/depositante/status (disponível, reservado, quarentena, avariado, bloqueado), transferência interna, bloqueio/desbloqueio de lote (recall), alertas de vencimento FEFO (30/60/90 dias) e kardex completo por SKU/lote. |
| Pedidos, ondas e picking | Pedidos manuais ou via API, formação de ondas por transportadora/janela/prioridade, alocação automática FEFO/FIFO, reserva, rota de separação em serpentina ordenada por rua/prédio/nível, confirmação por leitura de endereço + SKU e tratamento de falta (short pick). |
| Packing e expedição | Conferência do pedido separado, montagem de volumes (peso/dimensões), etiqueta de volume com prévia Code 128 e download ZPL, romaneio por doca/transportadora e despacho que baixa o estoque e fecha o pedido. |
| Inventário cíclico | Campanhas por zona/endereço/curva ABC, contagem cega, recontagem automática quando a divergência excede a tolerância, ajuste aprovado por supervisor com motivo obrigatório e trilha de auditoria. |
| Faturamento 3PL | Cálculo por período e depositante a partir de movimentos reais e ocupação diária (palete-dia/m³-dia, IN, OUT, VAS, mínimo mensal), prévia mostrando a memória de cálculo linha a linha, emissão de fatura, parcelamento de 2 a 12 vezes, pagamentos parciais e saldo em aberto, envio por SMTP. |
| Integrações | OpenAPI v1 (`/api/v1/docs`), chaves de API por depositante com escopos (`asn:write`, `orders:write`, `stock:read`), webhooks de saída assinados com HMAC-SHA256 para `asn.received`, `order.shipped`, `invoice.issued`, `stock.expiring`, reenvio com backoff e log de entregas. |
| Auditoria e busca | Trilha de auditoria de alterações relevantes (quem, quando, antes/depois) e busca global (Ctrl/Cmd+K) por SKU, EAN, endereço, lote, pedido, ASN, depositante e fatura com navegação por teclado. |
| Painel do galpão | Mapa visual de ocupação por elevação de rua (prédios × níveis coloridos por ocupação/status, clique abre o conteúdo do endereço), janelas de doca do dia, fila de recebimento/putaway, ondas em andamento e vencimentos próximos. Indicadores usam apenas dados reais calculados. |
| Portal do depositante | Portal somente leitura para usuários do depositante: apenas o próprio estoque, pedidos e faturas, garantido na API. |

| Recebimento (ASN) | Estoque | Ondas e picking |
|---|---|---|
| <img src="capturas/recebimento-1440.png" alt="Recebimento na doca contra ASN com leitura de código de barras" width="440"> | <img src="capturas/estoque-1440.png" alt="Estoque por endereço com controle de lote e validade" width="440"> | <img src="capturas/ondas-1440.png" alt="Separação em ondas com rota em serpentina" width="440"> |
| <img src="capturas/packing-1440.png" alt="Packing com etiqueta de volume Code 128" width="440"> | <img src="capturas/faturamento-1440.png" alt="Faturamento 3PL com memória de cálculo linha a linha" width="440"> | <img src="capturas/landing-inicial-1440.png" alt="Landing page pública" width="440"> |

| Sistema (390 px) | Landing (390 px) |
|---|---|
| <img src="capturas/sistema-390.png" alt="Sistema em 390 px" width="200"> | <img src="capturas/landing-390.png" alt="Landing em 390 px" width="200"> |

### Papéis (RBAC)

| Papel | Acesso |
|---|---|
| Administrador | Tudo, incluindo galpões, depositantes/contratos, usuários, integrações, auditoria e ajustes. |
| Supervisor de galpão | Operação, aprovação de ajustes de inventário, faturamento e auditoria. |
| Operador | Recebimento, putaway, picking, packing, expedição e movimentações de estoque. |
| Financeiro | Prévia de cálculo, faturas, pagamentos, lançamentos VAS e e-mail. |
| Portal do depositante | Somente leitura do próprio estoque, pedidos e faturas. |

## Arquitetura

- **Backend** — Java 17, Spring Boot 3.5, Maven Wrapper (`backend/mvnw`), Spring Web, Validation, Data JPA, Flyway, Spring Security com JWT stateless e RBAC, Actuator health, springdoc-openapi e Spring Mail. PostgreSQL 16 em produção/desenvolvimento (`docker-compose.yml`, porta do host `55487`), H2 nos testes. API em `/api/v1`. Migração Flyway em `backend/src/main/resources/db/migration/V1__init.sql`.
- **Frontend** — Angular 19 com componentes standalone e signals, TypeScript estrito, rotas lazy, i18n próprio (EN padrão, pt-BR, es — troca por bandeira persistida em `localStorage`), controles próprios (combobox com busca e teclado, calendário/intervalo de datas, campo numérico com passo, interruptor, caixa de seleção, rádio, modal/gaveta acessíveis com foco preso e Esc, toast, menu, tabela com ordenação/paginação e diálogo de confirmação). Ícones de `lucide-angular` mais um ícone próprio de porta-palete. Fontes embutidas localmente via `@fontsource-variable/mona-sans` e `@fontsource-variable/martian-mono` (sem CDN).
- **Linguagem visual** — estrutura porta-palete: piso concreto `#DEDCD6`, superfícies `#FFFFFF`/`#F6F5F2`, tinta `#15181C`/`#545A62`, azul-montante `#1D4270` (trilho de fluxo, mapa de ocupação, títulos de seção), laranja-longarina `#D2561A` (filete ativo, foco, atenção), amarelo-etiqueta `#F2C230` (só em etiquetas de endereço/lote), ok `#2D6A4F`, erro `#A1301F`. Trilho de fluxo superior com as etapas da operação: Entrada › Armazenagem › Saída › Faturamento, seletor de galpão à esquerda, busca Ctrl/Cmd+K e menu do usuário à direita; índice contextual recolhível abaixo; no celular, barra inferior com 4 etapas + busca.
- **Testes** — JUnit 5 + Spring Boot Test + MockMvc em `backend/src/test`; Karma/Jasmine para controles próprios e i18n em `frontend/src/app/**/*.spec.ts`; Playwright E2E em `e2e/journey.spec.ts`.
- **Capturas** — imagens reais geradas por `scripts/capturas.mjs` em `capturas/`.

Estrutura do repositório:

```
backend/            API Spring Boot, Maven Wrapper, migração Flyway, testes
frontend/           aplicação Angular, controles próprios, i18n, testes unitários
e2e/                jornada ponta a ponta em Playwright
scripts/            dev.sh, e2e.sh, capturas.mjs
capturas/           capturas geradas (1440 e 390)
docs/relatorio.md   relatório de identidade, referências, decisões, QA e ecossistema
docker-compose.yml  PostgreSQL 16 (porta do host 55487)
.env.example        variáveis de ambiente documentadas
```

## Requisitos

- Java 17 (OpenJDK 17; sem Maven global — usar `backend/mvnw`).
- Node.js 24 e npm 11.
- Docker com Compose (PostgreSQL 16 na porta do host `55487`).
- Para E2E e capturas: Chromium do Playwright (`npx playwright install chromium` se ainda não instalado).
- Para testes unitários do frontend: Chrome/Chromium disponível para o Karma; definir `CHROME_BIN` se não estiver em caminho padrão.

## Início rápido

```bash
# 1. Banco (porta do host 55487)
docker compose up -d postgres

# 2. Ambiente (opcional: os padrões já coincidem com o docker-compose no desenvolvimento local)
cp .env.example .env

# 3. Backend em http://localhost:8187
cd backend && ./mvnw spring-boot:run

# 4. Frontend em http://localhost:4287 (proxy de /api para 8187)
cd frontend && npm ci && npm start
```

Ou suba a pilha inteira com um comando (após `docker compose` e dependências do frontend instaladas):

```bash
npm ci
npm run dev
```

No primeiro acesso, abrir `http://localhost:4287/login`. Quando ainda não existe usuário, a tela de login exibe o formulário de configuração do administrador (nome, e-mail, senha com pelo menos 8 caracteres). Depois, criar galpões/zonas/endereços, depositantes, contratos e SKUs pela interface ou com o seed de demonstração abaixo. As portas locais previstas são backend `8187` e frontend `4287`; `frontend/proxy.conf.json` encaminha `/api` para o backend.

Para zerar o banco local: `docker compose down -v && docker compose up -d postgres` (o Flyway recria o schema na próxima inicialização do backend).

## Variáveis de ambiente

Copiar `.env.example` para `.env` e ajustar. Nunca commitar `.env`.

| Variável | Padrão | Finalidade |
|---|---|---|
| `RAKVEL_DB_URL` | `jdbc:postgresql://localhost:55487/rakvel` | URL JDBC do PostgreSQL. |
| `RAKVEL_DB_USER` | `rakvel` | Usuário do banco. |
| `RAKVEL_DB_PASSWORD` | `rakvel` | Senha do banco. |
| `RAKVEL_JWT_SECRET` | placeholder só para desenvolvimento | Chave HMAC que assina tokens JWT. **Obrigatória em produção**; usar pelo menos 32 bytes, ex.: `openssl rand -base64 48`. |
| `RAKVEL_JWT_EXPIRATION_HOURS` | `12` | Validade do token em horas. |
| `RAKVEL_SMTP_HOST` | vazio | Host SMTP. Vazio faz o envio de fatura por e-mail falhar com erro honesto na interface. |
| `RAKVEL_SMTP_PORT` | `587` | Porta SMTP. |
| `RAKVEL_SMTP_USER` | vazio | Usuário SMTP (quando definido, habilita autenticação SMTP). |
| `RAKVEL_SMTP_PASS` | vazio | Senha SMTP. |
| `RAKVEL_SMTP_FROM` | `no-reply@rakvel.example` | Endereço remetente. |
| `RAKVEL_SMTP_STARTTLS` | `true` | Habilita STARTTLS. |
| `RAKVEL_PAYMENT_PROVIDER` | `manual` | Provedor de cobrança da fatura: `asaas`, `mercadopago` ou `manual`. |
| `RAKVEL_ASAAS_API_KEY` | vazio | Chave da API Asaas (cabeçalho `access_token`). Sem ela, a cobrança retorna erro visível. |
| `RAKVEL_ASAAS_BASE_URL` | `https://api.asaas.com/v3` | URL base da API Asaas (`POST {base}/payments`). |
| `RAKVEL_MERCADOPAGO_ACCESS_TOKEN` | vazio | Token de acesso Mercado Pago (`Authorization: Bearer ...`). Sem ele, a cobrança retorna erro visível. |
| `RAKVEL_MERCADOPAGO_BASE_URL` | `https://api.mercadopago.com` | URL base da API Mercado Pago (`POST {base}/v1/payments`). |
| `RAKVEL_SEED_DEMO` | `false` | Carrega dados de exemplo (claramente identificados) em banco vazio. Nunca habilitar em produção. |
| `RAKVEL_FRONTEND_URL` | `http://localhost:4287` | Origem permitida no CORS para o frontend. |

Webhooks não usam variável de ambiente: cada assinatura criada em **Integrações** recebe um segredo próprio `whsec_...`, exibido uma única vez e armazenado no banco. Os reenvios usam backoff embutido (1 min, 5 min, 15 min, 60 min; até 5 tentativas) e cada tentativa fica registrada no log de entregas.

Outras variáveis usadas apenas por scripts/testes:

| Variável | Finalidade |
|---|---|
| `BASE_URL` | Sobrescreve a URL base de `scripts/capturas.mjs` (padrão `http://localhost:4287`). |
| `CHROME_BIN` | Caminho do Chrome/Chromium para os testes unitários do frontend (Karma). |

Sem credenciais de SMTP ou de provedor de pagamento, a interface mostra o erro do provedor de forma honesta; no modo `manual`, a ação de cobrança explica que pagamentos recebidos fora do sistema devem ser registrados em **Registrar pagamento**.

## Seed de demonstração (dados de exemplo)

Definir `RAKVEL_SEED_DEMO=true` e iniciar o backend com banco vazio. O seed cria galpão de exemplo (`Galpão Guarulhos (example)`), depositantes/SKUs de exemplo claramente rotulados, ASN/pedido de exemplo, docas e endereços, além de usuários de exemplo:

| Usuário | Senha | Papel |
|---|---|---|
| `admin@rakvel.local` | `admin1234` | Administrador |
| `supervisor@rakvel.local` | `supervisor1234` | Supervisor de galpão |
| `operador@rakvel.local` | `operador1234` | Operador |
| `financeiro@rakvel.local` | `financeiro1234` | Financeiro |
| `depositante@rakvel.local` | `depositante1234` | Portal do depositante |

São contas de exemplo apenas para exploração; todos os fluxos também podem ser criados do zero pela interface.

## Testes

```bash
# Testes de backend (H2)
cd backend && ./mvnw test

# Testes unitários do frontend (controles próprios e i18n; Chrome headless)
cd frontend && npm test

# Build de produção do frontend
cd frontend && npm run build

# E2E completo contra PostgreSQL real + backend 8187 + frontend 4287
bash scripts/e2e.sh
```

`bash scripts/e2e.sh` **apaga e recria o banco `rakvel`** no PostgreSQL do Docker, sobe backend e frontend, roda os 14 testes Playwright e depois regenera as capturas com `scripts/capturas.mjs`. A jornada cobre landing + troca de idioma por bandeira, configuração inicial do administrador, galpão/zonas, geração de endereços em lote, doca, depositante + contrato + SKU, ASN → conferência com lote/validade → putaway, pedido → onda com rota em serpentina → picking, packing com etiqueta Code 128 + despacho, memória de cálculo de faturamento + fatura + pagamento parcial, persistência após recarga, isolamento do portal do depositante e checagem de overflow em 390px.

Para regenerar somente as capturas (com a pilha rodando e os dados já criados pelo E2E ou pela interface): `npm run capturas`. As imagens gravadas em `capturas/` são `landing-inicial-1440.png`, `sistema-1440.png`, `sistema-390.png`, `landing-390.png`, `recebimento-1440.png`, `ondas-1440.png`, `packing-1440.png`, `faturamento-1440.png` e `estoque-1440.png`.

Os testes de backend cobrem putaway dirigido (faixa térmica, capacidade, confirmação por leitura), conflito de janela de doca, alocação FEFO/FIFO e bloqueio de lote, rota em serpentina, contagem cega com recontagem e aprovação, faturamento com mínimo mensal e VAS, parcelas e pagamentos parciais, assinatura HMAC, Code 128 e RBAC/isolamento de depositante.

## API e webhooks

- Referência interativa: `/swagger-ui.html`; documento OpenAPI: `/api/v1/docs` (ex.: `http://localhost:8187/api/v1/docs`). Health: `/actuator/health`.
- Autenticação: JWT obtido em `POST /api/v1/auth/login` (`Authorization: Bearer <token>`). Primeiro administrador: `POST /api/v1/auth/setup` enquanto não existe usuário.
- Chaves de integração: criar em **Integrações** (Administrador) para um depositante e os escopos escolhidos. A chave completa (`rkvl_...`) aparece uma única vez. Enviar no cabeçalho `X-API-Key`; a chave age apenas sobre os dados e escopos do próprio depositante.

Endpoints de integração com chave de API:

| Método | Caminho | Escopo | Corpo (JSON) |
|---|---|---|---|
| `POST` | `/api/v1/integration/asns` | `asn:write` | `{"warehouseId":1,"carrierName":"Carrier","expectedAt":"2026-12-23T10:00:00Z","reference":"PO-1","items":[{"skuId":1,"expectedQty":10}]}` |
| `POST` | `/api/v1/integration/orders` | `orders:write` | `{"warehouseId":1,"carrierName":"Carrier","priority":"NORMAL","shipWindow":"2026-12-24T10:00:00Z","items":[{"skuId":1,"qty":5}]}` |
| `GET` | `/api/v1/integration/stock` | `stock:read` | — |

`depositorId` é opcional para chamadas com chave de API (usa o depositante da chave) e obrigatório para chamadas com JWT de equipe. Exemplo:

```bash
curl -X POST http://localhost:8187/api/v1/integration/orders \
  -H "X-API-Key: rkvl_xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx" \
  -H "Content-Type: application/json" \
  -d '{"warehouseId":1,"carrierName":"Carrier","items":[{"skuId":1,"qty":5}]}'
```

### Eventos de webhook e verificação HMAC

As assinaturas são criadas em **Integrações** (Administrador) com URL de destino, depositante e um ou mais eventos. Eventos entregues: `asn.received`, `order.shipped`, `invoice.issued`, `stock.expiring`.

Cada entrega é um `POST` com corpo JSON e cabeçalhos:

```
X-Rakvel-Event: order.shipped
X-Rakvel-Timestamp: 1790000000
X-Rakvel-Signature: sha256=<hex>
```

A assinatura é `HMAC-SHA256(secret, timestamp + "." + rawBody)` em hexadecimal, onde `secret` é o `whsec_...` da assinatura e `rawBody` é o corpo exato da requisição. Verificar antes de interpretar/confiar no evento e rejeitar timestamps fora de uma tolerância curta:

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

Entregas com falha (não-2xx ou erro de rede) são reenviadas com backoff (1 min, 5 min, 15 min, 60 min) até 5 tentativas e aparecem no log de entregas com status, tentativas, última resposta e assinatura.

## Comportamento de pagamento e e-mail

- `RAKVEL_PAYMENT_PROVIDER=manual` (padrão) — a cobrança retorna orientação manual; pagamentos recebidos são registrados na gaveta da fatura (**Registrar pagamento**) com método e observação opcional. Pagamentos parciais reduzem o saldo em aberto e atualizam o status das parcelas (`PENDING`, `PARTIAL`, `PAID`).
- `asaas` — chama `POST {RAKVEL_ASAAS_BASE_URL}/payments` com `access_token`; exige `RAKVEL_ASAAS_API_KEY`.
- `mercadopago` — chama `POST {RAKVEL_MERCADOPAGO_BASE_URL}/v1/payments` com `Authorization: Bearer <token>`; exige `RAKVEL_MERCADOPAGO_ACCESS_TOKEN`.
- Credenciais ausentes ou rejeição do provedor aparecem como toast de erro visível na interface.
- O e-mail de fatura usa `RAKVEL_SMTP_*`. Sem `RAKVEL_SMTP_HOST`, a ação de envio retorna erro claro explicando quais configurações faltam.

## Checklist de implantação em produção (documentado, não executado)

1. Provisionar PostgreSQL 16 (gerenciado ou contêiner) e criar banco/usuário dedicados; o Flyway aplica o schema ao iniciar o backend.
2. Definir o ambiente de produção: `RAKVEL_DB_*`, `RAKVEL_JWT_SECRET` forte (≥32 bytes, guardado em gerenciador de segredos), `RAKVEL_FRONTEND_URL` apontando para a origem pública HTTPS, `RAKVEL_SMTP_*` e as chaves do provedor de pagamento escolhido. Manter `RAKVEL_SEED_DEMO=false`.
3. Gerar os artefatos: `cd backend && ./mvnw -DskipTests package` (jar em `backend/target/`) e `cd frontend && npm ci && npm run build` (arquivos estáticos em `frontend/dist/frontend/browser`).
4. Rodar o jar do backend atrás de proxy reverso com TLS, expondo `/api` para a porta `8187` (ou porta configurada). Servir o build estático do frontend na mesma origem ou em `RAKVEL_FRONTEND_URL`, encaminhando `/api` ao backend.
5. Verificar `/actuator/health`, fazer a configuração inicial do administrador pela tela de login (o endpoint de setup recusa quando já existe usuário).
6. Configurar backup do PostgreSQL, retenção de logs e monitoramento das entregas de webhook. Rotacionar chaves de API e assinaturas de webhook pela tela de Integrações quando necessário.

## Documentação

- [README em inglês](README.md) · [README en español](README.es.md)
- [CHANGELOG.md](CHANGELOG.md)
- [SECURITY.md](SECURITY.md)
- [docs/relatorio.md](docs/relatorio.md) — identidade, referências, decisões, rastreabilidade, QA e ecossistema
- [projeto.json](projeto.json) — metadados e fingerprint do projeto
- [LICENSE](LICENSE) — MIT
