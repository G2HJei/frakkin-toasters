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
