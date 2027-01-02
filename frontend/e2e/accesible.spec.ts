import AxeBuilder from '@axe-core/playwright';
import type { Page } from '@playwright/test';
import { enter, expect, heading, test } from './helpdesk.ts';

async function check(page: Page, name: string): Promise<void> {
  const { violations } = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa']).analyze();
  expect(violations.map((v) => `${v.id}: ${v.nodes[0].html}`), `Problemas de accesibilidad en ${name}`).toEqual([]);
}

test('ninguna pantalla tiene problemas que una herramienta sepa ver', async ({ page, api }) => {
  const ticket = api.add({ town: 'Robledo' });
  await page.goto('/entrar');
  await expect(heading(page, 'Entrar')).toBeVisible();
  await check(page, 'la entrada');
  await enter(page, 'ana@example.com');
  await expect(page.getByRole('link', { name: /Robledo/ })).toBeVisible();
  await check(page, 'el listado');
  await page.goto(`/avisos/${ticket.id}`);
  await expect(heading(page, /Robledo/)).toBeVisible();
  await check(page, 'un aviso');
  await page.goto('/equipo');
  await page.getByRole('button', { name: 'Dar de alta' }).click();
  await check(page, 'el equipo, con errores');
});

test('cada pantalla tiene su título y el idioma es español', async ({ page, api }) => {
  const ticket = api.add();
  await page.goto('/entrar');
  const titles = [await titleOf(page, 'Entrar')];
  await enter(page, 'ana@example.com');
  titles.push(await titleOf(page, 'Avisos'));
  await page.goto(`/avisos/${ticket.id}`);
  titles.push(await titleOf(page, /Villanueva/));
  await page.goto('/equipo');
  titles.push(await titleOf(page, 'Equipo'));
  expect(new Set(titles).size, `Títulos: ${titles.join(', ')}`).toBe(4);
  await expect(page.locator('html')).toHaveAttribute('lang', 'es');
});

async function titleOf(page: Page, name: string | RegExp): Promise<string> {
  await expect(heading(page, name)).toBeVisible();
  return page.title();
}

test('se puede trabajar solo con el teclado', async ({ page, api }) => {
  api.add({ town: 'Robledo' });
  await enter(page, 'ana@example.com');
  const link = page.getByRole('link', { name: /Robledo/ });
  await expect(link).toBeVisible();
  for (let i = 0; i < 15 && !(await link.evaluate((l) => l === document.activeElement)); i++) await page.keyboard.press('Tab');
  await expect(link).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(heading(page, /Robledo/)).toBeVisible();
});
