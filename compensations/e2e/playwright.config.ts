import { defineConfig } from '@playwright/test';

// Starts the real application: the jar of api/, which also serves what "ng build" left in web/dist,
// against the PostgreSQL of compose.yaml.
export default defineConfig({
  testDir: 'tests',
  timeout: 20_000,
  expect: { timeout: 4_000 },
  forbidOnly: !!process.env['CI'],
  reporter: 'list',
  use: { baseURL: 'http://localhost:8090', locale: 'es-ES', timezoneId: 'Europe/Madrid', actionTimeout: 4_000, trace: 'retain-on-failure' },
  webServer: {
    command: 'java -jar target/compensations.jar',
    cwd: '../api',
    url: 'http://localhost:8090/api/credits?month=2027-01',
    timeout: 60_000,
    reuseExistingServer: !process.env['CI'],
  },
});
