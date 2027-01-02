import type { Page } from '@playwright/test';
import { enter, expect, input, test } from './helpdesk.ts';

const send = (page: Page) => page.getByRole('button', { name: 'Dar de alta' }).click();

async function fill(page: Page, name: string, email: string, password: string): Promise<void> {
  await page.getByLabel('Nombre').fill(name);
  await page.getByLabel('Correo').fill(email);
  await input(page, 'Contraseña').fill(password);
}

test('lo que falta se dice junto a cada campo, sin molestar al servidor', async ({ page, api }) => {
  await enter(page, 'ana@example.com', '/equipo');
  await expect(page.getByLabel('Nombre'), 'Aún no ha escrito nada: no hay nada que corregir').toHaveAccessibleDescription('');
  await send(page);
  for (const label of ['Nombre', 'Correo', 'Contraseña']) await expect(input(page, label)).toHaveAccessibleDescription(/\S/);
  await expect(page.getByLabel('Nombre'), 'El cursor va al primer campo con un problema').toBeFocused();
  expect(api.requests('POST', '/team')).toHaveLength(0);
});

test('la contraseña corta se avisa antes de enviar', async ({ page, api }) => {
  await enter(page, 'ana@example.com', '/equipo');
  await fill(page, 'Marta', 'marta@example.com', 'catorce letras');
  await send(page);
  await expect(input(page, 'Contraseña')).toHaveAccessibleDescription(/15/);
  expect(api.requests('POST', '/team')).toHaveLength(0);
});

test('lo que solo sabe el servidor sale en su campo, y se va al corregirlo', async ({ page, api }) => {
  await enter(page, 'ana@example.com', '/equipo');
  await fill(page, 'Otro Luis', 'luis@example.com', 'una frase bien larga');
  await send(page);
  await expect(page.getByLabel('Correo')).toHaveAccessibleDescription(/Ya está en el equipo/);
  await expect(page.getByLabel('Nombre'), 'No se pierde lo escrito').toHaveValue('Otro Luis');

  await page.getByLabel('Correo').fill('luis2@example.com');
  await expect(page.getByLabel('Correo')).not.toHaveAccessibleDescription(/Ya está en el equipo/);
  await send(page);
  await expect(page.getByRole('status').filter({ hasText: 'Otro Luis ya puede entrar' })).toBeVisible();
  expect(api.people.get('luis2@example.com')).toMatchObject({ name: 'Otro Luis', role: 'TECHNICIAN' });
});

test('al terminar, el formulario queda limpio para la siguiente persona', async ({ page, api }) => {
  await enter(page, 'ana@example.com', '/equipo');
  await fill(page, 'Marta', 'marta@example.com', 'una frase bien larga');
  await page.getByLabel('Función').selectOption({ label: 'Coordinación' });
  await send(page);
  await expect(page.getByRole('status').filter({ hasText: 'Marta ya puede entrar' })).toBeVisible();
  expect(api.people.get('marta@example.com')?.role).toBe('COORDINATOR');
  for (const label of ['Nombre', 'Correo', 'Contraseña']) {
    await expect(input(page, label)).toHaveValue('');
    await expect(input(page, label)).toHaveAccessibleDescription('');
  }
});

test('mientras se envía no se puede enviar otra vez', async ({ page, api }) => {
  await enter(page, 'ana@example.com', '/equipo');
  await fill(page, 'Marta', 'marta@example.com', 'una frase bien larga');
  api.troubles.push({ when: (r) => r.path === '/team', delay: 800 });
  await page.getByRole('button', { name: 'Dar de alta' }).evaluate((button: HTMLButtonElement) => { button.click(); button.click(); });
  await expect(page.getByRole('button', { name: 'Dar de alta' })).toBeDisabled();
  await expect(page.getByRole('status').filter({ hasText: 'Marta ya puede entrar' })).toBeVisible();
  expect(api.requests('POST', '/team')).toHaveLength(1);
});

test('si el servidor falla, lo dice y no se pierde nada', async ({ page, api }) => {
  await enter(page, 'ana@example.com', '/equipo');
  await fill(page, 'Marta', 'marta@example.com', 'una frase bien larga');
  api.troubles.push({ when: (r) => r.path === '/team', status: 500 });
  await send(page);
  await expect(page.getByRole('alert').filter({ hasText: /\S/ }).first()).toBeVisible();
  await expect(page.getByLabel('Nombre')).toHaveValue('Marta');
  await send(page);
  await expect(page.getByRole('status').filter({ hasText: 'Marta ya puede entrar' })).toBeVisible();
});
