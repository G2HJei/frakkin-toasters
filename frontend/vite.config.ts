/// <reference types="vitest/config" />
import { createHash } from 'node:crypto';
import { fileURLToPath } from 'node:url';
import { defineConfig, searchForWorkspaceRoot, type Plugin } from 'vite';
import react from '@vitejs/plugin-react';

// In dev, the backend runs on 8080 with the dev profile, which lets this origin open the game socket.
const backend = 'http://localhost:8080';

// The images live outside the app, at the repository's root (src/art). The build copies them, and the dev server
// may read them.
const materials = fileURLToPath(new URL('../materials-sorted', import.meta.url));

// Stamps the build's id into index.html, where the page (live/build.ts) and the backend (FrontendBuild) read it: a
// page of an older build reloads when it connects to a newer one. Every file the build makes is named by a hash of its
// content, so their names tell the builds apart, and the same sources stamp the same id. The dev server stamps none.
function buildStamp(): Plugin {
  return {
    name: 'frakkin-build-stamp',
    apply: 'build',
    transformIndexHtml: {
      order: 'post',
      handler(html, { bundle }) {
        const files = Object.keys(bundle ?? {}).sort();
        const id = createHash('sha256').update(files.join('\n')).digest('hex').slice(0, 16);
        return { html, tags: [{ tag: 'meta', attrs: { name: 'frakkin-build', content: id }, injectTo: 'head' }] };
      },
    },
  };
}

export default defineConfig({
  plugins: [react(), buildStamp()],
  server: {
    port: 5173,
    fs: {
      allow: [searchForWorkspaceRoot(process.cwd()), materials],
    },
    proxy: {
      '/api': backend,
      '/ws': { target: backend, ws: true },
      '/oauth2': backend,
      '/login/oauth2': backend,
    },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
    include: ['src/**/*.test.{ts,tsx}', 'scripts/**/*.test.mjs'],
  },
});
