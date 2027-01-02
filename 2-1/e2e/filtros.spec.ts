import { enter, expect, test } from './helpdesk.ts';

test('filtrar cambia la dirección, y el botón de atrás lo deshace', async ({ page, api }) => {
  api.add({ town: 'Robledo', status: 'OPEN' });
  api.add({ town: 'Villar', status: 'CLOSED' });
  await enter(page, 'ana@example.com');
  await expect(page.getByRole('link', { name: /Villar/ })).toBeVisible();

  await page.getByLabel('Estado').selectOption({ label: 'Abierto' });
  await expect(page).toHaveURL(/[?&]status=OPEN/);
  await expect(page.getByRole('link', { name: /Villar/ })).toHaveCount(0);
  await expect(page.getByRole('link', { name: /Robledo/ })).toBeVisible();

  await page.goBack();
  await expect(page.getByRole('link', { name: /Villar/ })).toBeVisible();
  await expect(page.getByLabel('Estado').locator('option:checked'), 'El desplegable dice lo mismo que la lista').toHaveText('Todos');
});

test('un enlace con filtros los abre puestos', async ({ page, api }) => {
  api.add({ town: 'Robledo', status: 'CLOSED' });
  api.add({ town: 'Robledo', status: 'OPEN' });
  api.add({ town: 'Villar', status: 'CLOSED' });
  await enter(page, 'ana@example.com', '/avisos?status=CLOSED&town=Robledo');
  await expect(page.getByRole('link', { name: /Robledo|Villar/ })).toHaveCount(1);
  await expect(page.getByLabel('Pueblo')).toHaveValue('Robledo');
  await expect(page.getByLabel('Estado').locator('option:checked')).toHaveText('Cerrado');
});

test('los dos filtros se suman', async ({ page, api }) => {
  api.add({ town: 'El Soto & Cía', status: 'OPEN' });
  api.add({ town: 'El Soto & Cía', status: 'CLOSED' });
  api.add({ town: 'Villar', status: 'OPEN' });
  await enter(page, 'ana@example.com');
  await page.getByLabel('Pueblo').fill('El Soto & Cía');
  await page.getByLabel('Pueblo').press('Enter');
  await expect(page.getByRole('link', { name: /Villar/ })).toHaveCount(0);
  await page.getByLabel('Estado').selectOption({ label: 'Abierto' });
  await expect(page.getByRole('link', { name: /El Soto/ })).toHaveCount(1);
});

test('una respuesta lenta no pisa a la última que pediste', async ({ page, api }) => {
  api.add({ town: 'Robledo', status: 'OPEN' });
  api.add({ town: 'Villar', status: 'CLOSED' });
  await enter(page, 'ana@example.com');
  await expect(page.getByRole('link', { name: /Villar/ })).toBeVisible();

  api.troubles.push({ when: (r) => r.query.get('status') === 'CLOSED', delay: 1200 });
  await page.getByLabel('Estado').selectOption({ label: 'Cerrado' });
  await expect.poll(() => api.requests('GET', '/tickets').some((r) => r.query.get('status') === 'CLOSED')).toBe(true);
  await page.getByLabel('Estado').selectOption({ label: 'Abierto' });
  await expect(page.getByRole('link', { name: /Robledo/ })).toBeVisible();
  await page.waitForTimeout(1800);
  await expect(page.getByRole('link', { name: /Villar/ }), 'Ha llegado tarde: ya nadie lo quiere').toHaveCount(0);
  await expect(page.getByRole('link', { name: /Robledo/ })).toBeVisible();
});

test('«Cargar más» conserva los filtros, y cambiarlos empieza de nuevo', async ({ page, api }) => {
  for (let i = 0; i < 2; i++) api.add({ town: 'Villar', status: 'CLOSED' });
  for (let i = 0; i < 30; i++) api.add({ town: 'Robledo', status: 'OPEN' });
  api.add({ town: 'Villar', status: 'CLOSED' });
  await enter(page, 'ana@example.com', '/avisos?status=OPEN');
  const links = page.getByRole('link', { name: /Robledo|Villar/ });
  await page.getByRole('button', { name: 'Cargar más' }).click();
  await expect(links).toHaveCount(30);
  await page.getByLabel('Estado').selectOption({ label: 'Cerrado' });
  await expect(links).toHaveCount(3);
});

test('si cambias el filtro mientras llegan más, los viejos no se cuelan', async ({ page, api }) => {
  api.add({ town: 'Villar', status: 'CLOSED' });
  for (let i = 0; i < 30; i++) api.add({ town: 'Robledo', status: 'OPEN' });
  await enter(page, 'ana@example.com', '/avisos?status=OPEN');
  api.troubles.push({ when: (r) => r.query.has('cursor'), delay: 1000 });
  await page.getByRole('button', { name: 'Cargar más' }).click();
  await expect.poll(() => api.requests('GET', '/tickets').some((r) => r.query.has('cursor'))).toBe(true);
  await page.getByLabel('Estado').selectOption({ label: 'Cerrado' });
  const links = page.getByRole('link', { name: /Robledo|Villar/ });
  await expect(links).toHaveCount(1);
  await page.waitForTimeout(1400);
  await expect(links).toHaveCount(1);
});

test('el pueblo también se aplica al salir del campo', async ({ page, api }) => {
  api.add({ town: 'Robledo' });
  api.add({ town: 'Villar' });
  await enter(page, 'ana@example.com');
  await page.getByLabel('Pueblo').fill('Villar');
  await page.getByLabel('Pueblo').press('Tab');
  await expect(page.getByRole('link', { name: /Robledo/ })).toHaveCount(0);
  await expect(page).toHaveURL(/[?&]town=Villar/);
});

test('un estado que no existe en la dirección es como no poner ninguno', async ({ page, api }) => {
  api.add({ town: 'Robledo' });
  await enter(page, 'ana@example.com', '/avisos?status=LOQUESEA');
  await expect(page.getByRole('link', { name: /Robledo/ })).toBeVisible();
  await expect(page.getByLabel('Estado').locator('option:checked')).toHaveText('Todos');
});
