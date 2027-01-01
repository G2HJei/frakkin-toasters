import { useId } from 'react';
import { characterSheetArt } from '../art/images';
import type { Character } from '../wire/types';

const WIDE = '118 121.6 218 218';
// the ones whose sheets print a skill over the wider square
const CLOSE = '120 115 200 200';
const CLOSER: Character[] = ['BRENDAN_HOTDOG_COSTANZA', 'CALLANDRA_CALLY_TYROL'];

// The sheet's frame reaches into the portrait's corner. The wall behind him goes on there, copied from farther down it: his
// own, or the same one of another sheet where he is in front of it.
const CORNER = 'M238 60V90L308 177H380V60Z';
const WALL: Partial<Record<Character, Character>> = { TOM_ZAREK_ALT: 'TOM_ZAREK', LAURA_ROSLIN: 'TOM_ZAREK', SIMON_ONEIL: 'CAVIL' };

/** A character's portrait out of his sheet, in its pixels. */
export function SheetPortrait({ character }: { character: Character }) {
  const id = useId();
  const area = { x: 100, y: 20, width: 300, height: 330 };
  return (
    <svg viewBox={CLOSER.includes(character) ? CLOSE : WIDE} aria-hidden>
      <filter id={`${id}soft`} filterUnits="userSpaceOnUse" {...area}>
        <feGaussianBlur stdDeviation="4" />
      </filter>
      <mask id={`${id}corner`} maskUnits="userSpaceOnUse" {...area}>
        <path d={CORNER} fill="#fff" filter={`url(#${id}soft)`} />
      </mask>
      <Sheet of={character} />
      <g mask={`url(#${id}corner)`}>
        <Sheet of={WALL[character] ?? character} x={-76} y={-79} />
      </g>
    </svg>
  );
}

function Sheet({ of, x = 0, y = 0 }: { of: Character; x?: number; y?: number }) {
  return <image href={characterSheetArt(of)?.url} x={x} y={y} width="900" height="602" />;
}
