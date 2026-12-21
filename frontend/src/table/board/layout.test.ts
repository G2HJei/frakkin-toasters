import { describe, expect, it } from 'vitest';
import overlay from './cylon-locations.layout.json';
import { BOARD_BUTTONS, BOARD_HEIGHT, BOARD_WIDTH, CYLON_SUPPLY, DISTANCE, layoutFor, PIECES, SLOTS, type Box } from './layout';

const CYLON_LOCATIONS = Object.keys(overlay.locations);

const inside = (inner: Box, outer: Box) =>
  inner.x >= outer.x && inner.y >= outer.y && inner.x + inner.width <= outer.x + outer.width && inner.y + inner.height <= outer.y + outer.height;

const apart = (one: Box, other: Box) =>
  one.x + one.width <= other.x || other.x + other.width <= one.x || one.y + one.height <= other.y || other.y + other.height <= one.y;

const BOARD: Box = { x: 0, y: 0, width: BOARD_WIDTH, height: BOARD_HEIGHT };

// half a section label's height (BoardSvg's LABEL_HEIGHT)
const LABEL_HALF = 15;

// the objective's column: the decks button, the Objective Card, and the destination strips under it, which close up
// past 8 and end, with their total, above Colonial One
const COLUMN: Box = { x: SLOTS.decks.x, y: SLOTS.decks.y, width: SLOTS.decks.width, height: 720 - SLOTS.decks.y };

// a pile of the supply at its fullest, its pieces stepping right and up (BoardSvg's PILE_MAX and steps)
function pileOf(frame: Box, { dx, size: [width, height] }: (typeof CYLON_SUPPLY)[number]): Box {
  const y = frame.y + (frame.height - height) / 2 + 6;
  return { x: frame.x + dx, y: y, width: width + 3 * 8, height: height + 3 * 5 };
}

describe.each(['KOBOL', 'EARTH', 'NEW_CAPRICA'])('the board under %s', (objective) => {
  const layout = layoutFor(objective);
  const places = Object.entries(layout.locations);

  it('lays the Cylon locations inside their overlay, clear of everything else', () => {
    for (const name of CYLON_LOCATIONS) {
      const place = layout.locations[name as keyof typeof layout.locations];
      expect(inside(place, layout.cylonLocations), name).toBe(true);
      expect(inside(layout.titles[name as keyof typeof layout.titles]!, place), name).toBe(true);
    }
    expect(inside(layout.cylonLocations, BOARD)).toBe(true);
    expect(places.filter(([name, place]) => !CYLON_LOCATIONS.includes(name) && !apart(place, layout.cylonLocations))).toEqual([]);
    expect(apart(layout.cylonLocations, COLUMN)).toBe(true);
    expect(apart(layout.cylonLocations, layout.cylonReserves)).toBe(true);
  });

  it("draws the Cylon reserves' frame clear of the locations, its piles inside it and its label on its top edge", () => {
    const frame = layout.cylonReserves;
    expect(inside(frame, BOARD)).toBe(true);
    expect(places.filter(([, place]) => place.area !== 'cylonFleetSpace' && !apart(place, frame))).toEqual([]);
    const piles = CYLON_SUPPLY.map((pile) => pileOf(frame, pile));
    piles.forEach((pile, index) => expect(inside(pile, frame), CYLON_SUPPLY[index].type).toBe(true));
    piles.slice(1).forEach((pile, index) => expect(apart(piles[index], pile)).toBe(true));
    expect(layout.labels.cylonReserves).toEqual({ x: frame.x + frame.width / 2, y: frame.y - 3 });
  });

  it("labels the Cylon locations above their cards, clear of the Cylon reserves' frame", () => {
    const label = layout.labels.cylonLocations!;
    const top = Math.min(...CYLON_LOCATIONS.map((name) => layout.locations[name as keyof typeof layout.locations].y));
    expect(label.y + LABEL_HALF).toBeLessThan(top);
    expect(label.x).toBeGreaterThan(layout.cylonLocations.x);
    expect(label.x).toBeLessThan(layout.cylonLocations.x + layout.cylonLocations.width);
    const frame = layout.cylonReserves;
    const chip: Box = { x: label.x - 100, y: label.y - LABEL_HALF, width: 200, height: 2 * LABEL_HALF };
    expect(apart(chip, frame)).toBe(true);
  });

  it("stacks the objective's column: the decks button, the card and its strips", () => {
    expect(SLOTS.decks.y + SLOTS.decks.height).toBeLessThan(SLOTS.objective.y);
    expect(DISTANCE.y).toBe(SLOTS.objective.y + SLOTS.objective.height);
    expect(DISTANCE.y + DISTANCE.strip * DISTANCE.count).toBeLessThan(720);
  });
});

describe("the Ionian Nebula's Crossroads switch", () => {
  const layout = layoutFor('IONIAN_NEBULA');
  const corner: Box = { x: 0, y: 0, ...BOARD_BUTTONS };

  it("lies right of the decks button, the two in the corner the buttons take, clear of the board's sections", () => {
    expect(inside(SLOTS.decks, corner)).toBe(true);
    expect(inside(SLOTS.crossroads, corner)).toBe(true);
    expect(SLOTS.crossroads.y).toBe(SLOTS.decks.y);
    expect(SLOTS.crossroads.x).toBeGreaterThan(SLOTS.decks.x + SLOTS.decks.width);
    expect(corner.y + corner.height).toBeLessThanOrEqual(SLOTS.objective.y);
    expect(apart(corner, layout.cylonLocations)).toBe(true);
    expect(apart(corner, layout.cylonReserves)).toBe(true);
    expect(Object.entries(layout.locations).filter(([, place]) => !apart(place, corner))).toEqual([]);
  });
});

describe("Earth's ship box", () => {
  const { shipBox, locations, cylonLocations } = layoutFor('EARTH');
  const box = shipBox!.box;

  it.each(['DEMETRIUS', 'REBEL_BASESTAR'] as const)('lays %s at its bottom, its locations inside it, under its label', (board) => {
    const image = shipBox!.images[board];
    expect(inside(image, box)).toBe(true);
    expect(image.y + image.height).toBe(box.y + box.height);
    const places = shipBox!.boards[board].map((name) => locations[name]);
    places.forEach((place) => expect(inside(place, image)).toBe(true));
    expect(shipBox!.label.y + LABEL_HALF).toBeLessThan(Math.min(...places.map((place) => place.y)));
  });

  it('lies under the Cylon locations, its label clear of their cards', () => {
    const bottom = Math.max(...CYLON_LOCATIONS.map((name) => locations[name as keyof typeof locations]).map((place) => place.y + place.height));
    expect(bottom).toBeLessThan(box.y);
    expect(shipBox!.label.y - LABEL_HALF).toBeGreaterThan(bottom);
    expect(cylonLocations.x).toBeLessThan(box.x);
  });
});

describe('the Cylon locations', () => {
  const middle = (objective: string) => {
    const caprica = layoutFor(objective).locations.CAPRICA;
    return { top: caprica.y, bottom: caprica.y + caprica.height };
  };

  it("lie on the basestar's center line under Kobol, and at the top under Earth and New Caprica", () => {
    const kobol = middle('KOBOL');
    expect((kobol.top + kobol.bottom) / 2).toBe(371);
    expect(middle('EARTH')).toEqual({ top: 70, bottom: 312 });
    expect(middle('NEW_CAPRICA')).toEqual({ top: 70, bottom: 312 });
  });

  it('lie as under Kobol for any objective but Earth and New Caprica, or none yet', () => {
    expect(layoutFor(null)).toBe(layoutFor('KOBOL'));
    expect(layoutFor(undefined)).toBe(layoutFor('KOBOL'));
    expect(layoutFor('EARTH')).not.toBe(layoutFor('KOBOL'));
    expect(layoutFor('IONIAN_NEBULA')).toBe(layoutFor('KOBOL'));
    expect(layoutFor('NEW_CAPRICA').shipBox).toBeNull();
  });
});

describe("New Caprica's board", () => {
  const layout = layoutFor('NEW_CAPRICA');
  const board = layout.newCaprica!;
  const NEW_CAPRICA = ['DETENTION', 'MEDICAL_CENTER', 'RESISTANCE_HQ', 'OCCUPATION_AUTHORITY', 'BREEDERS_CANYON', 'SHIPYARD'] as const;
  const pegasus = ['PEGASUS_CIC', 'AIRLOCK', 'MAIN_BATTERIES', 'ENGINE_ROOM'] as const;

  it("lies in Colonial One's place and the room above it, on the board, clear of everything around it", () => {
    expect(inside(board.image, BOARD)).toBe(true);
    expect(apart(board.image, COLUMN)).toBe(true);
    // the distance count, which goes down the column as destinations are reached, ends right of it (BoardSvg's Objective)
    expect(board.image.x).toBeGreaterThanOrEqual(DISTANCE.x + DISTANCE.width + 8);
    expect(apart(board.image, PIECES.pegasus)).toBe(true);
    for (const name of pegasus) {
      expect(apart(board.image, layout.locations[name]), name).toBe(true);
    }
    expect(apart(board.image, layout.cylonLocations)).toBe(true);
    for (const reserves of ['damagedVipers', 'shipReserves'] as const) {
      expect(board.image.y + board.image.height, reserves).toBeLessThanOrEqual(layout.labels[reserves]!.y - LABEL_HALF);
    }
  });

  it("holds its locations, the size of Colonial One's ones, the stacks and the occupation forces' slots", () => {
    for (const name of NEW_CAPRICA) {
      const place = layout.locations[name];
      expect(place.area, name).toBe('newCaprica');
      expect(inside(place, board.image), name).toBe(true);
      expect([place.width, place.height], name).toEqual([layout.locations.QUORUM_CHAMBER.width, layout.locations.QUORUM_CHAMBER.height]);
      expect(inside(layout.titles[name]!, place), name).toBe(true);
    }
    for (const stack of ['PREPARED', 'LOCKED'] as const) {
      expect(inside(board.stacks[stack], board.image), stack).toBe(true);
      expect(inside(board.stackPictures[stack], board.stacks[stack]), stack).toBe(true);
    }
    expect(apart(board.stacks.PREPARED, board.stacks.LOCKED)).toBe(true);
    // the tokens' slots lie under the bottom row, one under each location of their track
    for (const name of ['OCCUPATION_AUTHORITY', 'BREEDERS_CANYON', 'SHIPYARD'] as const) {
      const slot = board.forces[name]!;
      const place = layout.locations[name];
      expect(inside(slot, board.image), name).toBe(true);
      expect(slot.y, name).toBeGreaterThanOrEqual(place.y + place.height);
      expect(slot.x + slot.width / 2, name).toBe(place.x + place.width / 2);
    }
  });

  it("labels the board in the middle of its top edge, as Pegasus' label lies on its own", () => {
    const label = layout.labels.newCaprica!;
    expect(label.x).toBe(board.image.x + board.image.width / 2);
    expect(label.y - LABEL_HALF).toBeGreaterThanOrEqual(board.image.y);
    expect(label.y + LABEL_HALF).toBeLessThanOrEqual(Math.min(...NEW_CAPRICA.map((name) => layout.locations[name].y)));
  });
});
