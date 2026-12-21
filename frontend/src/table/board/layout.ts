// Where everything lies on the board, in its own pixels (2003×2317). The board is a tiled starfield with its pieces on
// it, each an image of its own (PIECES): the ships with their location cards, and the two tracks. board.layout.json,
// measured on the picture the pieces were cut from, has what they print: the location cards and the panels their names
// are printed in, the space areas (the box their ships lie in, and the whole sector their lines cut out), the outlines
// of the Galactica and basestar models, the tracks, the resources and the reserves, and what the board draws around each
// ship (SPACE_MARKS). The Cylon locations are an overlay of their own (cylon-locations.webp, measured in
// cylon-locations.layout.json), as the Cylon Locations overlay is a piece of its own on the table: where it lies, and the
// Cylon reserves' frame with it, depends on the objective (layoutFor). The free starfield for the little that has no
// slot is below. Under Earth the ship box under the Cylon locations shows Demetrius or the Rebel Basestar, each measured
// in its own image's layout (demetrius.layout.json, rebel-basestar.layout.json); under New Caprica its board lies in
// Colonial One's place and the room above it during its phase (new-caprica.layout.json). A test checks that every
// Location of the schema has a place here.
//
// Galactica's bow points left: the area in front of it (Space 7–8, at 9 o'clock, where Cylon ships appear) is the
// strip at the bow, the one behind it (Space 1, at 3 o'clock, where civilian ships appear) the strip at the stern, the
// others clockwise. The Cylon Fleet board's areas sit around the basestar at the clock positions of the Galactica areas
// they lead to.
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

// the location cards printed on the board, and the space areas: the box their ships are laid out in
const BOARD_PLACES = {
  ...byName(printed.locations, printedPlace),
  ...byName(printed.spaceAreas, printedPlace),
} as Partial<Record<Location, Place>>;

// the panel each location's name is printed in, under its picture
const BOARD_TITLES = byName(printed.locationTitles, printedBox) as Partial<Record<Location, Box>>;

// a slot whose place depends on the objective: the objective's entry, or the default for any other. New Caprica lays
// the Cylon locations where Earth does from the start, its board taking the room under them once its phase begins.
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

// an image's locations and their name panels, moved from its own pixels to where it lies on the board
function placed(image: { locations: Record<string, Printed>; locationTitles: Record<string, Printed> }, at: Point) {
  return {
    locations: Object.fromEntries(Object.entries(byName(image.locations, printedPlace)).map(([name, place]) => [name, { ...place, ...moved(place, at) }])),
    titles: Object.fromEntries(Object.entries(byName(image.locationTitles, printedBox)).map(([name, title]) => [name, moved(title, at)])),
  };
}

export type ShipBoard = 'DEMETRIUS' | 'REBEL_BASESTAR';

export const SHIP_BOARDS: ShipBoard[] = ['DEMETRIUS', 'REBEL_BASESTAR'];

/** Under Earth: the box that shows one of the two ships' boards in full, and the button that stands for the other. */
export interface ShipBox {
  box: Box;
  // where each board's image lies: at the bottom of the box, Demetrius filling it
  images: Record<ShipBoard, Box>;
  // the middle of the shown board's name label, above its hull
  label: Point;
  // the button's top left and width: its height grows with who is aboard
  button: Box;
  // the locations on each board
  boards: Record<ShipBoard, Location[]>;
}

export type CivilianStack = 'PREPARED' | 'LOCKED';

/** Under New Caprica: its board, which the table shows during the phase, in Colonial One's place. */
export interface NewCapricaBoard {
  image: Box;
  // the boxes of the two stacks, and the pictures in them their piles lie on
  stacks: Record<CivilianStack, Box>;
  stackPictures: Record<CivilianStack, Box>;
  // the slot each location of the occupation forces' track has for its tokens
  forces: Partial<Record<Location, Box>>;
}

export interface BoardLayout {
  // the location cards and the space areas, the Cylon locations at the overlay's place
  locations: Record<Location, Place>;
  // the panel each location's name is printed in
  titles: Partial<Record<Location, Box>>;
  // where cylon-locations.png lies
  cylonLocations: Box;
  // the Cylon reserves' frame, which the board draws
  cylonReserves: Box;
  // the middle of each section's label, the Cylon reserves' on its frame's top edge
  labels: Partial<Record<BoardLabel, Point>>;
  // Earth's ship box, whose two boards' locations lie in the same place: the table draws the shown one's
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
    forces: byName(newCapricaBoard.forces, at) as Partial<Record<Location, Box>>,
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
    } as Partial<Record<BoardLabel, Point>>,
    shipBox,
    newCaprica,
  };
  layouts.set(key, layout);
  return layout;
}

// the whole of each space area, as the printed sector lines cut it out of its board: polygon points
export const SPACE_SECTORS = printed.spaceSectors as Partial<Record<Location, string>>;

export function sectorPoints(name: Location): Point[] {
  return (SPACE_SECTORS[name] ?? '').split(' ').filter(Boolean).map((pair) => {
    const [x, y] = pair.split(',').map(Number);
    return { x, y };
  });
}

// the outline of the ship model a board's space areas lie around, which a lit area stops at: SVG paths
export type ShipModel = keyof typeof printed.shipOutlines;
export const SHIP_OUTLINES: Record<ShipModel, string> = printed.shipOutlines;

// the board's images on the starfield, each where it lies
export type PieceName = keyof typeof printed.pieces;
export const PIECES = Object.fromEntries(Object.entries(printed.pieces).map(([name, value]) => [name, printedBox(value)])) as Record<PieceName, Box>;

// what the board draws around each ship model, under its image: its two halos and the sector lines its space areas lie
// between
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
export const BOARDING_TRACK: Record<string, Point> = printed.tracks.boarding;


// the resources in a row, each its icon and the strip of pips after it (nothing is printed there)
export const RESOURCES: Record<ResourceName, Box> = {
  fuel: printedBox(printed.resources.fuel),
  food: printedBox(printed.resources.food),
  morale: printedBox(printed.resources.morale),
  population: printedBox(printed.resources.population),
};


// the printed launch tubes at the stern, which the ships of their area leave free
export const LAUNCH_TUBES: Partial<Record<Location, Box>> = Object.fromEntries(
  Object.entries(printed.slots)
    .filter(([name]) => name.startsWith('launch.'))
    .map(([name, value]) => [name.slice('launch.'.length), printedBox(value as Printed)]),
);

// the area numbers inside the Cylon Fleet board's side areas (the others lie outside theirs), which their ships leave
// clear
export const SPACE_NUMBERS: Partial<Record<Location, Box>> = Object.fromEntries(
  Object.entries(printed.slots)
    .filter(([name]) => name.startsWith('number.'))
    .map(([name, value]) => [name.slice('number.'.length), printedBox(value as Printed)]),
);

// the middle of each space area's number, by the ends of its board's sector lines and halfway down the sides
export const AREA_NUMBERS = Object.fromEntries(
  Object.entries({ ...printed.galacticaNumbers, ...printed.areaNumbers }).map(([name, [x, y]]) => [name, { x, y }]),
) as Partial<Record<Location, Point>>;

// the destinations tuck under the objective, a strip of each showing its distance below it
export const DISTANCE = printed.slots.distanceTraveled;

export const SLOTS = {
  // the decks button, at the top of the objective's column, and the Objective Card under it
  decks: printedBox(printed.slots.decks),
  objective: printedBox(printed.slots.objective),
  // the reserves' frames, which the board draws
  damagedVipers: printedBox(printed.slots.damagedVipers),
  shipReserves: printedBox(printed.slots.shipReserves),
  // not printed: the Boarding Party track lies over Galactica's hull
  boardingParty: printedBox(printed.slots.boardingParty),
  // not printed: the "Critical damage" plate lies on the hull plating above the Armory, between the Research Lab and
  // the Brig, while Galactica is critically damaged
  criticalDamage: printedBox(printed.slots.criticalDamage),
  // no printed slot: the free starfield
  inPlay: box(785, 1262, 110, 155),
  // not printed: the Ionian Nebula's Crossroads switch, the decks button's size, right of it in the free starfield
  crossroads: box(176, 24, 140, 100),
};

// the board's top left corner the decks button and the Crossroads switch take, with a margin as wide as the gap between
// them, over either board the column shows (BoardButtons)
export const BOARD_BUTTONS = { width: 328, height: 136 };

// The supply in the Cylon reserves, a pile per kind side by side: how far into the frame the pile lies and the size of
// its pieces.
export const CYLON_SUPPLY: { type: string; dx: number; size: [number, number] }[] = [
  { type: 'BASESTAR', dx: 12, size: [110, 58] },
  { type: 'RAIDER', dx: 148, size: [64, 42] },
  { type: 'HEAVY_RAIDER', dx: 258, size: [86, 27] },
  { type: 'CENTURION', dx: 386, size: [32, 50] },
];

// the space areas lie where they are printed, whatever the objective
export function isSpace(location: string | null | undefined): boolean {
  const place = location ? BOARD_PLACES[location as Location] : undefined;
  return place?.area === 'galacticaSpace' || place?.area === 'cylonFleetSpace';
}
