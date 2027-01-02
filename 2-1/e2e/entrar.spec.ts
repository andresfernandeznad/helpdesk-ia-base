import { enter, expect, fillLogin, heading, test } from './helpdesk.ts';

test('sin entrar, un aviso lleva a la entrada, y después al aviso', async ({ page, api }) => {
  const ticket = api.add({ town: 'Robledo' });
  await page.goto(`/avisos/${ticket.id}`);
  await expect(heading(page, 'Entrar')).toBeVisible();
  expect(api.requests('GET', /^\/tickets/), 'No se piden avisos sin saber quién ha entrado').toHaveLength(0);

  await fillLogin(page, 'ana@example.com');
  await expect(page).toHaveURL(new RegExp(`/avisos/${ticket.id}$`));
  await expect(heading(page, /Robledo/)).toBeVisible();
});

test('un enlace preparado por otra persona no te saca de la aplicación', async ({ page, baseURL }) => {
  await page.goto('/avisos?status=OPEN');
  await expect(heading(page, 'Entrar')).toBeVisible();
  // The same link, but with the address of another site wherever the application keeps the way back
  const link = new URL(page.url());
  for (const name of [...link.searchParams.keys()]) link.searchParams.set(name, '//localhost:1/trampa');
  await page.goto(link.href);
  await fillLogin(page, 'ana@example.com');
  await expect(page.getByRole('button', { name: 'Salir' })).toBeVisible();
  expect(new URL(page.url()).origin).toBe(baseURL);
});

test('con la contraseña mal, lo dice y no borra el correo', async ({ page }) => {
  await page.goto('/entrar');
  await fillLogin(page, 'ana@example.com', 'esta no es la buena');
  await expect(page.getByRole('alert').filter({ hasText: 'Correo o contraseña incorrectos' })).toBeVisible();
  await expect(page.getByLabel('Correo')).toHaveValue('ana@example.com');
});

test('tras demasiados intentos, pide esperar', async ({ page, api }) => {
  api.troubles.push({ when: (r) => r.path === '/session' && r.method === 'POST', status: 429 });
  await page.goto('/entrar');
  await fillLogin(page, 'ana@example.com');
  await expect(page.getByRole('alert').filter({ hasText: 'Demasiados intentos' })).toBeVisible();
});

test('recargar la página no te echa', async ({ page, api }) => {
  api.add({ town: 'Robledo' });
  await enter(page, 'ana@example.com');
  await page.reload();
  await expect(page.getByRole('link', { name: /Robledo/ })).toBeVisible();
});

test('salir cierra la sesión en el servidor', async ({ page, api }) => {
  await enter(page, 'ana@example.com');
  await page.getByRole('button', { name: 'Salir' }).click();
  await expect(heading(page, 'Entrar')).toBeVisible();
  expect(api.requests('DELETE', '/session')).toHaveLength(1);
  await expect(page.getByRole('button', { name: 'Salir' }), 'Ya no hay nadie dentro').toHaveCount(0);
  await expect(page.getByRole('link', { name: 'Equipo' })).toHaveCount(0);
  await page.goto('/avisos');
  await expect(heading(page, 'Entrar')).toBeVisible();
});

test('si no se puede cerrar la sesión, lo dice: sigue abierta', async ({ page, api }) => {
  await enter(page, 'ana@example.com');
  api.troubles.push({ when: (r) => r.method === 'DELETE', status: 500 });
  await page.getByRole('button', { name: 'Salir' }).click();
  await expect(page.getByRole('alert').filter({ hasText: /\S/ }).first()).toBeVisible();
  await expect(page.getByRole('button', { name: 'Salir' })).toBeVisible();
});

test('si el servidor falla al entrar, no culpa a la contraseña', async ({ page, api }) => {
  api.troubles.push({ when: (r) => r.path === '/session' && r.method === 'POST', status: 500 });
  await page.goto('/entrar');
  await fillLogin(page, 'ana@example.com');
  await expect(page.getByRole('alert').filter({ hasText: /\S/ }).first()).toBeVisible();
  await expect(page.getByText('Correo o contraseña incorrectos')).toHaveCount(0);
});

test('si el servidor no responde al abrir, no dice que hayas salido', async ({ page, api }) => {
  const ticket = api.add({ town: 'Robledo' });
  await enter(page, 'ana@example.com');
  api.troubles.push({ when: (r) => r.path === '/session', times: Infinity, status: 503 });
  await page.goto(`/avisos/${ticket.id}`);
  await expect(page.getByRole('alert').filter({ hasText: 'No hay conexión con el servidor' })).toBeVisible();
  await expect(heading(page, 'Entrar')).toHaveCount(0);

  api.troubles.length = 0;
  await page.getByRole('button', { name: 'Reintentar' }).click();
  await expect(heading(page, /Robledo/)).toBeVisible();
});
