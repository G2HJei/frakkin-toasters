import { describe, expect, it } from 'vitest';
import overlay from './cylon-locations.layout.json';
import { BOARD_HEIGHT, BOARD_WIDTH, CYLON_SUPPLY, DISTANCE, layoutFor, SLOTS, type Box } from './layout';

const CYLON_LOCATIONS = Object.keys(overlay.locations);

const inside = (inner: Box, outer: Box) =>
  inner.x >= outer.x && inner.y >= outer.y && inner.x + inner.width <= outer.x + outer.width && inner.y + inner.height <= outer.y + outer.height;

const apart = (one: Box, other: Box) =>
  one.x + one.width <= other.x || other.x + other.width <= one.x || one.y + one.height <= other.y || other.y + other.height <= one.y;

const BOARD: Box = { x: 0, y: 0, width: BOARD_WIDTH, height: BOARD_HEIGHT };

// the objective's column: the decks button, the Objective Card, and the destination strips under it, which close up
// past 8 and end, with their total, above Colonial One
const COLUMN: Box = { x: SLOTS.decks.x, y: SLOTS.decks.y, width: SLOTS.decks.width, height: 720 - SLOTS.decks.y };

// a pile of the supply at its fullest, its pieces stepping right and up (BoardSvg's PILE_MAX and steps)
function pileOf(frame: Box, { dx, size: [width, height] }: (typeof CYLON_SUPPLY)[number]): Box {
  const y = frame.y + (frame.height - height) / 2 + 6;
  return { x: frame.x + dx, y: y, width: width + 3 * 8, height: height + 3 * 5 };
}

describe.each(['KOBOL', 'EARTH'])('the board under %s', (objective) => {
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

  it("stacks the objective's column: the decks button, the label, the card and its strips", () => {
    expect(SLOTS.decks.y + SLOTS.decks.height).toBeLessThan(layout.labels.objective.y);
    expect(layout.labels.objective.y).toBeLessThan(SLOTS.objective.y);
    expect(DISTANCE.y).toBe(SLOTS.objective.y + SLOTS.objective.height);
    expect(DISTANCE.y + DISTANCE.strip * DISTANCE.count).toBeLessThan(720);
  });
});

describe('the Cylon locations', () => {
  const middle = (objective: string) => {
    const caprica = layoutFor(objective).locations.CAPRICA;
    return { top: caprica.y, bottom: caprica.y + caprica.height };
  };

  it("lie on the basestar's centre line under Kobol, and at the top under Earth", () => {
    const kobol = middle('KOBOL');
    expect((kobol.top + kobol.bottom) / 2).toBe(371);
    expect(middle('EARTH')).toEqual({ top: 40, bottom: 282 });
  });

  it('lie as under Kobol for any objective but Earth, or none yet', () => {
    expect(layoutFor(null)).toBe(layoutFor('KOBOL'));
    expect(layoutFor(undefined)).toBe(layoutFor('KOBOL'));
    expect(layoutFor('EARTH')).not.toBe(layoutFor('KOBOL'));
  });
});
