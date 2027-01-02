// The cards of a picker, in the view its player has them in (`cardView.tsx`).
import { type FocusEvent, type ReactNode, useEffect, useRef, useState } from 'react';
import { ArtImg } from '../art/Art';
import type { ArtRef } from '../art/images';
import { CardStack } from './CardStack';
import { useCardView, useSmallCards } from './cardView';

/**
 * The tiles of a picker's cards (`.card-pick`). `picked` tells them apart as the picks change, `act` is `CardStack`'s.
 * Images without a text to read (`readable`) are small in every view.
 */
export function CardRow({ className, picked, readable = true, act, children }: {
  className: string;
  picked: string;
  readable?: boolean;
  act?: (at: number) => string;
  children: ReactNode;
}) {
  const view = useCardView();
  if (!readable || view === 'TILES') {
    return <div className={className}>{children}</div>;
  }
  return view === 'STACK'
    ? <CardStack className={className} act={act}>{children}</CardStack>
    : <Carousel className={className} picked={picked}>{children}</Carousel>;
}

/** Whether an image has a card's text to read, as a damage token's has not. */
export const isReadable = (art: ArtRef | null | undefined) => art?.shape === 'card';

/**
 * What a tile shows of its card: its label too where the card is small, or where its image doesn't say it, a damage
 * token's name or the rest of an answer (`worded`).
 */
export function CardFace({ art, label, worded = false }: { art: ArtRef | null | undefined; label: string; worded?: boolean }) {
  const small = useSmallCards() || !isReadable(art);
  return (
    <>
      {art && <ArtImg art={art} preview={small} />}
      {(small || worded) && <span className="pick-label">{label}</span>}
    </>
  );
}

function Carousel({ className, picked, children }: { className: string; picked: string; children: ReactNode }) {
  const row = useRef<HTMLDivElement>(null);
  const [more, setMore] = useState({ before: false, after: false });

  // how far the row scrolls changes with its tiles and its panel's width
  useEffect(() => {
    const element = row.current;
    if (!element) {
      return;
    }
    const look = () => {
      const before = element.scrollLeft > 1;
      const after = element.scrollLeft + element.clientWidth < element.scrollWidth - 1;
      setMore((now) => (now.before === before && now.after === after ? now : { before, after }));
    };
    look();
    element.addEventListener('scroll', look, { passive: true });
    // jsdom has no ResizeObserver
    const sizes = typeof ResizeObserver === 'undefined' ? null : new ResizeObserver(look);
    sizes?.observe(element);
    tilesOf(element).forEach((tile) => sizes?.observe(tile));
    return () => {
      element.removeEventListener('scroll', look);
      sizes?.disconnect();
    };
  }, [children]);

  // a card picked while it is cut off, or in the hand, comes into the row in full
  const held = useRef<Set<Element>>(new Set());
  useEffect(() => {
    const element = row.current;
    if (!element) {
      return;
    }
    const now = tilesOf(element).filter((tile) => tile.classList.contains('picked'));
    const added = now.find((tile) => !held.current.has(tile));
    held.current = new Set(now);
    if (added) {
      bringIn(element, added);
    }
  }, [picked]);

  // by the keyboard: the browser brings it in too, but the row snaps back; on a mouse's press the card would leave the
  // pointer before its click
  const focus = ({ target }: FocusEvent) => {
    if (row.current && target.matches('.card-pick:focus-visible')) {
      bringIn(row.current, target as HTMLElement);
    }
  };

  const page = (by: 1 | -1) => {
    const element = row.current;
    if (!element) {
      return;
    }
    const places = placesOf(element);
    if (by < 0) {
      const cut = places.findLast((place) => place.start < element.scrollLeft - 1);
      element.scrollTo({ left: cut ? showing(element, places, cut) : 0 });
    } else {
      // a card wider than the row is cut off where it starts already
      const cut = places.find((place) => place.start > element.scrollLeft + 1 && place.right > element.scrollLeft + element.clientWidth + 1);
      element.scrollTo({ left: (cut ?? places[places.length - 1]).start });
    }
  };
  return (
    <div className="card-carousel" data-before={more.before || undefined} data-after={more.after || undefined}>
      <div ref={row} className={`${className} card-row`} onFocus={focus}>
        {children}
      </div>
      {/* for a mouse: a finger swipes, and the focus of a key brings its card in by itself */}
      {more.before && <Arrow by={-1} onPage={page} />}
      {more.after && <Arrow by={1} onPage={page} />}
    </div>
  );
}

function Arrow({ by, onPage }: { by: 1 | -1; onPage(by: 1 | -1): void }) {
  const label = by < 0 ? 'Previous cards' : 'Next cards';
  return (
    <button type="button" className={`card-arrow cf ${by < 0 ? 'before' : 'after'}`} tabIndex={-1} aria-label={label} title={label} onClick={() => onPage(by)}>
      <svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true" focusable="false">
        <path d={by < 0 ? 'M15 5.5 8.5 12 15 18.5' : 'M9 5.5 15.5 12 9 18.5'} fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
    </button>
  );
}

function tilesOf(row: HTMLElement): HTMLElement[] {
  return [...row.querySelectorAll<HTMLElement>('.card-pick')];
}

interface Place {
  // where the row scrolls to for the tile to be its first
  start: number;
  right: number;
}

/** The places of the tiles, each with room before it for the edge of the last one, which tells that there is one. */
function placesOf(row: HTMLElement): Place[] {
  const tiles = tilesOf(row);
  const edge = parseFloat(getComputedStyle(row).scrollPaddingLeft) || 0;
  return tiles.map((tile) => {
    const left = tile.offsetLeft - tiles[0].offsetLeft;
    return { start: Math.max(0, left - edge), right: left + tile.offsetWidth };
  });
}

/** Where the row scrolls to for a tile to show in full with as many before it as fit: to a start, where it snaps. */
function showing(row: HTMLElement, places: Place[], place: Place): number {
  return Math.min(place.start, (places.find((first) => place.right <= first.start + row.clientWidth) ?? place).start);
}

function bringIn(row: HTMLElement, tile: HTMLElement) {
  const places = placesOf(row);
  const place = places[tilesOf(row).indexOf(tile)];
  if (place.start < row.scrollLeft - 1) {
    row.scrollTo?.({ left: place.start });
  } else if (place.right > row.scrollLeft + row.clientWidth + 1) {
    row.scrollTo?.({ left: showing(row, places, place) });
  }
}
