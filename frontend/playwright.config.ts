import { defineConfig } from '@playwright/test';

// Each test starts its own API, which also serves the application that "npm run build" left in dist.
export default defineConfig({
  testDir: 'e2e',
  timeout: 20_000,
  expect: { timeout: 4_000 },
  fullyParallel: true,
  forbidOnly: !!process.env['CI'],
  reporter: [['list'], ['json', { outputFile: 'test-results/report.json' }]],
  use: { locale: 'es-ES', timezoneId: 'Europe/Madrid', actionTimeout: 4_000, trace: 'retain-on-failure' },
});
