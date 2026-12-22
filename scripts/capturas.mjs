#!/usr/bin/env node
/**
 * Rakvel — capture script: regenerates capturas/*.png against the running
 * stack (backend 8187 + frontend 4287 with the docker Postgres).
 * Creates its own session data through the interface when needed.
 */
import { chromium } from '@playwright/test';
import { mkdirSync } from 'node:fs';

const BASE = process.env.BASE_URL || 'http://localhost:4287';
const ADMIN = { email: 'admin@e2e.local', password: 'admin-e2e-pass' };
const OUT = 'capturas';

mkdirSync(OUT, { recursive: true });

const sleep = (ms) => new Promise(r => setTimeout(r, ms));

async function ensureAdmin(page) {
  await page.goto(`${BASE}/`);
  await page.goto(`${BASE}/login`);
  // If the setup form appears (first run), create the admin.
  const nameField = page.locator('.field', { has: page.locator('label', { hasText: /Full name|Nome completo|Nombre completo/ }) });
  if (await nameField.count() > 0) {
    await nameField.locator('input').fill('Rakvel Admin');
    await page.locator('#email').fill(ADMIN.email);
    await page.locator('#password').fill(ADMIN.password);
    await page.locator('button.btn-primary').click();
    await page.waitForURL('**/dashboard', { timeout: 20000 });
    return true;
  }
  // Sign in (also true when already signed in).
  if (page.url().includes('/dashboard')) return true;
  try {
    await page.locator('#email').fill(ADMIN.email);
    await page.locator('#password').fill(ADMIN.password);
    await page.locator('button.btn-primary').click();
    await page.waitForURL('**/dashboard', { timeout: 15000 });
  } catch {
    // already signed in from a previous session
  }
  return false;
}

async function shot(page, path) {
  await sleep(700);
  await page.screenshot({ path: `${OUT}/${path}`, fullPage: false });
  console.log('captura:', path);
}

const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 1440, height: 900 } });

// landing (logged out: use a fresh context first)
const landing = await browser.newPage({ viewport: { width: 1440, height: 900 } });
await landing.goto(`${BASE}/`);
await landing.evaluate(() => localStorage.removeItem('rakvel.token'));
await landing.goto(`${BASE}/`);
await sleep(3200); // putaway animation completes
await shot(landing, 'landing-inicial-1440.png');
await landing.close();

await ensureAdmin(page);

// system: warehouse panel with the occupancy map
await page.goto(`${BASE}/dashboard`);
await sleep(1500);
await shot(page, 'sistema-1440.png');

// inbound: docks + ASN list
await page.goto(`${BASE}/inbound/docks`);
await sleep(800);
await shot(page, 'recebimento-1440.png');

// waves
await page.goto(`${BASE}/outbound/waves`);
await sleep(800);
await shot(page, 'ondas-1440.png');

// packing
await page.goto(`${BASE}/outbound/packing`);
await sleep(800);
await shot(page, 'packing-1440.png');

// billing preview with the calculation memory
await page.goto(`${BASE}/billing/preview`);
await sleep(1500);
await shot(page, 'faturamento-1440.png');

// storage: stock balances
await page.goto(`${BASE}/storage/stock`);
await sleep(900);
await shot(page, 'estoque-1440.png');

// mobile 390
await page.setViewportSize({ width: 390, height: 844 });
await page.goto(`${BASE}/dashboard`);
await sleep(1400);
await shot(page, 'sistema-390.png');

const mobileLanding = await browser.newPage({ viewport: { width: 390, height: 844 } });
await mobileLanding.goto(`${BASE}/`);
await sleep(3000);
await shot(mobileLanding, 'landing-390.png');
await mobileLanding.close();

await browser.close();
console.log('capturas concluídas');
