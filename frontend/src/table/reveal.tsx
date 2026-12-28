// What a pile holds, shown on hover: a deck's discard pile for everyone, and in a sandbox what the players at the table
// can't see (a hand, a draw pile, the face-down cards of a skill check). The table looks the same in a sandbox and in a
// live game; only hovering shows more.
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
  icon?: ReactNode;
  // what more there is to tell under the label
  lines?: string[];
  // a civilian ship's number in its pile, which the answers name it by
  number?: number;
}

export interface RevealSection {
  title: string;
  cards: RevealCard[];
  // what the players at the table can't see, which only a sandbox shows
  hidden?: boolean;
  hand?: boolean;
  // what the heading counts when it isn't the cards shown: the size of a pile that shows only its top
  count?: number;
  portrait?: ArtRef | null;
}

interface Open {
  id: string;
  // the element that opened it, which alone knows its piles: another element can show the same id
  owner: string;
  element: Element;
  title: string;
  sections: RevealSection[];
  pointer: Point;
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

export interface SectionPlayer {
  name: string;
  portrait: ArtRef | null;
}

/** Each player's cards under his name, after the ones nobody is known to have played. */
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

/** The id names the element, so only the element that opened the popover closes it. */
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

const ONE_CARD = 330;
const DETAILS_IN_A_COLUMN = 5;

function pileClass(section: RevealSection): string {
  if (section.cards.some((card) => card.lines)) {
    return section.cards.length > DETAILS_IN_A_COLUMN ? 'pile details columns' : 'pile details';
  }
  if (section.cards.some((card) => Boolean(card.icon))) {
    return 'pile icons';
  }
  if (section.cards.some((card) => card.art)) {
    return section.hand ? 'pile cards hand' : 'pile cards';
  }
  return 'pile list';
}

export function RevealLayer() {
  const open = useReveal((state) => state.open);
  const ref = useRef<HTMLDivElement>(null);
  usePlaceNear(ref, open?.pointer ?? null);
  useEffect(() => closesOnClick({ shown: () => ref.current, showing: () => useReveal.getState().open?.element ?? null, close: () => useReveal.getState().hide() }), []);
  if (!open) {
    return null;
  }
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
                  {/* not lazy: the popover takes its size from the images, and Safari 17 and 18 never load a lazy one
                      that lies, still empty, a pixel past the edge of what scrolls */}
                  {card.icon ?? (card.art && <ArtImg art={card.art} preview={false} lazy={false} />)}
                  {!namedByImage(card) && <span>{card.label}</span>}
                  {card.lines?.map((line) => <span key={line}>{line}</span>)}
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
