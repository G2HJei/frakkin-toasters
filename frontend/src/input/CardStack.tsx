// The cards of a picker on one another, as a mat's are (`table/players/Cascade.tsx`): in as many piles as there is room
// for, in each of which one card is in full and the others show their top.
import { Children, isValidElement, type MouseEventHandler, type ReactElement, type ReactNode, useEffect, useLayoutEffect, useRef, useState } from 'react';
import { isTap } from '../art/closeOnClick';
import { useInSight } from '../table/players/Cascade';
import { SELECT_HINT } from './boardAnswers';

// the narrowest a card can be read at, and what lies between two piles (styles.css)
const LEAST = 160;
const GAP = 8;

// a card that can't be picked has no click
type Tile = ReactElement<{ onClick?: MouseEventHandler; disabled?: boolean; 'aria-pressed'?: boolean }>;

/** `act`: what a click on a tile does, by its place among the children, where that is more than to select it or not. */
export function CardStack({ className, act, children }: { className: string; act?: (at: number) => string; children: ReactNode }) {
  const root = useRef<HTMLDivElement>(null);
  const [room, setRoom] = useState(1);
  useLayoutEffect(() => {
    const element = root.current;
    if (!element) {
      return;
    }
    const look = () => setRoom(Math.max(1, Math.floor((element.clientWidth + GAP) / (LEAST + GAP))));
    look();
    // jsdom has no ResizeObserver
    const sizes = typeof ResizeObserver === 'undefined' ? null : new ResizeObserver(look);
    sizes?.observe(element);
    return () => sizes?.disconnect();
  }, []);

  const tiles = Children.toArray(children).filter((child): child is Tile => isValidElement(child));
  const piles = pilesOf(tiles, room);
  return (
    <div ref={root} className={`${className} card-stack`}>
      {piles.map((pile, at) => (
        <CardPile key={at} tiles={pile} act={act && ((tile) => act(tiles.indexOf(tile)))} />
      ))}
    </div>
  );
}

/** As even as they get, the first ones higher, each with the cards that follow the last one's. */
function pilesOf(tiles: Tile[], room: number): Tile[][] {
  const count = Math.min(room, tiles.length);
  const piles: Tile[][] = [];
  for (let at = 0, start = 0; at < count; at++) {
    const size = Math.ceil((tiles.length - start) / (count - at));
    piles.push(tiles.slice(start, start + size));
    start += size;
  }
  return piles;
}

interface Kept {
  key: string | null;
  tapped: boolean;
}

/**
 * In full is the card under the mouse, else the last one clicked, tapped, reached by a key or picked anywhere, else the
 * last of the pile, so the pile keeps its height. A tap on a covered card only opens it, as it has to be read first: the
 * next one picks it, as does the button under it.
 */
function CardPile({ tiles, act }: { tiles: Tile[]; act?: (tile: Tile) => string }) {
  const root = useRef<HTMLDivElement>(null);
  const tapped = useRef(false);
  const [hovered, hover] = useState<string | null>(null);
  const [kept, keep] = useState<Kept | null>(null);
  const has = (key: string | null | undefined) => tiles.find((tile) => tile.key === key)?.key;
  const open = has(hovered) ?? has(kept?.key) ?? tiles.at(-1)?.key;
  const asked = kept?.tapped ? has(kept.key) : null;
  useInSight(root, '.card-slot.open', asked);

  const held = useRef<string[]>([]);
  const picked = tiles.filter((tile) => tile.props['aria-pressed']).map((tile) => tile.key).join(' ');
  useEffect(() => {
    const now = picked.split(' ').filter(Boolean);
    const added = now.find((key) => !held.current.includes(key));
    held.current = now;
    if (added) {
      // one tapped open keeps its button
      keep((last) => (last?.key === added ? last : { key: added, tapped: false }));
    }
  }, [picked]);

  return (
    <div
      ref={root}
      className="card-pile"
      onPointerDownCapture={(event) => {
        tapped.current = isTap(event);
      }}
      onPointerLeave={() => hover(null)}
    >
      {tiles.map((tile) => {
        const { onClick, disabled, 'aria-pressed': pressed } = tile.props;
        const shows = tile.key === open;
        return (
          <div
            key={tile.key}
            className={shows ? 'card-slot open' : 'card-slot'}
            onPointerEnter={(event) => !isTap(event) && hover(tile.key)}
            onFocus={(event) => event.target.matches(':focus-visible') && keep((last) => (last?.key === tile.key ? last : { key: tile.key, tapped: false }))}
            onClickCapture={(event) => {
              // a key's click (detail 0) comes without a pointer
              const opens = tapped.current && event.detail > 0 && !shows;
              if (opens) {
                event.preventDefault();
                event.stopPropagation();
              }
              if (opens || !shows || kept?.key !== tile.key) {
                keep({ key: tile.key, tapped: opens });
              }
            }}
          >
            {tile}
            {asked && asked === tile.key && shows && onClick && !disabled && (
              <button type="button" className="cascade-act" onClick={onClick}>
                {act?.(tile) ?? (pressed ? 'Deselect' : SELECT_HINT)}
              </button>
            )}
          </div>
        );
      })}
    </div>
  );
}
