/// <reference types="vitest/config" />
import { createHash } from 'node:crypto';
import { createReadStream, readdirSync, statSync } from 'node:fs';
import { extname, join, relative, sep } from 'node:path';
import { fileURLToPath } from 'node:url';
import { defineConfig, type Plugin } from 'vite';
import react from '@vitejs/plugin-react';

// In dev, the backend runs on 8080 with the dev profile, which lets this origin open the game socket.
const backend = 'http://localhost:8080';

// The images and documents live in the assets repository, which GitHub Pages serves, and its mirror at this
// repository's root (agents/assets.md, src/art/assets.ts). The build lists the mirror's files and leaves index.html
// naming GitHub Pages; the dev server serves the mirror at a path named after the assets repository, and names it.
const assets = fileURLToPath(new URL('../assets', import.meta.url));
const ASSET_FILES = 'virtual:asset-files';
const LOCAL_ASSETS = '/frakkin-toasters-assets/';
const ASSETS_META = /(<meta name="frakkin-assets" content=")[^"]*(")/;
const ASSET_TYPES: Record<string, string> = {
  '.webp': 'image/webp',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.svg': 'image/svg+xml',
  '.pdf': 'application/pdf',
};

// the files in the mirror's folders, by their paths in it ("CrisisCard/WATER_SABOTAGED.webp"): its root holds the
// repository's own files (README.md, .nojekyll)
function listAssets(): string[] {
  return readdirSync(assets, { recursive: true, withFileTypes: true })
    .filter((entry) => entry.isFile() && entry.parentPath !== assets)
    .map((entry) => relative(assets, join(entry.parentPath, entry.name)).split(sep).join('/'))
    .sort();
}

function assetFiles(): Plugin {
  const resolved = `\0${ASSET_FILES}`;
  return {
    name: 'frakkin-asset-files',
    resolveId: (id) => (id === ASSET_FILES ? resolved : undefined),
    load: (id) => (id === resolved ? `export default ${JSON.stringify(listAssets())};` : undefined),
    configureServer(server) {
      server.watcher.add(assets);
      const relist = (file: string) => {
        const listed = server.moduleGraph.getModuleById(resolved);
        if (file.startsWith(assets + sep) && listed) {
          server.moduleGraph.invalidateModule(listed);
          server.ws.send({ type: 'full-reload' });
        }
      };
      server.watcher.on('add', relist);
      server.watcher.on('unlink', relist);
      server.middlewares.use(LOCAL_ASSETS, (request, response) => {
        const file = join(assets, decodeURIComponent(new URL(request.url ?? '/', 'http://local').pathname));
        if (!file.startsWith(assets + sep) || !statSync(file, { throwIfNoEntry: false })?.isFile()) {
          response.statusCode = 404;
          response.end();
          return;
        }
        response.setHeader('Content-Type', ASSET_TYPES[extname(file)] ?? 'application/octet-stream');
        response.setHeader('Cache-Control', 'no-cache');
        createReadStream(file).pipe(response);
      });
    },
    transformIndexHtml: (html, { server }) => (server ? html.replace(ASSETS_META, `$1${LOCAL_ASSETS}$2`) : html),
  };
}

// Stamps the build's id into index.html, where the page (live/build.ts) and the backend (FrontendBuild) read it: a
// page of an older build reloads once the server serves a newer one. Every file the build makes is named by a hash of
// its content, so their names tell the builds apart, and the same sources stamp the same id. The dev server stamps none.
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
  plugins: [react(), buildStamp(), assetFiles()],
  server: {
    port: 5173,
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
