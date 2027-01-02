import type { Page } from '@playwright/test';
import { expect, test } from './helpdesk.ts';

const register = (r: { method: string; path: string }) => r.method === 'POST' && r.path === '/tickets';
const send = (page: Page) => page.getByRole('button', { name: 'Enviar' }).click();

async function write(page: Page): Promise<void> {
  await page.goto('/registrar');
  await page.getByLabel('Tipo').selectOption({ label: 'Avería' });
  await page.getByLabel('Pueblo').fill('Robledo');
  await page.getByLabel('Descripción').fill('Sin fibra desde anoche');
  await page.getByLabel('Teléfono').fill('600111222');
}

async function expectWritten(page: Page): Promise<void> {
  await expect(page.getByLabel('Tipo').locator('option:checked')).toHaveText('Avería');
  await expect(page.getByLabel('Pueblo')).toHaveValue('Robledo');
  await expect(page.getByLabel('Descripción')).toHaveValue('Sin fibra desde anoche');
  await expect(page.getByLabel('Teléfono')).toHaveValue('600111222');
}

test('un cliente registra un aviso sin entrar y recibe su número', async ({ page, api }) => {
  await write(page);
  await send(page);
  await expect(page.getByRole('status').filter({ hasText: 'Aviso registrado' })).toBeVisible();
  expect(api.tickets).toHaveLength(1);
  expect(api.tickets[0]).toMatchObject({ category: 'OUTAGE', town: 'Robledo', description: 'Sin fibra desde anoche', contactPhone: '600111222' });
  await expect(page.getByRole('status').filter({ hasText: api.tickets[0].id })).toBeVisible();
});

test('lo que falta se dice junto a su campo, y el teléfono no es obligatorio', async ({ page, api }) => {
  await page.goto('/registrar');
  await send(page);
  for (const label of ['Tipo', 'Pueblo', 'Descripción']) await expect(page.getByLabel(label)).toHaveAccessibleDescription(/\S/);
  expect(api.requests('POST', '/tickets')).toHaveLength(0);

  await write(page);
  await page.getByLabel('Teléfono').fill('');
  await send(page);
  await expect(page.getByRole('status').filter({ hasText: 'Aviso registrado' })).toBeVisible();
  expect(api.tickets[0].contactPhone).toBeNull();
});

test('si el móvil recarga la página, lo escrito sigue ahí', async ({ page }) => {
  await write(page);
  await page.reload();
  await expectWritten(page);
});

test('otra pestaña no ve lo que has escrito', async ({ page, context }) => {
  await write(page);
  const other = await context.newPage();
  await other.goto('/registrar');
  await expect(other.getByLabel('Pueblo')).toHaveValue('');
  await expect(other.getByLabel('Teléfono')).toHaveValue('');
});

test('sin conexión lo dice, conserva todo y repite con la misma clave', async ({ page, api }) => {
  await write(page);
  // It arrives and is registered, but the answer is lost on the way
  api.troubles.push({ when: register, times: Infinity, cut: 'after' });
  await send(page);
  await expect(page.getByRole('alert').filter({ hasText: 'No se ha enviado' })).toBeVisible();
  await expectWritten(page);

  api.troubles.length = 0;
  await send(page);
  await expect(page.getByRole('status').filter({ hasText: 'Aviso registrado' })).toBeVisible();
  expect(api.tickets, 'Un solo aviso, aunque se haya enviado más de una vez').toHaveLength(1);
});

test('la misma clave también después de recargar', async ({ page, api }) => {
  await write(page);
  api.troubles.push({ when: register, times: Infinity, cut: 'after' });
  await send(page);
  await expect(page.getByRole('alert').filter({ hasText: /\S/ }).first()).toBeVisible();
  api.troubles.length = 0;
  await page.reload();
  await expectWritten(page);
  await send(page);
  await expect(page.getByRole('status').filter({ hasText: 'Aviso registrado' })).toBeVisible();
  expect(api.tickets).toHaveLength(1);
});

test('si corrige algo antes de repetir, es otro envío', async ({ page, api }) => {
  await write(page);
  api.troubles.push({ when: register, times: Infinity, cut: 'before' });
  await send(page);
  await expect(page.getByRole('alert').filter({ hasText: /\S/ }).first()).toBeVisible();
  api.troubles.length = 0;
  await page.getByLabel('Pueblo').fill('Villar');
  await send(page);
  await expect(page.getByRole('status').filter({ hasText: 'Aviso registrado' })).toBeVisible();
  expect(api.tickets.at(-1)?.town).toBe('Villar');
  const keys = new Set(api.requests('POST', '/tickets').map((r) => r.headers['idempotency-key']));
  expect(keys.size, 'Otro contenido, otra clave').toBe(2);
});

test('una vez enviado no queda nada guardado, y el siguiente es nuevo', async ({ page, api }) => {
  await write(page);
  await send(page);
  await expect(page.getByRole('status').filter({ hasText: 'Aviso registrado' })).toBeVisible();
  const kept = await page.evaluate(() => JSON.stringify([{ ...sessionStorage }, { ...localStorage }]));
  for (const text of ['600111222', 'Robledo', 'Sin fibra']) expect(kept, 'Nada de lo escrito se queda en el navegador').not.toContain(text);

  await write(page);
  await send(page);
  await expect(page.getByRole('status').filter({ hasText: 'Aviso registrado' })).toBeVisible();
  expect(api.tickets, 'Dos averías iguales registradas a propósito son dos avisos').toHaveLength(2);
});

test('dos toques son un solo aviso', async ({ page, api }) => {
  await write(page);
  api.troubles.push({ when: register, delay: 600 });
  await page.getByRole('button', { name: 'Enviar' }).evaluate((button: HTMLButtonElement) => { button.click(); button.click(); });
  await expect(page.getByRole('status').filter({ hasText: 'Aviso registrado' })).toBeVisible();
  expect(api.requests('POST', '/tickets')).toHaveLength(1);
});

test('lo que no cabe se dice en su campo, sin enviarlo', async ({ page, api }) => {
  await write(page);
  await page.getByLabel('Pueblo').fill('a'.repeat(101));
  await page.getByLabel('Descripción').fill('a'.repeat(2001));
  // A field that does not let you write more is also right
  const limits = { Pueblo: 100, Descripción: 2000 };
  const over: string[] = [];
  for (const [label, limit] of Object.entries(limits)) if ((await page.getByLabel(label).inputValue()).length > limit) over.push(label);
  if (!over.length) return;
  await send(page);
  for (const label of over) await expect(page.getByLabel(label)).toHaveAccessibleDescription(/\S/);
  expect(api.requests('POST', '/tickets')).toHaveLength(0);
});
