# Rakvel — relatório de construção

Data: 22/12/2026 · Branch: `construcao` · Repositório: `~/projetos-nvme/rakvel` · Produto: WMS multi-galpão para operadores logísticos 3PL.

## 1. Diagnóstico do estado inicial

O repositório partiu de uma base funcional em dois blocos (backend Spring Boot + frontend Angular) com a jornada E2E ainda instável. A inspeção da base e a execução da suíte apontaram os seguintes defeitos reais, todos corrigidos antes do fechamento:

| Problema observado | Causa raiz | Correção |
|---|---|---|
| Painel do galpão abria em erro / indicadores zerados mesmo com estoque | `WarehouseStore.load()` era chamado no bootstrap sem token (401) e não recarregado após login; o painel não aguardava a carga | Carregar galpões somente quando autenticado e fora do portal; recarregar no login e aguardar no `DashboardComponent` |
| Estoque reservado ficava disponível após expedição | `StockService.ship` reduzia primeiro o saldo `AVAILABLE` do endereço/lote e deixava o `RESERVED` para trás | `reduceAt` passou a priorizar o saldo `RESERVED` em movimentos de saída |
| Conferência de ASN sem linhas do recibo | a tela não carregava os volumes/linhas retornados pelo recibo | `asns.component` passou a carregar as linhas após o início da conferência |
| Campo numérico reformatava enquanto o usuário digitava e não aceitava vírgula | implementação anterior baseada em `input` numérico com formatação imediata | `NumberFieldComponent` reescrito com signal de texto, formatação só no blur, vírgula decimal e limites |
| Modal de pedido e drawer de ondas sobrepostos; preview de etiqueta atrás do modal | dois overlays abertos ao mesmo tempo e gaveta sem fechar o contexto anterior | ordenação de abertura: fechar drawer antes do pick; ocultar modal do pedido durante a prévia da etiqueta |
| Landing com overflow horizontal em 390px | `.api-section` com largura fixa e snippet sem quebra | largura `calc(100% - 56px)` e quebra do snippet no mobile |
| Avisos de build no Angular (`NG8107`, import sem uso) | optional chains desnecessários e `DrawerComponent` importado sem uso | tipos e imports ajustados; build final sem avisos |
| Seed de demonstração não carregava mesmo com `RAKVEL_SEED_DEMO=true` | classe anotada com `@Profile("demo-seed")`, perfil nunca ativado pela propriedade | troca por `@ConditionalOnProperty(prefix="rakvel", name="seed-demo", havingValue="true")` |
| Idioma inicial variava com o navegador, contrariando EN como padrão | `I18nService.initial()` consultava `navigator.language` | EN como padrão; pt-BR e es apenas por escolha persistida da bandeira |
| Textos do portal em primeira pessoa ("My stock", "Meu estoque", "Mi stock") | rótulos herdados da primeira versão | copy neutra ("Depositor portal", "Stock balances", "Portal do depositante", "Saldos de estoque") |
| API externa exigia `depositorId` no ASN mesmo com chave de API vinculada | validação `@NotNull` no DTO de entrada | `depositorId` opcional para chamadas com chave; o depositante da chave é usado e o JWT de equipe continua obrigado a informar |
| Cobrança Mercado Pago apontava para `/payments` | mesmo caminho do Asaas | provedor `mercadopago` usa `/v1/payments` |

A entrega final tem a suíte E2E completa verde (14/14), 24 testes unitários de frontend (24/24), 21 testes de backend (21/21) e build de produção do frontend sem avisos.

## 2. Referências de categoria e referência nova

Referências de categoria avaliadas (padrões extraídos, sem cópia de interface): **Manhattan Active WM** (trilho de fluxo operacional e painel de ocupação), **Infor WMS / Körber** (endereçamento hierárquico e tarefas dirigidas), **ShipHero** (ciclo pedido → onda → packing), **Logiwa** (visão 3PL por depositante), **Extensiv 3PL Warehouse Manager** (contratos, tabela tarifária e faturamento), **Senior WMS** e **Lincros** (operações multi-depósito e expedição no contexto brasileiro).

Referências novas registradas em `projeto.json`:

- **60fps.design** — padrão de microinteração *stagger/reveal* aplicado ao preenchimento do mapa de ocupação por `scaleY` em cascata leve; transições adaptadas de `transitions.dev` aos tokens do sistema.
- **navbar.gallery** — anatomia de trilho segmentado com chevrons finos entre etapas, adotada no trilho de fluxo superior azul-montante.
- **landingfolio.com** — composição de landing de produto operacional: um protagonista, seção de etapas, prova de cobrança, integrações e FAQ, com CTA único.
- **styles.refero.design** — calibração de tokens para produto logístico (contraste, densidade tabular e containment).

Os padrões foram traduzidos para a identidade própria do Rakvel: nenhuma paleta, fonte, grade ou estrutura de navegação de produto vizinho foi copiada. O fingerprint das 6 dimensões está registrado em `projeto.json` com comparação de 6/6 contra Selpa, Trunva, Krevta, Pevra, Bancada, Zevra, Snipa e Dreviro.

## 3. Identidade e ícone

- **Conceito** — estrutura porta-palete: montantes azul-aço, longarinas laranja, etiqueta de endereço amarela. Forma retangular de etiqueta/porta-etiqueta com faixa de código em monoespaçada, raio 2–4, sem pílula, sem sombra decorativa e sem cartões SaaS clarinhos repetidos.
- **Paleta** — piso concreto `#DEDCD6`, superfícies `#FFFFFF`/`#F6F5F2`, tinta `#15181C`/`#545A62`, azul-montante `#1D4270` (trilho, mapa de ocupação, títulos), laranja-longarina `#D2561A` (filete ativo, foco, atenção — nunca bloco grande), amarelo-etiqueta `#F2C230` (restrito a etiquetas de endereço/lote), ok `#2D6A4F`, erro `#A1301F`. Botão primário neutro escuro com um CTA por tela.
- **Tipografia** — Mona Sans Variable (display até 600 e interface) e Martian Mono Variable (endereços, SKUs, lotes, códigos e números tabulares), ambas embutidas via `@fontsource-variable`, sem CDN.
- **Navegação** — trilho de fluxo superior em azul-montante com Entrada › Armazenagem › Saída › Faturamento separados por chevrons; seletor de galpão em etiqueta amarela à esquerda; busca Ctrl/Cmd+K e menu do usuário à direita; índice contextual estreito e recolhível abaixo do trilho. No celular, barra inferior com 4 etapas + busca e índice em folha deslizante.
- **Movimento** — apenas `transform` e `opacity`, 150–280 ms, com `prefers-reduced-motion` respeitado (landing estática e ocupação sem cascata).
- **Ícone próprio** — SVG de quadro porta-palete em dois montantes azul-aço e três longarinas, com uma posição destacada em laranja, usado no logotipo e no favicon; demais ícones de tela são do pacote `lucide-angular`.
- **Landing** — protagonista único: elevação de uma rua porta-palete onde o palete recebido na doca percorre o putaway dirigido até a posição sugerida (`SP1-R03-P02-N2-A`); seções de fluxo, memória de cálculo (valores ilustrativos identificados como tal, vindos de cada contrato), API/webhooks, FAQ e CTA único "Abrir o Rakvel". Capa em EN por padrão, com troca por bandeira (SVG próprio) para pt-BR e es, persistida.

## 4. Matriz de funcionalidades

| Módulo | Entregue | Evidência |
|---|---|---|
| Multi-galpão e endereçamento | galpões, zonas tipadas, endereços hierárquicos `SP1-R03-P02-N1-A`, limites de peso/volume/temperatura, status e geração em lote | `MasterController`, `locations.component.ts`, E2E testes 3–4, captura `estoque-1440` / `sistema-1440` |
| Depositantes e contratos | cadastro, contrato com vigência, mínimo mensal e tabela tarifária (palete-dia, m³-dia, recebimento, separação por linha/unidade, VAS) | `MasterController`, `depositors.component.ts`, E2E teste 6 |
| Catálogo de SKUs | EAN com validação de dígito, cubagem, peso, lote/validade, faixa térmica, estoque mínimo, curva ABC | `SkuEntity`, `EanValidator`, `AbcService`, E2E teste 6 |
| Docas e recebimento | docas, janelas sem conflito, ASN, conferência por leitura com lote/validade/divergência para quarentena, putaway dirigido com confirmação pela leitura | `DockAppointmentTest`, `PutawayTest`, E2E testes 5, 7, 8, captura `recebimento-1440` |
| Estoque e rastreabilidade | saldo por endereço/lote/status, transferência, bloqueio de lote, alertas FEFO 30/60/90, kardex | `StockService`, `StockController`, `stock.component.ts`, E2E teste 12, captura `estoque-1440` |
| Pedidos, ondas e picking | pedidos manuais/API, ondas, alocação FEFO/FIFO, reserva, rota serpentina, confirmação endereço + SKU, short pick | `WaveAllocationTest`, `PickService`, `waves.component.ts`, E2E teste 9, captura `ondas-1440` |
| Packing e expedição | volumes, etiqueta Code 128 + ZPL, romaneio, despacho com baixa de estoque | `Code128Test`, `OutboundController`, `packing.component.ts`, E2E teste 10, captura `packing-1440` |
| Inventário cíclico | campanhas, contagem cega, recontagem automática, ajuste aprovado com motivo | `CountTest`, `inventory.component.ts` |
| Faturamento 3PL | prévia com memória linha a linha, mínimo mensal, VAS, fatura, 2–12 parcelas, pagamento parcial, tempo/status de parcelas, envio SMTP | `BillingTest`, `EmailService`, E2E teste 11, captura `faturamento-1440` |
| Integrações | OpenAPI em `/api/v1/docs`, chaves de API com escopos, webhooks HMAC-SHA256 com timestamp, backoff e log de entregas | `IntegrationController`, `ExternalApiController`, `HmacServiceTest`, `WebhookService` |
| Auditoria e busca | trilha de auditoria (quem/quando/antes/depois) e busca global Ctrl/Cmd+K | `AuditService`, `SearchService`, `search` no frontend |
| Painel do galpão | mapa de ocupação por elevação, docas do dia, filas de recebimento/putaway, ondas e vencimentos com dados reais | `DashboardService`, `dashboard.component.ts`, capturas `sistema-1440` e `sistema-390` |
| Portal do depositante | somente leitura do próprio estoque, pedidos e faturas | `portal-*.component.ts`, `RbacIsolationTest`, E2E teste 13 |
| Idiomas e controles próprios | EN/pt-BR/es por bandeira, controles próprios sem `select`/`date`/`number`/`checkbox`/`radio` nativos e sem `alert`/`confirm`/`prompt` | `i18n.spec.ts`, `controls.spec.ts`, `combo.spec.ts`, `calendar.spec.ts`, varredura de templates |

## 5. Matriz de rastreabilidade

| Requisito do pedido | Implementação | Verificação |
|---|---|---|
| Endereço em lote e legível | `MasterController` geração por rua/prédio/nível/posição | E2E teste 4; `PutawayTest` usa endereços gerados |
| Janela de doca sem conflito | `ReceivingService.schedule` / `DockAppointmentTest` | 2 testes de backend |
| Putaway dirigido (zona, faixa térmica, capacidade, mesmo SKU/lote) | `PutawayService`, parser de 5/6 partes, `PutawayTest` | 3 testes de backend; E2E testes 7–8 |
| FEFO/FIFO e bloqueio de lote | `WaveService`, `LotBlock` em `StockService` | `WaveAllocationTest` (4 testes) |
| Rota serpentina | `WaveService` ordena por rua/prédio/nível | `WaveAllocationTest`; E2E teste 9 |
| Falta em picking | `PickService.confirm` com motivo e liberação de reserva | `PickService`, fluxo de UI |
| Etiqueta Code 128 e ZPL | `Code128`, `OutboundController.volumeLabel`, `packing.component.ts` | `Code128Test`; E2E teste 10 |
| Contagem cega + recontagem + aprovação | `CountService` / `CountTest` | 2 testes de backend |
| Faturamento com mínimo e VAS | `BillingService` / `BillingTest` | 5 testes de backend; E2E teste 11 |
| Parcelas e pagamento parcial | `InvoiceService` / `BillingTest` | E2E teste 11 e captura de faturamento |
| Provedor de pagamento por env e modo manual honesto | `PaymentGateway`, `.env.example` | E2E teste 11 (modo manual); testes de UI |
| SMTP por env com erro honesto | `EmailService`, endpoint `email/status` | UI de fatura; configuração documentada |
| API v1 + chaves com escopo | `ExternalApiController`, `IntegrationController` | OpenAPI, RBAC por escopo |
| Webhook HMAC-SHA256 com timestamp e reenvio | `WebhookService`, `HmacService` | `HmacServiceTest`; log de entregas na UI |
| RBAC e isolamento do depositante | `SecurityConfig`, filtros, `resolveDepositor` | `RbacIsolationTest`; E2E teste 13 |
| Busca global e auditoria | `SearchController`, `AuditController` | UI e API |
| Landing e troca de idioma | `landing.component.ts`, `flags.ts`, `i18n.service.ts` | E2E teste 1; `i18n.spec.ts` |
| Mobile 390 sem overflow | CSS responsivo, barra inferior | E2E teste 14; capturas 390 |
| Build limpo e testes | `npm run build`, `ng test`, `./mvnw test` | executados sem erro/aviso |

## 6. Decisões e porquês

1. **Trilho de fluxo em vez de sidebar** — a operação 3PL é sequencial (entrada → armazenagem → saída → faturamento); o trilho horizontal comunica a ordem e libera largura para tabelas densas, além de diferenciar o Rakvel dos vizinhos de sidebar. No celular vira barra inferior de 4 etapas com índice em folha.
2. **Fingerprint registrado antes do desenho** — o registro em `projeto.json` garantiu ≥4/6 de diferença contra cada sistema comparável; a paleta concreto/azul-montante/laranja-filete e a tipografia Mona Sans + Martian Mono foram mantidas dentro do conceito porta-palete.
3. **Controles 100% próprios** — select, date, number, checkbox, radio, alert, confirm e prompt nativos foram substituídos por componentes próprios acessíveis com teclado, foco preso em modal/gaveta, Esc e retorno de foco; os testes unitários cobrem número, switch, check, radio, combobox e calendário.
4. **EN como padrão e troca persistida** — o requisito define EN como padrão; a escolha por bandeira grava `rakvel.lang` e é restaurada em recargas. Os três dicionários têm o mesmo conjunto de chaves (verificado em teste).
5. **Seed de demonstração desligado e condicionado** — `RAKVEL_SEED_DEMO=false` por padrão; quando habilitado em banco vazio, carrega dados rotulados como exemplo (`(sample)`) e contas de exemplo, sem prejudicar a criação do zero pela interface.
6. **Sem credenciais, erro honesto** — SMTP sem `RAKVEL_SMTP_HOST` e provedor sem chave falham com mensagem visível na interface; o modo `manual` registra pagamentos recebidos fora do sistema. Nenhum dublê é usado em produção.
7. **Chaves de API e webhooks com segredo único** — chaves `rkvl_...` e segredos `whsec_...` aparecem uma única vez; chaves são guardadas como hash SHA-256 e vinculadas ao depositante, impedindo acesso cruzado mesmo que o corpo da requisição minta outro depositante.
8. **Estoque de saída consome reservado antes de disponível** — corrige divergência entre reserva de onda e baixa de expedição, mantendo o kardex coerente.
9. **E2E reseta o banco** — `scripts/e2e.sh` recria o schema via Flyway e percorre a jornada inteira criando os dados pela própria interface, garantindo que nada dependa de estado manual; o script também regenera as capturas reais.
10. **`projeto.json` e relatório no padrão do portfólio** — metadados, paleta, fontes, forma, navegação, anti-padrão, fingerprint e comparação com vizinhos foram mantidos; este relatório cobre diagnóstico, referências, matrizes, decisões, fechamento, integrações, QA, nome e pendências.

## 7. Fechamento sistêmico (evidência)

A jornada coberta pelo E2E (`e2e/journey.spec.ts`, 14 testes seriais) cria tudo pela interface e encadeia:

1. Landing em EN, troca para pt-BR por bandeira, para es e retorno a EN, sem overflow em 1440.
2. Primeiro acesso: formulário de configuração do administrador e entrada no painel.
3. Criação de galpão `SP1` e 5 zonas; geração em lote de endereços `RSD` e `REC`; criação da doca `D1`.
4. Depositante, contrato com tabela tarifária e SKU com SKU/EAN.
5. ASN `ASN-000001` → conferência com leitura de SKU, lote `L1`, validade e quantidade → fechamento → putaway confirmado pela leitura do endereço sugerido.
6. Pedido `ORD-000001` → onda com alocação FEFO e rota serpentina → confirmação de coleta lendo endereço + SKU.
7. Packing com volume e etiqueta Code 128 em prévia → envio para expedição → despacho.
8. Prévia de faturamento com memória de cálculo → emissão de fatura → gaveta de fatura → pagamento parcial → ação de cobrança no modo manual com mensagem honesta.
9. Recarga da página e persistência do saldo em estoque.
10. Criação de usuário do portal do depositante e login → vê apenas o próprio estoque; menu sem administração.
11. Checagem de overflow horizontal em 390px na landing e no login.

As capturas em `capturas/` (1440 e 390) foram regeneradas pelo próprio script após a jornada e inspecionadas: landing EN, painel com mapa de ocupação real (R01, prédios P01–P04, níveis N1–N3, 6,7% de ocupação), docas, ondas, packing, faturamento com memória de cálculo e estoque com saldo REAL `40 AVAILABLE` em `SP1-RSD-R01-P01-N1-A`, lote `L1`, validade `2027-06-15`, alertas FEFO.

## 8. Integrações do ecossistema (avaliação)

O Rakvel já expõe API v1 autenticada por chave (`X-API-Key`, escopos `asn:write`, `orders:write`, `stock:read`) e webhooks de saída assinados; nenhuma integração abaixo está implementada neste repositório, são candidatas para issue futura seguindo o contrato comum do portfólio:

| Sistema | Papel | Integração candidata com o Rakvel | Eventos/dados |
|---|---|---|---|
| **Rodek** (entregas) | transportadora/entregas | Rakvel envia romaneio/volume e evento `order.shipped` ao Rodek; Rodek devolve status de coleta/entrega para a expedição | saída: `order.shipped`, volumes e manifesto; entrada: status de entrega |
| **Trunva** (frete/despacho) | cotação e despacho | Rakvel consulta frete no fechamento do pedido e recebe a transportadora escolhida; opcionalmente empurra o pedido para despacho | saída: pedido/itens/peso/volume; entrada: transportadora, janela e rastreio |
| **Selpa** (pedidos de loja) | canal de vendas | `pedido.criado` no Selpa cria pedido de saída no Rakvel via `POST /api/v1/integration/orders`; Rakvel publica `order.shipped` com volumes/rastreio de volta | entrada: pedido do cliente; saída: status de separação/expedição |
| **Bipra** (PDV) | frente de caixa | venda no PDV consulta saldo/gera reserva ou pedido de reposição/transferência no Rakvel; Rakvel informa disponibilidade e ponto de reposição | entrada: venda/consumo; saída: saldo por SKU/depositante |

Sobreposição a decidir antes de integrar: Trunva e Rodek podem ambos receber dados de despacho; o Rakvel deve continuar operando sozinho sem nenhum deles, com a API v1 e os webhooks já disponíveis como contrato estável.

## 9. QA com escopo

**Executado nesta entrega (22/12/2026):**

- `cd backend && ./mvnw test` — 21 testes, 0 falhas, 0 erros (`RbacIsolationTest`, `BillingTest`, `Code128Test`, `DockAppointmentTest`, `PutawayTest`, `HmacServiceTest`, `CountTest`, `WaveAllocationTest`).
- `cd frontend && npm test` (Karma/Jasmine, Chrome headless) — 24 testes, 24 sucessos (`controls.spec.ts`, `combo.spec.ts`, `calendar.spec.ts`, `i18n.spec.ts`).
- `cd frontend && npm run build` — build de produção concluído sem avisos nem erros.
- `bash scripts/e2e.sh` — PostgreSQL 16 do Docker recriado, backend 8187 e frontend 4287 no ar, 14/14 testes Playwright aprovados, capturas regeneradas.
- Inspeção visual das 9 capturas em `capturas/`: `landing-inicial-1440`, `landing-390`, `sistema-1440`, `sistema-390`, `recebimento-1440`, `ondas-1440`, `packing-1440`, `faturamento-1440`, `estoque-1440`.

**Escopo coberto:** backend (regras de negócio, API, RBAC, HMAC), frontend (controles próprios, i18n, build de produção), jornada E2E completa com dado criado no teste, verificação de overflow em 390px, inspeção visual em 1440 e 390.

**Fora do escopo verificado:** carga/performance e concorrência sob volume; auditoria automática de acessibilidade (WCAG por ferramenta dedicada); navegadores além do Chromium; envio real de e-mail SMTP, cobrança real em Asaas/Mercado Pago, entrega de webhook a URL externa e impressão física em impressora ZPL (todos dependem de credenciais/equipamento e não geraram gasto).

## 10. Nome avaliado

**Rakvel** foi mantido conforme decisão prévia registrada em `projeto.json`: nome curto, cunhado, pronunciável em pt-BR/EN/es, sem ataque ou semelhança sonora com sistemas do portfólio. Consulta registrada: `rakvel.com.br` aparentemente livre em RDAP na avaliação; `rakvel.com` registrado por terceiro; INPI não verificado; nenhum domínio registrado e nenhum gasto realizado. Busca por software homônimo não indicou produto estabelecido com o nome exato.

## 11. Pendências honestas

- INPI não verificado; domínio não registrado (depende de decisão e gasto futuros).
- Credenciais reais de SMTP, Asaas e Mercado Pago não foram exercitadas; os fluxos sem credencial mostram erro honesto e o modo manual foi validado no E2E. A resposta real dos provedores pode exigir ajuste fino de payload quando as chaves forem configuradas.
- Entrega de webhook para endpoint externo real não foi exercitada no E2E; a assinatura HMAC e o timestamp são cobertos por teste de unidade, e o log de entregas existe na tela de Integrações.
- Impressão física ZPL e leitor USB real não foram testados em hardware; a entrada por leitura usa campo de texto com foco compatível com leitor de código de barras e o ZPL é gerado para download.
- Testes de carga, acessibilidade automatizada e navegadores além do Chromium não foram executados.
- A memória de cálculo da landing é ilustrativa e está rotulada como tal; os valores reais vêm do contrato e dos movimentos na tela de faturamento.
- O deploy em produção está documentado nos READMEs (checklist) e não foi executado, assim como não houve push para `main` nem force push.

## 12. Entregáveis

- `backend/` — API Spring Boot 3.5, Maven Wrapper, Flyway, testes.
- `frontend/` — Angular 19, controles próprios, i18n, testes unitários, build limpo.
- `e2e/journey.spec.ts` + `playwright.config.ts` — 14 testes ponta a ponta.
- `scripts/dev.sh`, `scripts/e2e.sh`, `scripts/capturas.mjs` + `package.json` na raiz.
- `capturas/` — 9 capturas reais em 1440 e 390.
- `docker-compose.yml` (PostgreSQL 16 na porta 55487) e `.env.example` documentado.
- `README.md` (EN), `README.pt-BR.md`, `README.es.md`, `CHANGELOG.md`, `LICENSE` (MIT), `SECURITY.md`.
- `projeto.json` (metadados e fingerprint) e este `docs/relatorio.md`.
