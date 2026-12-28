import type { Rank } from '../labels/achievements';

type Point = readonly [x: number, y: number];

// the right half of a shape, by x from the pin's middle: the left one mirrors it
type Half = readonly Point[];

const ENAMEL = '#0b1220';
const METALS = {
  gold: { lit: '#ffd267', shaded: '#dd982b' },
  steel: { lit: '#f3f6f9', shaded: '#a7b3c0' },
  enamel: { lit: ENAMEL, shaded: ENAMEL },
};

type Part = readonly [metal: keyof typeof METALS, half: Half];

const TOP = 2;
const FOOT = 48;
const HEIGHT = 50;
const UPPER_SLOPE = 2;
const LOWER_SLOPE = 9 / 7;

function corner(top: number, foot: number): Point {
  const x = (foot - top) / (UPPER_SLOPE + LOWER_SLOPE);
  return [x, top + UPPER_SLOPE * x];
}

const diamond = (top: number, foot = FOOT): Half => [[0, top], corner(top, foot), [0, foot]];

const chevron = (top: number, thickness: number): Half => [[0, top], corner(top, FOOT), corner(top + thickness, FOOT), [0, top + thickness]];

function plate(place: number): Half {
  const [waist, y] = corner(TOP, FOOT);
  const near = waist + 1.7 + 5.4 * place;
  const far = near + 3.9;
  const [high, low] = [13, 42];
  const above = (y - high) / UPPER_SLOPE;
  const below = (low - y) / LOWER_SLOPE;
  return [[near - above, high], [far - above, high], [far, y], [far - below, low], [near - below, low], [near, y]];
}

const STAR: Half = [[0, 13], [1.6, 24], [5.2, 21.6], [3.8, 26.4], [8.6, 29.6], [3.8, 32.4], [4.8, 36.8], [1.6, 34.6], [0, 43]];

const FEATHERS: Half[] = [
  [[0, 11], [1.7, 24], [1, 31], [2.3, 36], [0, 43]],
  [[3.9, 19.5], [5.6, 28.2], [3.2, 34.4], [2.2, 31.4], [3.1, 26.4]],
  [[8.6, 25.6], [9.4, 30.2], [3.6, 38.6], [3.5, 36.4], [7, 30.6]],
];

const ring = (metal: Part[0]): Part[] => [
  [metal, diamond(TOP)],
  ['enamel', diamond(TOP + 5.8, FOOT - 3.8)],
];

const PHOENIX: Part[] = [...ring('gold'), ...FEATHERS.map((half): Part => ['steel', half])];

const PINS: Record<Rank, Part[]> = {
  Ensign: [...ring('steel'), ['gold', diamond(21, 41)]],
  Lieutenant: [['steel', chevron(TOP, 8)], ['gold', diamond(14)]],
  Captain: [['steel', chevron(TOP, 7)], ['steel', chevron(13, 7)], ['gold', diamond(24)]],
  Major: [['steel', chevron(TOP, 6)], ['steel', chevron(12, 6)], ['steel', chevron(22, 6)], ['gold', diamond(32)]],
  'Lieutenant Colonel': [...ring('steel'), ['gold', STAR]],
  Colonel: PHOENIX,
  Commander: [...PHOENIX, ['steel', plate(0)]],
  'Rear Admiral': [...PHOENIX, ['steel', plate(0)], ['gold', plate(1)]],
  Admiral: [...PHOENIX, ['steel', plate(0)], ['gold', plate(1)], ['gold', plate(2)]],
};

export function rankPinSvg(rank: Rank): string {
  const parts = PINS[rank];
  const middle = Math.ceil(Math.max(...parts.flatMap(([, half]) => half.map(([x]) => x)))) + 2;
  const path = (half: Half, side: number) => `M${half.map(([x, y]) => `${round(middle + side * x)} ${round(y)}`).join(' ')}z`;
  const both = (half: Half) => path(half, -1) + path(half, 1);
  // the lit color goes under the shaded half too, or a seam shows between them
  const facets = parts.map(([metal, half]) => `<path fill="${METALS[metal].lit}" d="${both(half)}"/><path fill="${METALS[metal].shaded}" d="${path(half, 1)}"/>`);
  return (
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${2 * middle} ${HEIGHT}" width="${2 * middle}" height="${HEIGHT}">` +
    `<path fill="${ENAMEL}" stroke="${ENAMEL}" stroke-width="2.4" stroke-linejoin="round" d="${parts.map(([, half]) => both(half)).join('')}"/>` +
    `${facets.join('')}</svg>`
  );
}

const round = (value: number) => Math.round(value * 100) / 100;
