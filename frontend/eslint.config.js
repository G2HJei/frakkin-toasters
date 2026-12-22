import js from '@eslint/js';
import { defineConfig, globalIgnores } from 'eslint/config';
import reactHooks from 'eslint-plugin-react-hooks';
import globals from 'globals';
import tseslint from 'typescript-eslint';

export default defineConfig([
  // .gradle holds the Node that Gradle downloads
  globalIgnores(['.gradle/', 'build/', 'dist/', 'playwright-report/', 'test-results/', 'src/wire/types.ts']),
  js.configs.recommended,
  tseslint.configs.recommended,
  {
    rules: {
      // a leading _ marks a name left unused on purpose, as it does for tsc
      '@typescript-eslint/no-unused-vars': ['error', { argsIgnorePattern: '^_', varsIgnorePattern: '^_' }],
    },
  },
  {
    // the rules that read the types, for every file tsconfig.json includes
    files: ['**/*.{ts,tsx}'],
    languageOptions: { parserOptions: { projectService: true, tsconfigRootDir: import.meta.dirname } },
    rules: {
      '@typescript-eslint/no-floating-promises': 'error',
      // React's handlers and TanStack Query's callbacks may return a promise nobody waits for
      '@typescript-eslint/no-misused-promises': ['error', { checksVoidReturn: { attributes: false, properties: false } }],
      '@typescript-eslint/no-unnecessary-type-assertion': 'error',
    },
  },
  {
    files: ['src/**/*.{ts,tsx}'],
    extends: [reactHooks.configs.flat.recommended],
    rules: {
      // Both are for the React Compiler, which the build doesn't run: the table keeps the latest values in refs as it
      // renders, and some effects set a state to follow the game or a store.
      'react-hooks/refs': 'off',
      'react-hooks/set-state-in-effect': 'off',
    },
  },
  // tsc checks the names in the TypeScript files, so only the plain scripts need their globals
  { files: ['public/sw.js'], languageOptions: { globals: globals.serviceworker } },
  // Playwright runs the functions a script gives page.evaluate in the browser
  { files: ['scripts/**/*.mjs'], languageOptions: { globals: { ...globals.node, ...globals.browser } } },
]);
