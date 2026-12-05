import { fileURLToPath } from 'node:url';

import { defineConfig, mergeConfig } from 'vitest/config';

import viteConfig from './vite.config.ts';

export default mergeConfig(
  viteConfig,
  defineConfig({
    test: {
      globals: true,
      environment: 'happy-dom',
      setupFiles: [fileURLToPath(new URL('./src/main/webapp/app/setup-tests.ts', import.meta.url))],
      coverage: {
        provider: 'v8',
        // Every production file counts, loaded by a test or not. Paths are relative to Vite's root, src/main/webapp.
        include: ['app/**/*.{ts,tsx}'],
        exclude: ['app/**/*.spec.{ts,tsx}', 'app/**/*.d.ts', 'app/setup-tests.ts', 'app/**/*.fixture.ts', 'app/**/*.test-store.ts'],
        // The floor is what the suite reaches today, rounded down: it stops coverage falling, nothing more.
        thresholds: {
          statements: 75,
          branches: 66,
          functions: 77,
          lines: 76,
        },
        reportsDirectory: fileURLToPath(new URL('./target/test-results/lcov-report', import.meta.url)),
      },
    },
  }),
);
