// The places of everything on the board, in its own pixels, measured on the images in the *.layout.json files. Where
// the Cylon locations lie, and which boards come with them, depends on the objective (layoutFor). A test checks that
// every Location of the schema has a place.
// Galactica's bow points left: Cylon ships appear in front of it (Space 7–8), civilian ships behind it (Space 1). The
// Cylon Fleet board's areas sit at the clock positions of the Galactica areas they lead to.
import type { BoardLabel } from '../../labels/board';
import type { Location } from '../../wire/types';
import printed from './board.layout.json';
import overlay from './cylon-locations.layout.json';
import demetrius from './demetrius.layout.json';
import newCapricaBoard from './new-caprica.layout.json';
import rebelBasestar from './rebel-basestar.layout.json';
import type { ResourceName } from './resources';

export const BOARD_WIDTH = printed.width;
export const BOARD_HEIGHT = printed.height;

export type BoardArea =
  | 'galactica'
  | 'galacticaSpace'
  | 'colonialOne'
  | 'pegasus'
  | 'cylon'
  | 'cylonFleet'
  | 'cylonFleetSpace'
  | 'demetrius'
  | 'rebelBasestar'
  | 'newCaprica';

export interface Place {
  x: number;
  y: number;
  width: number;
  height: number;
  area: BoardArea;
}

export interface Box {
  x: number;
  y: number;
  width: number;
  height: number;
}

export interface Point {
  x: number;
  y: number;
}

// the json's boxes are [x, y, width, height], and a location's ends with its BoardArea
type Printed = readonly (number | string)[];

const box = (x: number, y: number, width: number, height: number): Box => ({ x, y, width, height });
const printedBox = ([x, y, width, height]: Printed): Box => box(x as number, y as number, width as number, height as number);
const printedPlace = (value: Printed): Place => ({ ...printedBox(value), area: value[4] as BoardArea });

function byName<T>(entries: Record<string, Printed>, read: (value: Printed) => T): Record<string, T> {
  return Object.fromEntries(Object.entries(entries).map(([name, value]) => [name, read(value)]));
}

const BOARD_PLACES = {
  ...byName(printed.locations, printedPlace),
  ...byName(printed.spaceAreas, printedPlace),
} as Partial<Record<Location, Place>>;

const BOARD_TITLES = byName(printed.locationTitles, printedBox) as Partial<Record<Location, Box>>;

// a slot whose place depends on the objective: the objective's entry, or the default for any other. New Caprica lays
// the Cylon locations where Earth does from the start: its board takes the room under them once its phase begins.
const OBJECTIVE_LAYOUTS = ['EARTH', 'NEW_CAPRICA'] as const;
type ObjectiveLayout = (typeof OBJECTIVE_LAYOUTS)[number];
type PerObjective<T> = { default: T } & Record<ObjectiveLayout, T>;

function objectiveLayout(objective: string | null | undefined): ObjectiveLayout | 'default' {
  return OBJECTIVE_LAYOUTS.find((known) => known === objective) ?? 'default';
}

function forObjective<T>(slot: PerObjective<T>, objective: string | null | undefined): T {
  return slot[objectiveLayout(objective)];
}

const moved = (at: Box, by: Point): Box => ({ ...at, x: at.x + by.x, y: at.y + by.y });

function placed(image: { locations: Record<string, Printed>; locationTitles: Record<string, Printed> }, at: Point) {
  return {
    locations: Object.fromEntries(Object.entries(byName(image.locations, printedPlace)).map(([name, place]) => [name, { ...place, ...moved(place, at) }])),
    titles: Object.fromEntries(Object.entries(byName(image.locationTitles, printedBox)).map(([name, title]) => [name, moved(title, at)])),
  };
}

export type ShipBoard = 'DEMETRIUS' | 'REBEL_BASESTAR';

export const SHIP_BOARDS: ShipBoard[] = ['DEMETRIUS', 'REBEL_BASESTAR'];

export interface ShipBox {
  box: Box;
  images: Record<ShipBoard, Box>;
  label: Point;
  button: Box;
  boards: Record<ShipBoard, Location[]>;
}

export type CivilianStack = 'PREPARED' | 'LOCKED';

export interface NewCapricaBoard {
  image: Box;
  stacks: Record<CivilianStack, Box>;
  stackPictures: Record<CivilianStack, Box>;
  forces: Partial<Record<Location, Box>>;
}

export interface BoardLayout {
  locations: Record<Location, Place>;
  titles: Partial<Record<Location, Box>>;
  cylonLocations: Box;
  cylonReserves: Box;
  labels: Partial<Record<BoardLabel, Point>>;
  shipBox: ShipBox | null;
  newCaprica: NewCapricaBoard | null;
}

function shipBoxOf(objective: string | null | undefined): ShipBox | null {
  if (objective !== 'EARTH') {
    return null;
  }
  const box = printedBox(printed.slots.shipBox);
  const atBottom = ({ width, height }: { width: number; height: number }) => ({ x: box.x, y: box.y + box.height - height, width, height });
  const [labelX, labelY] = printed.slots.shipLabel;
  return {
    box,
    images: { DEMETRIUS: atBottom(demetrius), REBEL_BASESTAR: atBottom(rebelBasestar) },
    label: { x: labelX, y: labelY },
    button: printedBox(printed.slots.shipButton),
    boards: { DEMETRIUS: Object.keys(demetrius.locations) as Location[], REBEL_BASESTAR: Object.keys(rebelBasestar.locations) as Location[] },
  };
}

function newCapricaOf(objective: string | null | undefined): NewCapricaBoard | null {
  if (objective !== 'NEW_CAPRICA') {
    return null;
  }
  const image = printedBox(printed.slots.newCapricaBoard);
  const at = (value: Printed) => moved(printedBox(value), image);
  const byStack = (entries: Record<string, Printed>) => byName(entries, at) as Record<CivilianStack, Box>;
  return {
    image,
    stacks: byStack(newCapricaBoard.stacks),
    stackPictures: byStack(newCapricaBoard.stackPictures),
    forces: byName(newCapricaBoard.forces, at),
  };
}

const layouts = new Map<string, BoardLayout>();

/** The board's places under an objective: the table reads it once per game, so everything uses the same one. */
export function layoutFor(objective: string | null | undefined): BoardLayout {
  const key = objectiveLayout(objective);
  const known = layouts.get(key);
  if (known) {
    return known;
  }
  const [x, y] = forObjective(printed.slots.cylonLocations as PerObjective<number[]>, objective);
  const at = { x, y };
  const reserves = printedBox(forObjective(printed.slots.cylonReserves as PerObjective<number[]>, objective));
  const shipBox = shipBoxOf(objective);
  const newCaprica = newCapricaOf(objective);
  const parts = [
    placed(overlay, at),
    ...(shipBox ? [placed(demetrius, shipBox.images.DEMETRIUS), placed(rebelBasestar, shipBox.images.REBEL_BASESTAR)] : []),
    ...(newCaprica ? [placed(newCapricaBoard, newCaprica.image)] : []),
  ];
  const [labelX, labelY] = forObjective(printed.slots.cylonLocationsLabel as PerObjective<number[]>, objective);
  const layout: BoardLayout = {
    locations: Object.assign({ ...BOARD_PLACES }, ...parts.map((part) => part.locations)) as Record<Location, Place>,
    titles: Object.assign({ ...BOARD_TITLES }, ...parts.map((part) => part.titles)) as Partial<Record<Location, Box>>,
    cylonLocations: box(x, y, overlay.width, overlay.height),
    cylonReserves: reserves,
    labels: {
      ...printed.labels,
      cylonReserves: { x: reserves.x + reserves.width / 2, y: reserves.y - 3 },
      cylonLocations: { x: labelX, y: labelY },
      ...(newCaprica ? { newCaprica: { x: newCaprica.image.x + newCapricaBoard.label[0], y: newCaprica.image.y + newCapricaBoard.label[1] } } : {}),
    },
    shipBox,
    newCaprica,
  };
  layouts.set(key, layout);
  return layout;
}

export const SPACE_SECTORS = printed.spaceSectors as Partial<Record<Location, string>>;

export function sectorPoints(name: Location): Point[] {
  return (SPACE_SECTORS[name] ?? '').split(' ').filter(Boolean).map((pair) => {
    const [x, y] = pair.split(',').map(Number);
    return { x, y };
  });
}

export type ShipModel = keyof typeof printed.shipOutlines;
export const SHIP_OUTLINES: Record<ShipModel, string> = printed.shipOutlines;

export type PieceName = keyof typeof printed.pieces;
export const PIECES = Object.fromEntries(Object.entries(printed.pieces).map(([name, value]) => [name, printedBox(value)])) as Record<PieceName, Box>;

export interface SpaceMarks {
  halos: { cx: number; cy: number; rx: number; ry: number }[];
  lines: { x1: number; y1: number; x2: number; y2: number }[];
}

export const SPACE_MARKS = Object.fromEntries(
  Object.entries(printed.spaceMarks).map(([model, { halos, lines }]) => [
    model,
    {
      halos: halos.map(([cx, cy, rx, ry]) => ({ cx, cy, rx, ry })),
      lines: lines.map(([x1, y1, x2, y2]) => ({ x1, y1, x2, y2 })),
    },
  ]),
) as Record<ShipModel, SpaceMarks>;

export const JUMP_TRACK: Record<string, Point> = printed.tracks.jump;
export const PURSUIT_TRACK: Record<string, Point> = printed.tracks.pursuit;
// the word the jump track ends with
export const JUMP_WORD: Box = { x: 700, y: 1383, width: 66, height: 36 };
export const BOARDING_TRACK: Record<string, Point> = printed.tracks.boarding;


export const RESOURCES: Record<ResourceName, Box> = {
  fuel: printedBox(printed.resources.fuel),
  food: printedBox(printed.resources.food),
  morale: printedBox(printed.resources.morale),
  population: printedBox(printed.resources.population),
};


export const LAUNCH_TUBES: Partial<Record<Location, Box>> = Object.fromEntries(
  Object.entries(printed.slots)
    .filter(([name]) => name.startsWith('launch.'))
    .map(([name, value]) => [name.slice('launch.'.length), printedBox(value as Printed)]),
);

export const SPACE_NUMBERS: Partial<Record<Location, Box>> = Object.fromEntries(
  Object.entries(printed.slots)
    .filter(([name]) => name.startsWith('number.'))
    .map(([name, value]) => [name.slice('number.'.length), printedBox(value as Printed)]),
);

export const AREA_NUMBERS = Object.fromEntries(
  Object.entries({ ...printed.galacticaNumbers, ...printed.areaNumbers }).map(([name, [x, y]]) => [name, { x, y }]),
) as Partial<Record<Location, Point>>;

export const DISTANCE = printed.slots.distanceTraveled;

export const SLOTS = {
  decks: printedBox(printed.slots.decks),
  objective: printedBox(printed.slots.objective),
  damagedVipers: printedBox(printed.slots.damagedVipers),
  shipReserves: printedBox(printed.slots.shipReserves),
  boardingParty: printedBox(printed.slots.boardingParty),
  criticalDamage: printedBox(printed.slots.criticalDamage),
  inPlay: box(785, 1262, 110, 155),
  crossroads: box(176, 24, 140, 100),
};

export const BOARD_BUTTONS = { width: 328, height: 136 };

export const CYLON_SUPPLY: { type: string; dx: number; size: [number, number] }[] = [
  { type: 'BASESTAR', dx: 12, size: [110, 58] },
  { type: 'RAIDER', dx: 148, size: [64, 42] },
  { type: 'HEAVY_RAIDER', dx: 258, size: [86, 27] },
  { type: 'CENTURION', dx: 386, size: [32, 50] },
];

export function isSpace(location: string | null | undefined): boolean {
  const place = location ? BOARD_PLACES[location as Location] : undefined;
  return place?.area === 'galacticaSpace' || place?.area === 'cylonFleetSpace';
}
