// The board's cut-corner outlines, as SVG polygon points.

export function topCutBox(left: number, top: number, width: number, height: number, cut: number): string {
  const [right, bottom] = [left + width, top + height];
  return [
    [left + cut, top],
    [right - cut, top],
    [right, top + cut],
    [right, bottom],
    [left, bottom],
    [left, top + cut],
  ]
    .map(([x, y]) => `${x},${y}`)
    .join(' ');
}

/** An outline parallel to a box with corners cut by `cut`, moved out by `out`: its cut grows by out times (2 - √2). */
export function outsideCut(cut: number, out: number): number {
  return cut + out * (2 - Math.SQRT2);
}

export function cutBox(left: number, top: number, width: number, height: number, cut: number): string {
  const [right, bottom] = [left + width, top + height];
  return [
    [left + cut, top],
    [right - cut, top],
    [right, top + cut],
    [right, bottom - cut],
    [right - cut, bottom],
    [left + cut, bottom],
    [left, bottom - cut],
    [left, top + cut],
  ]
    .map(([x, y]) => `${x},${y}`)
    .join(' ');
}

/** Cut at the top left and the bottom right only, like the board's chips and the mats' badges. */
export function notchBox(left: number, top: number, width: number, height: number, cut: number): string {
  const [right, bottom] = [left + width, top + height];
  return [
    [left + cut, top],
    [right, top],
    [right, bottom - cut],
    [right - cut, bottom],
    [left, bottom],
    [left, top + cut],
  ]
    .map(([x, y]) => `${x},${y}`)
    .join(' ');
}
