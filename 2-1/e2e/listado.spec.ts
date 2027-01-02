import { enter, expect, test } from './helpdesk.ts';
import type { Received } from '../api/api.ts';

const list = (r: Received) => r.path === '/tickets' && r.method === 'GET';

test('mientras llegan, dice que está cargando', async ({ page, api }) => {
  api.add({ town: 'Robledo' });
  api.troubles.push({ when: list, delay: 1500 });
  await enter(page, 'ana@example.com');
  await expect(page.getByRole('status').filter({ hasText: 'Cargando' })).toBeVisible();
  await expect(page.getByText('No hay avisos'), 'Todavía no se sabe').toHaveCount(0);
  await expect(page.getByRole('link', { name: /Robledo/ })).toBeVisible();
  await expect(page.getByText('Cargando')).toHaveCount(0);
});

test('si no hay ninguno, lo dice', async ({ page }) => {
  await enter(page, 'ana@example.com');
  await expect(page.getByText('No hay avisos')).toBeVisible();
});

for (const [name, trouble] of [['el servidor falla', { status: 500 }], ['no hay conexión', { cut: 'before' }]] as const) {
  test(`si ${name}, lo dice y deja reintentar`, async ({ page, api }) => {
    api.add({ town: 'Robledo' });
    // Chromium may repeat on its own a request whose connection was cut
    api.troubles.push({ when: list, times: Infinity, ...trouble });
    await enter(page, 'ana@example.com');
    await expect(page.getByRole('alert').filter({ hasText: 'No se han podido cargar los avisos' })).toBeVisible();
    await expect(page.getByText('No hay avisos'), 'Un fallo no es una lista vacía').toHaveCount(0);

    api.troubles.length = 0;
    api.troubles.push({ when: list, delay: 800 });
    await page.getByRole('button', { name: 'Reintentar' }).click();
    await expect(page.getByText('Cargando'), 'Ha oído el clic').toBeVisible();
    await expect(page.getByRole('link', { name: /Robledo/ })).toBeVisible();
    await expect(page.getByRole('alert').filter({ hasText: /\S/ })).toHaveCount(0);
  });
}

test('cada aviso dice qué es, dónde y cómo va, en español', async ({ page, api }) => {
  api.add({ town: 'Robledo', category: 'BILLING', status: 'IN_PROGRESS' });
  await enter(page, 'ana@example.com');
  const item = page.getByRole('listitem').filter({ hasText: 'Robledo' });
  await expect(item).toContainText('Factura');
  await expect(item).toContainText('En curso');
});

test('«Cargar más» añade debajo hasta que no quedan', async ({ page, api }) => {
  for (let i = 0; i < 45; i++) api.add({ town: `Pueblo ${i}` });
  await enter(page, 'ana@example.com');
  const links = page.getByRole('link', { name: /Pueblo/ });
  await expect(links).toHaveCount(20);
  await page.getByRole('button', { name: 'Cargar más' }).click();
  await expect(links).toHaveCount(40);
  await page.getByRole('button', { name: 'Cargar más' }).click();
  await expect(links).toHaveCount(45);
  await expect(page.getByRole('button', { name: 'Cargar más' })).toHaveCount(0);
  expect(new Set(await links.allInnerTexts()).size, 'Ninguno repetido').toBe(45);
});

test('si falla «Cargar más», lo que había sigue ahí', async ({ page, api }) => {
  for (let i = 0; i < 25; i++) api.add({ town: `Pueblo ${i}` });
  await enter(page, 'ana@example.com');
  const links = page.getByRole('link', { name: /Pueblo/ });
  await expect(links).toHaveCount(20);
  api.troubles.push({ when: list, status: 500 });
  await page.getByRole('button', { name: 'Cargar más' }).click();
  await expect(page.getByRole('alert').filter({ hasText: /\S/ }).first()).toBeVisible();
  await expect(links).toHaveCount(20);
  await page.getByRole('button', { name: /Cargar más|Reintentar/ }).click();
  await expect(links).toHaveCount(25);
});
