import { defineConfig, devices } from '@playwright/test';

// Runs against the application with the dev profile: ./gradlew :backend:bootRun --args='--spring.profiles.active=dev'
// (or the Vite dev server, E2E_BASE_URL=http://localhost:5173).
export default defineConfig({
  testDir: 'e2e',
  timeout: 60_000,
  fullyParallel: false,
  workers: 1,
  reporter: [['list']],
  use: {
    baseURL: process.env.E2E_BASE_URL ?? 'http://localhost:8080',
    trace: 'retain-on-failure',
    // the table shows each game at once instead of playing it line by line; playback.spec.ts plays it
    contextOptions: { reducedMotion: 'reduce' },
  },
  // room for the sides beside a board as high as the window (layout.tsx's spaceOf): Desktop Chrome's 1280x720 has none,
  // and the mobile layout it gets shows the board alone until its switch picks another panel
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'], viewport: { width: 1600, height: 900 } } }],
});
