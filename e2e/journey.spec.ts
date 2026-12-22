import { test, expect, Page, chromium } from '@playwright/test';
import { toIso, addMonths } from './helpers/date';

const ADMIN = { email: 'admin@e2e.local', password: 'admin-e2e-pass' };
const PORTAL = { email: 'portal@e2e.local', password: 'portal-e2e-pass' };
const DEPOSITOR_NAME = 'Depositor E2E';
const SKU_CODE = 'E2E-SKU-1';
const LOT = 'L1';
const CARRIER = 'E2E Carrier';

/** Open dialog/drawer takes precedence over the page behind it. */
async function activeScope(page: Page) {
  if (await page.locator('.modal').count() > 0) return page.locator('.modal').last();
  if (await page.locator('.drawer').count() > 0) return page.locator('.drawer').last();
  return page.locator('body');
}

function escapeRegex(s: string) {
  return s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

async function fieldByLabel(page: Page, label: string, index = 0) {
  const scope = await activeScope(page);
  const exact = new RegExp(`^\\s*${escapeRegex(label)}\\s*$`);
  return scope.locator('.field')
    .filter({ has: page.locator('label', { hasText: exact }) })
    .nth(index);
}

async function fillField(page: Page, label: string, value: string, index = 0) {
  const field = await fieldByLabel(page, label, index);
  await field.locator('input').first().fill(value);
}

async function comboPick(page: Page, label: string, optionText: string, index = 0) {
  const field = await fieldByLabel(page, label, index);
  await field.locator('.combo-box').click();
  await field.locator('.combo-item', { hasText: optionText }).first().click();
}

async function clickPrimary(page: Page, text?: string) {
  const scope = await activeScope(page);
  const btn = text
    ? scope.locator('button.btn-primary', { hasText: text }).first()
    : scope.locator('button.btn-primary').first();
  await btn.click();
}

async function pickCalendarDay(page: Page, monthsAhead: number, day: number) {
  for (let i = 0; i < monthsAhead; i++) {
    await page.locator('.cal-head button').nth(1).click();
  }
  await page.locator('.cal-day:not(.muted)', { hasText: new RegExp(`^${day}$`) }).first().click();
}

test.describe.serial('Rakvel end-to-end journey', () => {

  let page: Page;

  test.beforeAll(async ({ browser }) => {
    const context = await browser.newContext({ viewport: { width: 1440, height: 900 } });
    page = await context.newPage();
  });

  test('landing renders and switches languages by flag', async () => {
    await page.goto('/');
    await expect(page.locator('h1')).toContainText('Run several warehouses');
    // pt-BR by flag
    await page.locator('.flag-btn').nth(1).click();
    await expect(page.locator('h1')).toContainText('Opere vários galpões');
    // es
    await page.locator('.flag-btn').nth(2).click();
    await expect(page.locator('h1')).toContainText('Opere varios almacenes');
    // back to EN
    await page.locator('.flag-btn').nth(0).click();
    await expect(page.locator('h1')).toContainText('Run several warehouses');
    // no horizontal overflow at 1440
    const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
    expect(overflow).toBeLessThanOrEqual(2);
  });

  test('first run: setup administrator and reach the panel', async () => {
    await page.goto('/login');
    await fillField(page, 'Full name', 'E2E Admin');
    await fillField(page, 'E-mail', ADMIN.email);
    await fillField(page, 'Password', ADMIN.password);
    await clickPrimary(page);
    await page.waitForURL('**/dashboard');
    await expect(page.locator('h1')).toHaveText(/Warehouse panel|Painel do galpão/);
  });

  test('warehouse + zones created through the interface', async () => {
    await page.locator('button.rail-user').click();
    await page.locator('.menu-item', { hasText: /Warehouses and zones|Galpões e zonas/ }).click();
    await page.waitForTimeout(600);
    // warehouse card = first .label-card on the page
    const warehouseCard = page.locator('.label-card').first();
    await warehouseCard.locator('.field').filter({ hasText: 'Warehouse code' }).locator('input').fill('SP1');
    await warehouseCard.locator('.field').filter({ hasText: 'Warehouse name' }).locator('input').fill('E2E Warehouse');
    await warehouseCard.locator('button.btn-primary').click();
    await expect(page.locator('.wh-list li', { hasText: 'SP1' }).first()).toBeVisible({ timeout: 10000 });

    const zonesCard = page.locator('.label-card').nth(1);
    const zones = [
      ['REC', 'Receiving', 'Receiving'],
      ['RSD', 'Reserve', 'Reserve'],
      ['PCK', 'Picking', 'Picking'],
      ['QRT', 'Quarantine', 'Quarantine'],
      ['EXP', 'Expedition', 'Expedition'],
    ];
    for (const [code, name, type] of zones) {
      await zonesCard.locator('.field').filter({ hasText: 'Zone code' }).locator('input').fill(code);
      await zonesCard.locator('.field').filter({ hasText: 'Zone name' }).locator('input').fill(name);
      // zone type combobox
      await zonesCard.locator('.combo-box').click();
      await page.locator('.combo-item', { hasText: type }).first().click();
      await zonesCard.locator('button.btn-primary').click();
      await expect(zonesCard.locator('.wh-list li', { hasText: code }).first()).toBeVisible({ timeout: 10000 });
    }
  });

  test('addresses generated in batch', async () => {
    await page.locator('button.rail-user').click();
    // open the index via segment navigation: Storage → Addresses
    await page.locator('.rail-item', { hasText: /Storage|Armazenagem/ }).first().click();
    await page.locator('.index-item', { hasText: /Addresses|Endereços/ }).click();
    // RSD storage addresses + one REC staging address
    for (const [zone, buildings] of [['RSD', '4'], ['REC', '1']] as const) {
      await page.locator('button', { hasText: /Generate in batch|Gerar em lote/ }).click();
      await expect(page.locator('.modal')).toBeVisible();
      await comboPick(page, 'Zone', zone);
      await fillField(page, 'Streets', '1');
      await fillField(page, 'Buildings per street', buildings);
      await fillField(page, 'Levels per building', '3');
      await fillField(page, 'Positions (letters)', 'A');
      await fillField(page, 'Max weight (kg)', '1200');
      await fillField(page, 'Max volume (m³)', '2.4');
      await page.locator('.modal button.btn-primary', { hasText: /Generate in batch|Gerar em lote/ }).click();
      await expect(page.locator('.toast').first()).toBeVisible({ timeout: 10000 });
      await page.waitForTimeout(400);
    }
  });

  test('dock created', async () => {
    await page.locator('.rail-item', { hasText: /Inbound|Entrada/ }).first().click();
    await page.locator('.index-item', { hasText: /Docks|Docas/ }).click();
    await page.locator('button', { hasText: /Create dock|Criar doca/ }).first().click();
    await expect(page.locator('.modal')).toBeVisible();
    await fillField(page, 'Dock code', 'D1');
    await fillField(page, 'Dock name', 'Receiving dock');
    await clickPrimary(page, /Create|Criar/);
    await expect(page.locator('td', { hasText: 'D1' }).first()).toBeVisible();
  });

  test('depositor + contract + SKU registered', async () => {
    await page.locator('button.rail-user').click();
    await page.locator('.menu-item', { hasText: /Depositants|Depositantes/ }).click();
    await page.locator('button', { hasText: /New depositor|Novo depositante/ }).click();
    await expect(page.locator('.modal')).toBeVisible();
    await fillField(page, 'Depositor', DEPOSITOR_NAME);
    await fillField(page, 'Tax ID (CNPJ)', '12345678000199');
    await clickPrimary(page);
    await expect(page.locator('.label-card', { hasText: DEPOSITOR_NAME })).toBeVisible();

    // contract
    await page.locator('button', { hasText: /New contract|Novo contrato/ }).click();
    await expect(page.locator('.modal')).toBeVisible();
    await fillField(page, 'Monthly minimum', '0');
    await page.locator('button', { hasText: /Add tariff line|Adicionar linha de tarifa/ }).click();
    await page.locator('.modal button.btn-primary', { hasText: /Create|Criar/ }).click();
    await expect(page.locator('.label-card', { hasText: DEPOSITOR_NAME })).toContainText('CTR-');

    // SKU
    await page.locator('button', { hasText: /Register SKU|Cadastrar SKU/ }).click();
    const skuModal = page.locator('.modal', { hasText: /SKUs of this depositor/ });
    await expect(skuModal).toBeVisible();
    await skuModal.locator('.field').filter({ hasText: 'SKU' }).locator('input').first().fill(SKU_CODE);
    await skuModal.locator('.field').filter({ hasText: 'Description' }).locator('input').first().fill('E2E product');
    await skuModal.locator('button.btn-primary', { hasText: /Register SKU|Cadastrar SKU/ }).click();
    await expect(skuModal.locator('td', { hasText: SKU_CODE }).first()).toBeVisible();
    await page.locator('.modal-head button').click();
  });

  test('ASN → conference with lot and expiry → putaway', async () => {
    await page.locator('.rail-item', { hasText: /Inbound|Entrada/ }).first().click();
    await page.locator('.index-item', { hasText: /ASN/ }).click();
    await page.locator('button', { hasText: /New ASN|Novo ASN/ }).click();
    await expect(page.locator('.modal')).toBeVisible();
    await comboPick(page, 'Depositor', DEPOSITOR_NAME);
    await fillField(page, 'Carrier', CARRIER);
    await page.locator('.modal .combo-box').nth(1).click(); // item SKU combo
    await page.locator('.combo-item', { hasText: SKU_CODE }).first().click();
    await page.locator('.modal input[aria-label="qty"]').fill('100');
    await page.locator('.modal button.btn-primary', { hasText: /Create|Criar/ }).click();
    await expect(page.locator('td', { hasText: 'ASN-000001' }).first()).toBeVisible();

    // open detail and start the conference
    await page.locator('td', { hasText: 'ASN-000001' }).first().click();
    await expect(page.locator('.drawer')).toBeVisible();
    await comboPick(page, 'Staging address', 'SP1-REC-R01-P01-N1-A');
    await clickPrimary(page, /Start conference|Iniciar conferência/);
    await expect(page.locator('.drawer')).toBeVisible();

    // scan: SKU code, lot, expiry, qty
    await page.locator('.scan-input').first().fill(SKU_CODE);
    await fillField(page, 'OK quantity', '100');
    await fillField(page, 'Lot', LOT);
    await page.locator('.drawer button', { hasText: '—' }).first().click(); // expiry calendar button
    await pickCalendarDay(page, 6, 15);
    await clickPrimary(page, /Confirm|Confirmar/);
    await expect(page.locator('.drawer td', { hasText: '100' }).first()).toBeVisible();

    await clickPrimary(page, /Close conference|Fechar conferência/);
    await expect(page.locator('.toast').first()).toBeVisible();
  });

  test('putaway confirmed by reading the suggested address', async () => {
    await page.locator('.index-item', { hasText: /Putaway/ }).click();
    await expect(page.locator('td', { hasText: SKU_CODE }).first()).toBeVisible();
    const suggested = await page.locator('td.mono', { hasText: /SP1-RSD/ }).first().innerText();
    await clickPrimary(page, /Confirm address|Confirmar endereço/);
    await expect(page.locator('.modal')).toBeVisible();
    // confirm by reading the suggested label
    await page.locator('.scan-input').fill(suggested.trim());
    await page.locator('.modal button.btn-primary', { hasText: /Confirm address|Confirmar endereço/ }).click();
    await expect(page.locator('.toast', { hasText: suggested.trim().slice(0, 4) }).first()).toBeVisible();
  });

  test('order created and wave allocated with serpentine route', async () => {
    await page.locator('.rail-item', { hasText: /Outbound|Saída/ }).first().click();
    await page.locator('.index-item', { hasText: /Orders|Pedidos/ }).click();
    await page.locator('button', { hasText: /New order|Novo pedido/ }).click();
    await expect(page.locator('.modal')).toBeVisible();
    await comboPick(page, 'Depositor', DEPOSITOR_NAME);
    await fillField(page, 'Carrier', CARRIER);
    await page.locator('.modal .combo-box').nth(1).click();
    await page.locator('.combo-item', { hasText: SKU_CODE }).first().click();
    await page.locator('.modal input[aria-label="qty"]').fill('60');
    await page.locator('.modal button.btn-primary', { hasText: /Create|Criar/ }).click();
    await expect(page.locator('td', { hasText: 'ORD-000001' }).first()).toBeVisible();

    await page.locator('.index-item', { hasText: /Waves|Ondas/ }).click();
    await page.locator('button', { hasText: /Form wave|Formar onda/ }).click();
    await expect(page.locator('.modal')).toBeVisible();
    await clickPrimary(page, /Form wave|Formar onda/);
    await expect(page.locator('.modal .table-wrap td', { hasText: SKU_CODE }).first()).toBeVisible();
    const routeAddress = (await page.locator('.modal td.mono', { hasText: /SP1-RSD/ }).first().innerText()).trim();
    await page.locator('.modal button.btn-primary', { hasText: /Confirm pick|Confirmar coleta/ }).first().click();

    // pick by reading address + SKU
    await page.locator('.scan-input').nth(0).fill(routeAddress);
    await page.locator('.scan-input').nth(1).fill(SKU_CODE);
    await page.locator('.modal button.btn-primary', { hasText: /Confirm pick|Confirmar coleta/ }).click();
    await expect(page.locator('.toast', { hasText: /Pick confirmed|Coleta confirmada/ })).toBeVisible();
  });

  test('packing with Code 128 label, expedition and dispatch', async () => {
    await page.locator('.index-item', { hasText: /Packing/ }).click();
    await expect(page.locator('td', { hasText: 'ORD-000001' }).first()).toBeVisible();
    await page.locator('button', { hasText: /Add volume|Adicionar volume/ }).first().click();
    await expect(page.locator('.modal')).toBeVisible();
    await page.locator('.modal button', { hasText: /Add volume|Adicionar volume/ }).last().click();
    await page.locator('.modal button', { hasText: /Label|Etiqueta/ }).first().click();
    await expect(page.locator('.label-preview svg')).toBeVisible();
    await page.locator('.modal-head button').click();
    await clickPrimary(page, /Send to expedition|Enviar para expedição/);
    await expect(page.locator('.toast').first()).toBeVisible();

    // dispatch from the shipments table
    await page.locator('button', { hasText: /Dispatch|Despachar/ }).first().click();
    await expect(page.locator('.toast', { hasText: /dispatched|despachada/ })).toBeVisible();
  });

  test('billing preview with calculation memory, invoice issued and partial payment', async () => {
    await page.locator('.rail-item', { hasText: /Billing|Faturamento/ }).first().click();
    await page.locator('.index-item', { hasText: /Calculation preview|Prévia de cálculo/ }).click();
    await comboPick(page, 'Depositor', DEPOSITOR_NAME);
    await clickPrimary(page, /Calculate|Calcular/);
    await expect(page.locator('.bill-memo, .card', { hasText: /pallet-days|Calculation memory|Memória de cálculo/ }).first()).toBeVisible();
    await page.locator('button', { hasText: /Issue invoice|Emitir fatura/ }).first().click();
    await expect(page.locator('.toast', { hasText: /INV-/ })).toBeVisible();

    await page.locator('.index-item', { hasText: /Invoices|Faturas/ }).click();
    await page.locator('td', { hasText: 'INV-' }).first().click();
    const drawer = page.locator('.drawer');
    await expect(drawer).toBeVisible();
    const outstandingBefore = await drawer.locator('dd').nth(5).innerText();

    // partial payment
    await drawer.locator('input[aria-label="amount"]').fill('1');
    await clickPrimary(page, /Register payment|Registrar pagamento/);
    await expect(page.locator('.toast', { hasText: /Payment registered|Pagamento registrado/ })).toBeVisible();

    // charge: manual mode gives an honest message (no provider key)
    await drawer.locator('button', { hasText: /Charge via provider|Cobrar via provedor/ }).click();
    await page.waitForTimeout(600);
    await drawer.locator('button', { hasText: /Cancel invoice|Cancelar fatura/ }).count();
    await page.locator('.drawer .modal-head button').click();
  });

  test('data persists after reload', async () => {
    await page.reload();
    await page.locator('.rail-item', { hasText: /Storage|Armazenagem/ }).first().click();
    await page.locator('.index-item', { hasText: /Stock balances|Saldos/ }).click();
    await expect(page.locator('td', { hasText: SKU_CODE }).first()).toBeVisible();
  });

  test('depositor portal account sees only own data', async () => {
    await page.locator('button.rail-user').click();
    await page.locator('.menu-item', { hasText: /Users|Usuários/ }).click();
    await page.locator('button', { hasText: /New user|Novo usuário/ }).click();
    await expect(page.locator('.modal')).toBeVisible();
    await fillField(page, 'Full name', 'E2E Portal');
    await fillField(page, 'E-mail', PORTAL.email);
    await fillField(page, 'Password', PORTAL.password);
    await comboPick(page, 'Role', 'Depositor portal');
    await comboPick(page, 'Depositor', DEPOSITOR_NAME);
    await clickPrimary(page);
    await expect(page.locator('.toast', { hasText: /User created|Usuário criado/ })).toBeVisible();

    // logout and login as the portal account
    await page.locator('button.rail-user').click();
    await page.locator('.menu-item', { hasText: /Sign out|Sair/ }).click();
    await page.waitForURL('**/login');
    await fillField(page, 'E-mail', PORTAL.email);
    await fillField(page, 'Password', PORTAL.password);
    await clickPrimary(page);
    await page.waitForURL('**/portal/stock');
    await expect(page.locator('td', { hasText: SKU_CODE }).first()).toBeVisible();
    // no administration in the user menu
    await page.locator('button.rail-user').click();
    await expect(page.locator('.menu-item', { hasText: /Users|Usuários/ })).toHaveCount(0);
    await page.locator('.menu-item', { hasText: /Sign out|Sair/ }).click();
    await page.waitForURL('**/login');
  });

  test('mobile 390: no horizontal overflow on landing and login', async () => {
    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto('/');
    await page.waitForTimeout(400);
    const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
    expect(overflow).toBeLessThanOrEqual(2);
    await page.goto('/login');
    const overflow2 = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
    expect(overflow2).toBeLessThanOrEqual(2);
  });

  test.afterAll(async () => {
    await page.context().close();
  });
});
