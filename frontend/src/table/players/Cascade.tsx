// Cards that lie on one another, of which each shows its top: the one under the mouse shows in full and the ones under
// it make room, as does the one a tap or a click keeps. A tap only shows a card, which has to be read before it is
// played: what a click does to it is then on a button under it.
import { useEffect, useRef, useState, type CSSProperties, type ReactNode, type RefObject } from 'react';
import { TargetHint } from '../../art/Art';
import { isTap } from '../../art/closeOnClick';
import { targetKey, type Target } from '../../input/answers';
import { anchorOf, litAct, litHint, useAnswering } from '../../input/boardAnswers';
import type { Anchor } from '../../input/selection';
import { reducedMotion } from '../motion';
import { useTable } from '../tableContext';

const SLIDES = 150;

export interface CardAnswer {
  lit: boolean;
  picked: boolean;
  hint: string | null;
  act(): string;
  answer(anchor: Anchor): void;
}

/** How the cards of a mat take part in the answers. */
export function useCardAnswers(): (target: Target) => CardAnswer {
  const table = useTable();
  const { offer, onTarget, onUnpick } = useAnswering();
  return (target) => {
    // an open picker takes each of the cards that are alike, any other answer one of them
    const element = target.type === 'card' && !offer.elements?.has(targetKey(target)) ? { ...target, copy: undefined } : target;
    const key = targetKey(element);
    const lit = offer.targets.has(key);
    const unpick = !lit && offer.unpicks?.has(key) ? onUnpick : undefined;
    return {
      lit,
      picked: offer.picked.has(key),
      hint: lit ? litHint(offer, key, table) : null,
      act: () => (unpick ? 'Deselect' : litAct(offer, key, table)),
      answer: (anchor) => (unpick ? unpick(element) : onTarget(element, anchor)),
    };
  };
}

export interface CascadeCard extends CardAnswer {
  // the same card keeps it while others come and go
  id: string;
  face: ReactNode;
  // the title whose card it is, by which the effects of an answer find it
  title?: string;
  motion?: string;
}

interface Kept {
  id: string;
  tapped: boolean;
}

/** What the cards of one mat share: one of them at a time is under the mouse, and one is kept. */
export interface Shown {
  hovered: string | null;
  kept: Kept | null;
  hover(id: string | null): void;
  keep(kept: Kept | null): void;
}

export function useShown(): Shown {
  const [hovered, hover] = useState<string | null>(null);
  const [kept, keep] = useState<Kept | null>(null);
  return { hovered, kept, hover, keep };
}

/** Brings the card a tap opened in, with the button under it: it can lie near the end of the screen. */
export function useInSight(root: RefObject<HTMLElement | null>, card: string, tapped: string | null | undefined) {
  useEffect(() => {
    if (!tapped) {
      return;
    }
    const timer = setTimeout(
      () => root.current?.querySelector(card)?.scrollIntoView?.({ block: 'nearest', behavior: reducedMotion() ? 'auto' : 'smooth' }),
      SLIDES,
    );
    return () => clearTimeout(timer);
  }, [root, card, tapped]);
}

/** `rests` says what shows while no card is picked out: the last one in full, or the tops alone. */
export function Cascade({ cards, shown, rests, className = '' }: { cards: CascadeCard[]; shown: Shown; rests: 'last' | 'tops'; className?: string }) {
  const tapped = useRef(false);
  const has = (id: string | null | undefined) => (cards.some((card) => card.id === id) ? id : null);
  const hovered = has(shown.hovered);
  const picked = cards.filter((card) => card.picked);
  const kept = has(shown.kept?.id) ?? (picked.length === 1 ? picked[0].id : null);
  const full = hovered ?? kept ?? (rests === 'last' ? cards.at(-1)?.id : null);
  const classes = ['cascade', `rests-${rests}`, hovered && !kept ? 'over' : '', kept ? 'kept' : '', className].filter(Boolean).join(' ');

  const root = useRef<HTMLDivElement>(null);
  useInSight(root, '.in-full', shown.kept?.tapped ? has(shown.kept.id) : null);

  const click = (card: CascadeCard, usable: boolean) => (event: React.MouseEvent) => {
    event.stopPropagation();
    // a key's click (detail 0) comes without a pointer
    const tap = tapped.current && event.detail > 0;
    if (usable && !tap) {
      card.answer(anchorOf(event));
      return;
    }
    shown.keep(shown.kept?.id === card.id ? null : { id: card.id, tapped: tap });
  };
  return (
    <div
      ref={root}
      className={classes}
      style={{ '--n': cards.length } as CSSProperties}
      onPointerDownCapture={(event) => {
        tapped.current = isTap(event);
      }}
      onPointerLeave={() => shown.hover(null)}
    >
      <div className="cascade-in">
        {cards.map((card) => {
          const usable = card.lit || card.picked;
          const asks = usable && shown.kept?.id === card.id && shown.kept.tapped;
          return (
            <div
              key={card.id}
              className={['cascade-slot', full === card.id ? 'in-full' : '', asks ? 'asks' : ''].filter(Boolean).join(' ')}
              data-title={card.title}
              data-motion={card.motion}
              onPointerEnter={(event) => !isTap(event) && shown.hover(card.id)}
            >
              {usable ? (
                <button type="button" className={`cascade-card playable${card.picked ? ' picked' : ''}`} aria-pressed={card.picked} onClick={click(card, true)}>
                  {card.hint && <TargetHint text={card.hint} html taps={false} />}
                  {card.face}
                </button>
              ) : (
                <div className="cascade-card" onClick={click(card, false)}>
                  {card.face}
                </div>
              )}
              {asks && (
                <button
                  type="button"
                  className="cascade-act"
                  onClick={(event) => {
                    event.stopPropagation();
                    card.answer(anchorOf(event));
                  }}
                >
                  {card.act()}
                </button>
              )}
            </div>
          );
        })}
      </div>
    </div>
  );
}
