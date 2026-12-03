import { defineConfig } from 'playwright/test';

export default defineConfig({
  testDir: './tests', testMatch: ['admin-player-metrics.spec.mjs', 'admin.spec.mjs', 'admin-mfa.spec.mjs', 'admin-worker.spec.mjs', 'admin-gifts.spec.mjs', 'admin-gift-codes.spec.mjs', 'gift-worker.spec.mjs', 'admin-maintenance.spec.mjs', 'maintenance-worker.spec.mjs', 'admin-analytics.spec.mjs', 'admin-events.spec.mjs', 'admin-card-events.spec.mjs', 'admin-titles.spec.mjs', 'admin-missions.spec.mjs', 'admin-clan-race.spec.mjs', 'admin-announcements.spec.mjs', 'admin-moderation.spec.mjs', 'admin-test-account.spec.mjs'],
  fullyParallel: false, workers: 1, timeout: 15000,
  expect: { timeout: 3000 },
  outputDir: '../.artifacts/admin-playwright',
  reporter: [['list']],
  use: { browserName: 'chromium', viewport: { width: 1440, height: 1000 }, trace: process.env.ADMIN_LIVE_SETTINGS ? 'off' : 'retain-on-failure' },
});
