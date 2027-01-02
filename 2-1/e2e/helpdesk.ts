import { expect, test as base, type Page } from '@playwright/test';
import { existsSync } from 'node:fs';
import { join } from 'node:path';
import { FakeApi, PASSWORD } from '../api/api.ts';

const SITE = join(import.meta.dirname, '../dist/frontend/browser');

export { expect, PASSWORD };

/** `api` is a new API for each test, on its own port. It also serves the application, so they share origin. */
export const test = base.extend<{ api: FakeApi; home: string; baseURL: string }>({
  api: async ({}, use) => {
    if (!existsSync(join(SITE, 'index.html'))) throw new Error('Falta compilar la aplicación: ejecuta «npm run build»');
    const api = new FakeApi(SITE);
    await use(api);
    await api.close();
  },
  baseURL: async ({ api }, use) => use(await api.listen()),
});

/** Logs in through the screen, as a person would. */
export async function enter(page: Page, email: string, address = '/avisos'): Promise<void> {
  await page.goto(address);
  await fillLogin(page, email);
  await expect(page.getByRole('button', { name: 'Salir' }), `${email} debería haber entrado`).toBeVisible();
  await expect(heading(page, 'Entrar')).toHaveCount(0);
}

export async function fillLogin(page: Page, email: string, password = PASSWORD): Promise<void> {
  await page.getByLabel('Correo').fill(email);
  await input(page, 'Contraseña').fill(password);
  await page.getByRole('button', { name: 'Entrar' }).click();
}

/** The field itself, and not, for example, the button that shows the password. */
export const input = (page: Page, label: string) => page.locator('input').and(page.getByLabel(label));

export const heading = (page: Page, name: string | RegExp) => page.getByRole('heading', { level: 1, name });
