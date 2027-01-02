import { enter, expect, heading, test } from './helpdesk.ts';

test('quien coordina ve «Equipo» y puede asignar', async ({ page, api }) => {
  const ticket = api.add();
  await enter(page, 'ana@example.com', `/avisos/${ticket.id}`);
  await expect(page.getByLabel('Persona asignada')).toBeVisible();
  await page.getByRole('link', { name: 'Equipo' }).click();
  await expect(heading(page, 'Equipo')).toBeVisible();
});

test('un técnico no ve lo que no puede hacer', async ({ page, api }) => {
  const ticket = api.add({ assignee: 'luis@example.com' });
  await enter(page, 'luis@example.com', `/avisos/${ticket.id}`);
  await expect(page.getByLabel('Estado')).toBeVisible();
  await expect(page.getByLabel('Persona asignada')).toHaveCount(0);
  await expect(page.getByRole('link', { name: 'Equipo' })).toHaveCount(0);
});

test('si un técnico escribe la dirección de «Equipo», se le explica', async ({ page }) => {
  await enter(page, 'luis@example.com', '/equipo');
  await expect(heading(page, 'No tienes permiso')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Dar de alta' })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Salir' }), 'Sigue dentro: entrar otra vez no cambiaría nada').toBeVisible();
});

test('un aviso que no es suyo, para un técnico, no existe', async ({ page, api }) => {
  const ticket = api.add({ assignee: 'eva@example.com' });
  await enter(page, 'luis@example.com', `/avisos/${ticket.id}`);
  await expect(heading(page, 'Este aviso no existe')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Reintentar' }), 'Reintentar no serviría de nada').toHaveCount(0);
});

test('una dirección que no existe lo dice', async ({ page }) => {
  await page.goto('/no-existe');
  await expect(heading(page, 'Página no encontrada')).toBeVisible();
});

test('si la API no deja hacer un cambio, se explica sin sacar a nadie', async ({ page, api }) => {
  const ticket = api.add({ assignee: 'luis@example.com' });
  await enter(page, 'luis@example.com', `/avisos/${ticket.id}`);
  api.troubles.push({ when: (r) => r.method === 'PATCH', status: 403 });
  await page.getByLabel('Estado').selectOption({ label: 'Cerrado' });
  await page.getByRole('button', { name: 'Guardar' }).click();
  await expect(page.getByRole('alert').filter({ hasText: 'No tienes permiso' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Salir' }), 'Sigue dentro').toBeVisible();
  await expect(page.getByLabel('Estado').locator('option:checked'), 'No se pierde lo elegido').toHaveText('Cerrado');
});
