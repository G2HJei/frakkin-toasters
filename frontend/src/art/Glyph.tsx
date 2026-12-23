// Our own line icons, drawn on a 24px grid and stroked in one color: the turn's steps (`StepIcon`) and the glyphs below.
// The UI draws their markup inline, the answers as an image (`strokedSvg`).

import { WINNER_LABEL } from '../labels/results';

const GLYPHS = {
  // a map pin: where a player stands, a location an answer picks
  LOCATION: '<path d="M12 21.5c-3.7-4-6.5-7.5-6.5-11a6.5 6.5 0 0 1 13 0c0 3.5-2.8 7-6.5 11z"/><circle cx="12" cy="10.5" r="2.4"/>',
  // a card coming down onto a deck seen from the side
  DECK_TOP: '<path d="M12 2.5v7M8.5 6 12 9.5 15.5 6"/><path d="M4 13.5h16M4 17h16M4 20.5h16"/>',
  // a card pushed in under a deck seen from the side
  DECK_BOTTOM: '<path d="M4 3.5h16M4 7h16M4 10.5h16"/><path d="M12 21.5v-7M8.5 18 12 14.5 15.5 18"/>',
  // two arrows chasing each other round: turn over to the other side
  FLIP:
    '<path d="M4 11a8 8 0 0 1 14-4.9"/><path d="M18.5 2.5v4h-4"/>' +
    '<path d="M20 13a8 8 0 0 1-14 4.9"/><path d="M5.5 21.5v-4h4"/>',
  // an arrow going round: a button that turns over its values
  CYCLE: '<path d="M20.2 12a8.2 8.2 0 1 1-2.5-6"/><path d="M18.7 1.5v5.1h-5.2"/>',
  // a chevron: more opens under it
  EXPAND: '<path d="M5 9l7 7 7-7"/>',
  // a trophy: a seat that won the game
  WINNER:
    '<path d="M7.5 3.5h9V9a4.5 4.5 0 0 1-9 0z"/>' +
    '<path d="M7.5 5.5h-3V7A3.5 3.5 0 0 0 8 10.5M16.5 5.5h3V7a3.5 3.5 0 0 1-3.5 3.5"/>' +
    '<path d="M12 13.5v4M9.5 17.5h5l1 3h-7z"/>',
  // a written sheet with a folded corner: the player's notes
  NOTES: '<path d="M6 3h8l4.5 4.5V21H6z"/><path d="M14 3v4.5h4.5"/><path d="M9 12.5h6.5M9 16.5h6.5"/>',
  // an envelope: a game whose chat has something new
  MAIL: '<path d="M3 5.5h18v13H3z"/><path d="M3.5 6.5 12 13l8.5-6.5"/>',
  // an arrow turning back: the log's line of an undo
  UNDO: '<path d="M8.5 4.5 4 9l4.5 4.5"/><path d="M4 9h10a5.5 5.5 0 0 1 0 11h-4"/>',
  // an open eye: the log's line of whom a secret pause waits for
  REVEAL: '<path d="M2 12c2.6-4.4 6-6.6 10-6.6S19.4 7.6 22 12c-2.6 4.4-6 6.6-10 6.6S4.6 16.4 2 12z"/><circle cx="12" cy="12" r="3"/>',
  // a stopwatch: the log's line of time added to a live game's clock
  TIMER: '<circle cx="12" cy="13.5" r="7.5"/><path d="M12 9.5v4l2.5 2"/><path d="M9.5 2.5h5M12 2.5V6M18 6.5l1.5 1.5"/>',
};

export type GlyphName = keyof typeof GLYPHS;

export function strokedSvg(markup: string, color: string): string {
  return (
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="24" height="24" color="${color}" fill="none" ` +
    `stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${markup}</svg>`
  );
}

export function glyphSvg(name: GlyphName, color: string): string {
  return strokedSvg(GLYPHS[name], color);
}

export function StrokedIcon({ markup, className }: { markup: string; className: string }) {
  return (
    <svg
      className={className}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={2}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      dangerouslySetInnerHTML={{ __html: markup }}
    />
  );
}

export function Glyph({ name, className = '' }: { name: GlyphName; className?: string }) {
  return <StrokedIcon markup={GLYPHS[name]} className={`glyph ${className}`.trim()} />;
}

// The trophy by a seat that won. Decorative where the words beside it already say so; otherwise it names itself.
export function WinnerMark({ decorative = false }: { decorative?: boolean }) {
  const name = decorative ? { 'aria-hidden': true } : { role: 'img', 'aria-label': WINNER_LABEL, title: WINNER_LABEL };
  return (
    <span className="winner-mark" {...name}>
      <Glyph name="WINNER" />
    </span>
  );
}

// a glyph inside an SVG, e.g. the board's, at a place of its own
export function SvgGlyph({ name, x, y, size, className = '' }: { name: GlyphName; x: number; y: number; size: number; className?: string }) {
  return (
    <svg
      className={`glyph ${className}`.trim()}
      x={x}
      y={y}
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={2}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      dangerouslySetInnerHTML={{ __html: GLYPHS[name] }}
    />
  );
}
