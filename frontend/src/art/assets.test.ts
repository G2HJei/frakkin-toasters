import { describe, expect, it, vi } from 'vitest';

vi.mock('virtual:asset-files', () => ({
  default: [
    'Board/galactica.webp',
    'CrisisCard/WATER_SABOTAGED.webp',
    'CrisisCard/WATER_SABOTAGED-v10.webp',
    'CrisisCard/WATER_SABOTAGED-v2.webp',
    'Rules/Battlestar_Galactica_CR2-0.pdf',
  ],
}));

async function assetsUnder(base: string | null) {
  document.head.innerHTML = base ? `<meta name="frakkin-assets" content="${base}">` : '';
  vi.resetModules();
  return import('./assets');
}

describe('assets', () => {
  it('names an asset by its path without its version and extension, and gives its newest version', async () => {
    const { assetNames, findAssetUrl } = await assetsUnder('https://assets.frakkintoasters.com/');

    expect(assetNames().sort()).toEqual(['Board/galactica', 'CrisisCard/WATER_SABOTAGED', 'Rules/Battlestar_Galactica_CR2-0']);
    expect(findAssetUrl('CrisisCard/WATER_SABOTAGED')).toBe('https://assets.frakkintoasters.com/CrisisCard/WATER_SABOTAGED-v10.webp');
    expect(findAssetUrl('Rules/Battlestar_Galactica_CR2-0')).toBe('https://assets.frakkintoasters.com/Rules/Battlestar_Galactica_CR2-0.pdf');
  });

  it('loads from the path a local server serves the mirror at when index.html names none', async () => {
    const { assetUrl } = await assetsUnder(null);

    expect(assetUrl('Board/galactica')).toBe('/frakkin-toasters-assets/Board/galactica.webp');
  });

  it('has no URL for what the assets lack, and throws where the code needs it', async () => {
    const { assetUrl, findAssetUrl } = await assetsUnder('/frakkin-toasters-assets/');

    expect(findAssetUrl('Board/pegasus')).toBeUndefined();
    expect(() => assetUrl('Board/pegasus')).toThrow('No asset Board/pegasus');
  });
});
