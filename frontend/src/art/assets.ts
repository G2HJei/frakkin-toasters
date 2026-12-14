// The images and documents the pages show are the files of the assets repository, which GitHub Pages serves, and of
// its mirror at this repository's root, assets/ (agents/assets.md). index.html names the base they load from: GitHub
// Pages, or the mirror where a local server serves it (StaticResources, vite.config.ts). The list comes from the mirror.
import ASSET_FILES from 'virtual:asset-files';

// where a local server serves the mirror, named after the assets repository
const LOCAL_BASE = '/frakkin-toasters-assets/';

const BASE = document.querySelector<HTMLMetaElement>('meta[name="frakkin-assets"]')?.content || LOCAL_BASE;

// A changed file is renamed to its next version ("-v2" before the extension), as GitHub Pages lets browsers keep a
// file for minutes under its name. A file without a version is the first.
const VERSIONED = /^(.+?)(?:-v(\d+))?\.\w+$/;

// "CrisisCard/WATER_SABOTAGED" -> the URL of its newest file, e.g. ".../CrisisCard/WATER_SABOTAGED-v2.webp"
const NEWEST = new Map<string, { version: number; url: string }>();
for (const file of ASSET_FILES) {
  const match = VERSIONED.exec(file);
  if (!match) {
    continue;
  }
  const [, name, version] = match;
  const number = version ? Number(version) : 1;
  if ((NEWEST.get(name)?.version ?? 0) < number) {
    NEWEST.set(name, { version: number, url: BASE + file.split('/').map(encodeURIComponent).join('/') });
  }
}

/** Every asset, by its path in the repository without its version and extension. */
export function assetNames(): string[] {
  return [...NEWEST.keys()];
}

export function findAssetUrl(name: string): string | undefined {
  return NEWEST.get(name)?.url;
}

/** An asset the code can't do without, e.g. a piece of the board. */
export function assetUrl(name: string): string {
  const url = findAssetUrl(name);
  if (!url) {
    throw new Error(`No asset ${name} in assets/`);
  }
  return url;
}
