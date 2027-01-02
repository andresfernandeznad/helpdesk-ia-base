import { enter, expect, heading, test } from './helpdesk.ts';

const patch = /^\/tickets\/[^/]+$/;

test('cambiar el estado envía solo el cambio, con su versión', async ({ page, api }) => {
  const ticket = api.add({ town: 'Robledo', assignee: 'luis@example.com', description: 'Router con luz roja' });
  await enter(page, 'luis@example.com', `/avisos/${ticket.id}`);
  await expect(page.getByText('Router con luz roja')).toBeVisible();
  await expect(page.getByRole('link', { name: '600123123' }), 'Para llamar desde el móvil').toHaveAttribute('href', 'tel:600123123');

  await page.getByLabel('Estado').selectOption({ label: 'En curso' });
  await page.getByRole('button', { name: 'Guardar' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'Cambios guardados' })).toBeVisible();
  const [sent] = api.requests('PATCH', patch);
  expect(sent.body).toEqual({ status: 'IN_PROGRESS' });
  expect(sent.headers['if-match']).toBe('"1"');
  expect(ticket.status).toBe('IN_PROGRESS');
});

test('se puede guardar dos veces seguidas', async ({ page, api }) => {
  const ticket = api.add();
  await enter(page, 'ana@example.com', `/avisos/${ticket.id}`);
  for (const [label, status] of [['En curso', 'IN_PROGRESS'], ['Cerrado', 'CLOSED']]) {
    await page.getByLabel('Estado').selectOption({ label });
    await page.getByRole('button', { name: 'Guardar' }).click();
    await expect.poll(() => ticket.status, { message: `Guardar «${label}»` }).toBe(status);
  }
});

test('si alguien lo ha cambiado, avisa, enseña lo nuevo y conserva lo que elegiste', async ({ page, api }) => {
  const ticket = api.add({ description: 'Sin fibra' });
  await enter(page, 'ana@example.com', `/avisos/${ticket.id}`);
  await page.getByLabel('Estado').selectOption({ label: 'En curso' });
  api.changeElsewhere(ticket.id, { description: 'Sin fibra. El cliente está hasta las 15:00', assignee: 'eva@example.com' });

  await page.getByRole('button', { name: 'Guardar' }).click();
  await expect(page.getByRole('alert').filter({ hasText: 'Alguien ha cambiado este aviso' })).toBeVisible();
  await expect(page.getByText('hasta las 15:00')).toBeVisible();
  await expect(page.getByLabel('Persona asignada')).toHaveValue('eva@example.com');
  expect(ticket.status, 'No se guarda sin que la persona lo vea').toBe('OPEN');
  await expect(page.getByLabel('Estado').locator('option:checked')).toHaveText('En curso');

  await page.getByRole('button', { name: 'Guardar' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'Cambios guardados' })).toBeVisible();
  expect(ticket).toMatchObject({ status: 'IN_PROGRESS', assignee: 'eva@example.com' });
});

test('si falla, lo dice, conserva lo elegido y se puede repetir', async ({ page, api }) => {
  const ticket = api.add();
  await enter(page, 'ana@example.com', `/avisos/${ticket.id}`);
  await page.getByLabel('Estado').selectOption({ label: 'Cerrado' });
  api.troubles.push({ when: (r) => r.method === 'PATCH', status: 500 });
  await page.getByRole('button', { name: 'Guardar' }).click();
  await expect(page.getByRole('alert').filter({ hasText: /\S/ }).first()).toBeVisible();
  await expect(page.getByText('Cambios guardados')).toHaveCount(0);
  await page.getByRole('button', { name: 'Guardar' }).click();
  await expect.poll(() => ticket.status).toBe('CLOSED');
});

test('dos clics son un solo cambio', async ({ page, api }) => {
  const ticket = api.add();
  await enter(page, 'ana@example.com', `/avisos/${ticket.id}`);
  await page.getByLabel('Estado').selectOption({ label: 'Cerrado' });
  api.troubles.push({ when: (r) => r.method === 'PATCH', delay: 600 });
  await page.getByRole('button', { name: 'Guardar' }).evaluate((button: HTMLButtonElement) => { button.click(); button.click(); });
  await expect(page.getByRole('status').filter({ hasText: 'Cambios guardados' })).toBeVisible();
  await expect(page.getByRole('alert').filter({ hasText: /\S/ })).toHaveCount(0);
  expect(api.requests('PATCH', patch)).toHaveLength(1);
});

test('asignar a alguien que no está en el equipo se explica junto al campo', async ({ page, api }) => {
  const ticket = api.add();
  await enter(page, 'ana@example.com', `/avisos/${ticket.id}`);
  const field = page.getByLabel('Persona asignada');
  await field.fill('nadie@example.com');
  await page.getByRole('button', { name: 'Guardar' }).click();
  await expect(field).toHaveAccessibleDescription(/No está en el equipo/);

  await field.fill('luis@example.com');
  await page.getByRole('button', { name: 'Guardar' }).click();
  await expect.poll(() => ticket.assignee).toBe('luis@example.com');
  await field.fill('');
  await page.getByRole('button', { name: 'Guardar' }).click();
  await expect.poll(() => ticket.assignee, { message: 'Vacío es nadie' }).toBeNull();
});

test('si no se puede cargar, deja reintentar', async ({ page, api }) => {
  const ticket = api.add({ town: 'Robledo' });
  api.troubles.push({ when: (r) => r.method === 'GET' && patch.test(r.path), status: 500 });
  await enter(page, 'ana@example.com', `/avisos/${ticket.id}`);
  await expect(page.getByRole('alert').filter({ hasText: /\S/ }).first()).toBeVisible();
  await page.getByRole('button', { name: 'Reintentar' }).click();
  await expect(heading(page, /Robledo/)).toBeVisible();
});
