// What a pile holds, shown on hover: a deck's discard pile for everyone, and in a sandbox what the players at the table
// can't see (a hand, a draw pile, the face-down cards of a skill check). The table looks the same in a sandbox and in a
// live game; only hovering shows more. The popover lives in one fixed layer, so no panel clips it, and shows the cards
// as large as their images.
import { useEffect, useId, useRef, type ReactNode } from 'react';
import { create } from 'zustand';
import { ArtImg, CardTile, type CardSize } from '../art/Art';
import { skillBackArt, skillCardArt, type ArtRef } from '../art/images';
import { closesOnClick, isTap, tapOpener } from '../art/closeOnClick';
import { roomBeside, usePlaceNear, type Point } from '../art/nearPointer';
import { skillCardLabel } from '../labels/describe';
import type { SkillCard } from '../wire/types';
import { useTable } from './tableContext';

export interface RevealCard {
  art: ArtRef | null;
  label: string;
  // drawn in place of an image, e.g. a step's icon
  icon?: ReactNode;
  // its number in the pile, which leads its row: a civilian ship's, which the answers name it by
  number?: number;
}

export interface RevealSection {
  // empty for a list with nothing to count, which then has no heading
  title: string;
  cards: RevealCard[];
  // what the players at the table can't see, which only a sandbox shows
  hidden?: boolean;
  // a player's Skill Cards, in rows of 5 like on his mat
  hand?: boolean;
  // what the heading counts when it isn't the cards shown: the size of a pile that shows only its top
  count?: number;
  // the cards of the player the title names, e.g. in a skill check's pile: his portrait leads the heading, large, to
  // tell whose they are at a glance; null before he has a character, which shows his initial
  portrait?: ArtRef | null;
}

interface Open {
  id: string;
  // the element that opened it, which alone knows its piles: another element can show the same id
  owner: string;
  // its DOM element, a click on which is one on what the popover shows
  element: Element;
  title: string;
  sections: RevealSection[];
  // where the pointer entered the element; the popover stays there, so the pointer can move onto it
  pointer: Point;
  // opened from a dialog over the table, e.g. the results, which it then lies over
  overDialog: boolean;
}

interface RevealState {
  open: Open | null;
  closing: ReturnType<typeof setTimeout> | null;
  show(open: Open): void;
  refresh(owner: string, title: string, sections: RevealSection[]): void;
  hideSoon(id: string): void;
  keep(): void;
  hide(): void;
}

export const useReveal = create<RevealState>((set, get) => ({
  open: null,
  closing: null,
  show: (open) => {
    const closing = get().closing;
    if (closing) {
      clearTimeout(closing);
    }
    set({ open, closing: null });
  },
  // the game changed under the pointer: the open popover shows the piles as they are now, and closes once they're empty
  refresh: (owner, title, sections) => {
    const open = get().open;
    if (open?.owner !== owner) {
      return;
    }
    if (sections.length === 0) {
      get().hide();
      return;
    }
    set({ open: { ...open, title, sections } });
  },
  // a moment to move the pointer onto the popover, to scroll it
  hideSoon: (id) => {
    if (get().open?.id !== id) {
      return;
    }
    const closing = get().closing;
    if (closing) {
      clearTimeout(closing);
    }
    set({ closing: setTimeout(() => set({ open: null, closing: null }), 150) });
  },
  keep: () => {
    const closing = get().closing;
    if (closing) {
      clearTimeout(closing);
    }
    set({ closing: null });
  },
  hide: () => set({ open: null, closing: null }),
}));

/** The player a section's cards are his: his name, and his portrait, null before he has a character. */
export interface SectionPlayer {
  name: string;
  portrait: ArtRef | null;
}

/**
 * A group's popover: all its cards, each player's under his portrait and name, large, to tell at a glance who played
 * what, after the ones nobody is known to have played under the nobody heading; only the cards where nobody is known.
 */
export function sectionsByPlayer(groups: { player: SectionPlayer | null; cards: RevealCard[]; hidden?: boolean }[], nobody = ''): RevealSection[] {
  const known = groups.some((group) => group.player !== null);
  return groups.map(({ player, cards, hidden }) => (player === null ? { title: known ? nobody : '', cards, hidden } : { title: player.name, cards, hidden, portrait: player.portrait }));
}

/** Skill Cards in a popover, the back for one the viewer may not see. */
export function revealSkillCards(cards: readonly (SkillCard | null)[]): RevealCard[] {
  const back = skillBackArt();
  return cards.map((card) => (card ? { art: skillCardArt(card), label: skillCardLabel(card) } : { art: back, label: back?.label ?? skillCardLabel(null) }));
}

export function revealSkillBacks(count: number): RevealCard[] {
  return revealSkillCards(Array.from({ length: count }, () => null));
}

export function visibleSections(sections: RevealSection[], sandbox: boolean): RevealSection[] {
  return sections.filter((section) => section.cards.length > 0 && (!section.hidden || sandbox));
}

/**
 * The hover handlers that open the popover for an element, HTML or SVG, or none when there is nothing to show. The id
 * names the element, so only the element that opened the popover closes it.
 */
export function useRevealHandlers(id: string, title: string, sections: RevealSection[]) {
  const table = useTable();
  const shown = visibleSections(sections, table.sandbox);
  const owner = useId();
  const open = useReveal((state) => state.open?.owner === owner);
  // the popover keeps what the element showed when the pointer entered it, so each render of the open element hands it
  // the new piles, e.g. a live update that lands while the pointer rests on the deck
  useEffect(() => {
    if (open) {
      useReveal.getState().refresh(owner, title, shown);
    }
  });
  // an element that goes away under the pointer, e.g. in the decks dialog closed with Escape, takes its popover with it:
  // no mouse leaves it
  useEffect(
    () => () => {
      if (useReveal.getState().open?.owner === owner) {
        useReveal.getState().hide();
      }
    },
    [owner],
  );
  if (shown.length === 0) {
    return {};
  }
  const show = (event: React.PointerEvent<Element>) =>
    useReveal.getState().show({
      id,
      owner,
      title,
      sections: shown,
      pointer: { x: event.clientX, y: event.clientY },
      element: event.currentTarget,
      overDialog: event.currentTarget.closest('[role="dialog"]') !== null,
    });
  // shown while a mouse hovers it, or once a tap on it, which a click closes
  return {
    onPointerEnter: (event: React.PointerEvent<Element>) => {
      if (!isTap(event)) {
        show(event);
      }
    },
    onPointerLeave: (event: React.PointerEvent<Element>) => {
      if (!isTap(event)) {
        useReveal.getState().hideSoon(id);
      }
    },
    onPointerUp: (event: React.PointerEvent<Element>) => {
      if (tapOpens(event)) {
        show(event);
      }
    },
    'data-reveal': id,
  };
}

const tapOpens = tapOpener();

export function Revealing({ id, title, sections, className, flight, label, motion, children }: {
  id: string;
  title: string;
  sections: RevealSection[];
  className: string;
  flight?: string;
  label?: string;
  // its data-motion key (motion.ts)
  motion?: string;
  children: ReactNode;
}) {
  const handlers = useRevealHandlers(id, title, sections);
  return (
    <span className={className} data-flight={flight} data-motion={motion} aria-label={label} {...handlers}>
      {children}
    </span>
  );
}

/**
 * Cards face up that show together on hover, as a face-up hand does: the popover shows them all at once, so a card has
 * no preview of its own.
 */
export function RevealingTiles({ id, title, cards, className = 'pile-cards', size = 'xs' }: {
  id: string;
  title: string;
  cards: RevealCard[];
  className?: string;
  size?: CardSize;
}) {
  return (
    <Revealing id={id} title={title} sections={[{ title: '', cards }]} className={className}>
      {cards.map((card, index) => (
        <CardTile key={index} art={card.art} label={card.label} size={size} preview={false} />
      ))}
    </Revealing>
  );
}

// a Crisis Card with the popover's padding, border and scrollbar
const ONE_CARD = 330;

function pileClass(section: RevealSection): string {
  if (section.cards.some((card) => Boolean(card.icon))) {
    return 'pile icons';
  }
  if (section.cards.some((card) => card.art)) {
    return section.hand ? 'pile cards hand' : 'pile cards';
  }
  return 'pile list';
}

/**
 * The one popover of the table, next to the pointer that opened it. The cards are as large as their images, to read
 * them without a preview of their own, and the popover scrolls when they don't fit in the window.
 */
export function RevealLayer() {
  const open = useReveal((state) => state.open);
  const ref = useRef<HTMLDivElement>(null);
  usePlaceNear(ref, open?.pointer ?? null);
  useEffect(() => closesOnClick({ shown: () => ref.current, showing: () => useReveal.getState().open?.element ?? null, close: () => useReveal.getState().hide() }), []);
  if (!open) {
    return null;
  }
  // beside the pointer, with fewer cards in a row, so it doesn't cover the pile; a window too narrow for even one card
  // there leaves it the window's width
  const room = roomBeside(open.pointer);
  return (
    <div
      ref={ref}
      className={open.overDialog ? 'reveal-pop over-dialog' : 'reveal-pop'}
      role="tooltip"
      style={{ maxWidth: room >= ONE_CARD ? room : undefined }}
      onPointerEnter={(event) => !isTap(event) && useReveal.getState().keep()}
      onPointerLeave={(event) => !isTap(event) && useReveal.getState().hide()}
    >
      <div className="reveal-title">{open.title}</div>
      <div className="reveal-body">
        {open.sections.map((section, at) => (
          <div key={at} className={section.hidden ? 'reveal-section hidden-info' : 'reveal-section'}>
            {section.title && (
              <div className={section.portrait !== undefined ? 'reveal-section-title by-player' : 'reveal-section-title'}>
                {section.portrait !== undefined && <SectionPortrait art={section.portrait} name={section.title} />}
                {section.title} · {section.count ?? section.cards.length}
                {section.hidden && <span className="sandbox-only">hidden at the table</span>}
              </div>
            )}
            <ol className={pileClass(section)}>
              {section.cards.map((card, index) => (
                <li key={index}>
                  {card.number !== undefined && <b className="pile-number">#{card.number}</b>}
                  {card.icon ?? (card.art && <ArtImg art={card.art} preview={false} />)}
                  {!namedByImage(card) && <span>{card.label}</span>}
                </li>
              ))}
            </ol>
          </div>
        ))}
      </div>
    </div>
  );
}

function SectionPortrait({ art, name }: { art: ArtRef | null; name: string }) {
  return art ? <ArtImg art={art} className="reveal-portrait" preview={false} /> : <span className="reveal-portrait initial">{name.slice(0, 1)}</span>;
}

// an image needs no name under it; a label that says more stays, e.g. who played the card
function namedByImage(card: RevealCard): boolean {
  return !card.icon && card.art !== null && card.label === card.art.label;
}

/** A multiset difference: the cards of a pile that aren't among the revealed ones. */
export function faceDown<T>(cards: T[], revealed: T[]): T[] {
  const left = [...revealed];
  return cards.filter((card) => {
    const at = left.findIndex((candidate) => JSON.stringify(candidate) === JSON.stringify(card));
    if (at >= 0) {
      left.splice(at, 1);
      return false;
    }
    return true;
  });
}
