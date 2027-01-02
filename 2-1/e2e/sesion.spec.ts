import { enter, expect, fillLogin, heading, test } from './helpdesk.ts';

test('si la sesión caduca mientras trabajas, te lo dice y te devuelve a donde estabas', async ({ page, api }) => {
  const ticket = api.add({ town: 'Robledo' });
  await enter(page, 'ana@example.com');
  await expect(page.getByRole('link', { name: /Robledo/ })).toBeVisible();
  api.endSessions();
  await page.getByRole('link', { name: /Robledo/ }).click();

  await expect(heading(page, 'Entrar')).toBeVisible();
  await expect(page.getByText(/sesión ha terminado/)).toBeVisible();
  await expect(page.getByRole('button', { name: 'Salir' }), 'Ya no hay nadie dentro').toHaveCount(0);
  await fillLogin(page, 'ana@example.com');
  await expect(page).toHaveURL(new RegExp(`/avisos/${ticket.id}$`));
  await expect(page.getByText(/sesión ha terminado/)).toHaveCount(0);
});

test('quien abre la aplicación por primera vez no ha perdido ninguna sesión', async ({ page }) => {
  await page.goto('/avisos');
  await expect(heading(page, 'Entrar')).toBeVisible();
  await expect(page.getByText(/sesión ha terminado/)).toHaveCount(0);
});

test('en un ordenador compartido, el siguiente no ve nada del anterior', async ({ page, api }) => {
  api.add({ town: 'Robledo', assignee: null });
  api.add({ town: 'Villar', assignee: 'luis@example.com' });
  await enter(page, 'ana@example.com');
  await expect(page.getByRole('link', { name: 'Equipo' })).toBeVisible();
  await page.getByRole('button', { name: 'Salir' }).click();
  await expect(heading(page, 'Entrar')).toBeVisible();

  api.troubles.push({ when: (r) => r.path === '/tickets', delay: 800 });
  await fillLogin(page, 'luis@example.com');
  await expect(page.getByText('Cargando')).toBeVisible();
  await expect(page.getByText('Robledo')).toHaveCount(0);
  await expect(page.getByRole('link', { name: 'Equipo' })).toHaveCount(0);
  await expect(page.getByRole('link', { name: /Villar/ })).toBeVisible();
  await expect(page.getByText('Robledo')).toHaveCount(0);
});
