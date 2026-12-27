export interface SeatPlace {
  x: number;
  y: number;
}

const MIDDLE = { x: 50, y: 53 };
const RADIUS = { x: 40, y: 37 };

function ring(count: number): SeatPlace[] {
  return Array.from({ length: count }, (_, index) => {
    const angle = Math.PI / 2 + (index * 2 * Math.PI) / count;
    return { x: round(MIDDLE.x + RADIUS.x * Math.cos(angle)), y: round(MIDDLE.y + RADIUS.y * Math.sin(angle)) };
  });
}

function round(value: number): number {
  return Math.round(value * 10) / 10;
}

export const SEAT_PLACES: Readonly<Record<number, SeatPlace[]>> = Object.fromEntries([3, 4, 5, 6, 7].map((count) => [count, ring(count)]));

// a count the board doesn't lay out (an odd sandbox) still gets a ring
export function seatPlaces(count: number): SeatPlace[] {
  return SEAT_PLACES[count] ?? ring(count);
}
