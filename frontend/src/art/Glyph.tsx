// Our own line icons, drawn on a 24px grid and stroked in one color: the turn's steps (`StepIcon`) and the glyphs below.
// The UI draws their markup inline, the answers as an image (`strokedSvg`).

const GLYPHS = {
  // a map pin: where a player stands, a location an answer picks
  LOCATION: '<path d="M12 21.5c-3.7-4-6.5-7.5-6.5-11a6.5 6.5 0 0 1 13 0c0 3.5-2.8 7-6.5 11z"/><circle cx="12" cy="10.5" r="2.4"/>',
  // a card coming down onto a deck seen from the side
  DECK_TOP: '<path d="M12 2.5v7M8.5 6 12 9.5 15.5 6"/><path d="M4 13.5h16M4 17h16M4 20.5h16"/>',
  // a card pushed in under a deck seen from the side
  DECK_BOTTOM: '<path d="M4 3.5h16M4 7h16M4 10.5h16"/><path d="M12 21.5v-7M8.5 18 12 14.5 15.5 18"/>',
  // three cards fanned out, each behind showing its top and left edges: the decks
  DECKS:
    '<path d="M6 17H4.5A1.5 1.5 0 0 1 3 15.5v-11A1.5 1.5 0 0 1 4.5 3h8A1.5 1.5 0 0 1 14 4.5V5"/>' +
    '<path d="M9 19H7.5A1.5 1.5 0 0 1 6 17.5v-11A1.5 1.5 0 0 1 7.5 5h8A1.5 1.5 0 0 1 17 6.5V7"/>' +
    '<rect x="9" y="7" width="11" height="14" rx="1.5"/>',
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
