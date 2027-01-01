import { describe, expect, it } from 'vitest';
import { freeSpot, lineBetween, moved } from './boardDrawing';

const area = { x: 100, y: 100, width: 200, height: 100 };
const size = { width: 20, height: 10 };
const overlaps = (one: typeof area, other: typeof area) =>
  one.x < other.x + other.width && other.x < one.x + one.width && one.y < other.y + other.height && other.y < one.y + one.height;

describe('the place a piece arrives at', () => {
  it('is where the click was, inside the area', () => {
    expect(freeSpot(area, [], size, { x: 200, y: 150 })).toEqual({ x: 190, y: 145, ...size });
    expect(freeSpot(area, [], size, { x: 0, y: 500 })).toEqual({ x: 100, y: 190, ...size });
  });

  it('covers no piece that lies there already, unless the area is full', () => {
    const there = { x: 180, y: 130, width: 40, height: 40 };
    const spot = freeSpot(area, [there], size, { x: 200, y: 150 });
    expect(overlaps(spot, there)).toBe(false);
    expect(spot.x >= 100 && spot.x + 20 <= 300 && spot.y >= 100 && spot.y + 10 <= 200).toBe(true);
    expect(freeSpot(area, [area], size, { x: 200, y: 150 })).toEqual({ x: 190, y: 145, ...size });
  });
});

it('draws no line between pieces side by side', () => {
  const at = (x: number) => ({ x, y: 0, width: 20, height: 20 });
  expect(lineBetween(at(0), at(22), 4)).toBeNull();
  expect(lineBetween(at(0), at(0), 4)).toBeNull();
  expect(lineBetween(at(0), at(100), 4)).toEqual({ start: { x: 24, y: 10 }, end: { x: 96, y: 10 } });
});

it('keeps a click on the place of the board it was on', () => {
  const board = { x: 10, y: 10, width: 100, height: 200 };
  expect(moved({ x: 60, y: 110 }, board, { x: 0, y: 0, width: 200, height: 400 })).toEqual({ x: 100, y: 200 });
  expect(moved({ x: 60, y: 110 }, null, board)).toEqual({ x: 60, y: 110 });
});
