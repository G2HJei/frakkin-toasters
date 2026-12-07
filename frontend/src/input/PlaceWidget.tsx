import { useState } from 'react';
import { ArtImg } from '../art/Art';
import { type ArtRef, deckPlaceArt, enumArt, skillCardArt } from '../art/images';
import { constantLabel, skillCardLabel } from '../labels/describe';
import { sortedPositions } from '../table/skillCards';
import type { SkillCard } from '../wire/types';
import { FullHand } from './FullHand';
import { placeHint, placeResult, placeState } from './moveLabels';
import type { Place, Placed, Placing } from './placements';

const NONE: Placed = { top: [], bottom: [] };

/**
 * Cards to put back on a deck: a click on a card puts it in the next place it may go (on top, then at the bottom), and
 * past the last back where it was. A card's place shows above it for the top and below it for the bottom, undecided on
 * both sides; each place numbers its cards from the top of the deck down, a new one under the ones before, and the line
 * under them shows the result. Sent once as many are placed as the answers take.
 */
export function PlaceWidget({ title, placing, onSend }: { title: string; placing: Placing; onSend(placed: Placed): void }) {
  const [placed, setPlaced] = useState<Placed>(NONE);
  const skillCards = placing.type.t === 'ref' && placing.type.name === 'SkillCard';
  const order = skillCards ? sortedPositions(placing.cards as SkillCard[]) : placing.cards.map((_, at) => at);
  const count = placed.top.length + placed.bottom.length;
  const ok = count >= placing.min && count <= placing.max;
  const full = count >= placing.max;
  const all = placing.min === placing.cards.length;
  const placeOf = (at: number): Place | null => (placed.top.includes(at) ? 'top' : placed.bottom.includes(at) ? 'bottom' : null);
  const state = (at: number) => {
    const place = placeOf(at);
    return placeState(place, place ? placed[place].indexOf(at) + 1 : 0, all, placing.cards.length > 1);
  };
  const click = (at: number) => {
    const now = placeOf(at);
    if (now === null && full) {
      return;
    }
    const cycle: (Place | null)[] = [null, ...placing.places];
    const next = cycle[(cycle.indexOf(now) + 1) % cycle.length];
    const without = { top: placed.top.filter((other) => other !== at), bottom: placed.bottom.filter((other) => other !== at) };
    setPlaced(next ? { ...without, [next]: [...without[next], at] } : without);
  };
  const label = (at: number) => cardLabel(placing.cards[at], placing.type);
  // the side of the card that tells its place: the top's above it, the bottom's below it, an undecided card both
  const slot = (at: number, side: Place) => {
    const place = placeOf(at);
    const shown = place === null || place === side;
    return (
      <span className="place-slot" data-place={place ?? 'none'}>
        {shown && place && <ArtImg art={deckPlaceArt(place === 'top' ? 'DECK_TOP' : 'DECK_BOTTOM')} preview={false} />}
        {shown && state(at)}
      </span>
    );
  };
  const status = (
    <>
      {placeHint(placing.places)}
      <span className={ok ? 'count-ok' : 'count-off'}>
        {' · '}
        {count} of {placing.min === placing.max ? placing.max : `${placing.min} to ${placing.max}`} placed
      </span>
    </>
  );
  // a send from the full size view closes it first
  const buttons = (before?: () => void) => (
    <>
      <button type="button" className="primary" disabled={!ok} onClick={() => {
        before?.();
        onSend(placed);
      }}>
        Send
      </button>
      <button type="button" className="link" disabled={count === 0} onClick={() => setPlaced(NONE)}>
        Clear
      </button>
    </>
  );
  return (
    <div className="place-widget">
      <p className="group-title">{title}</p>
      <p className="constraint">{status}</p>
      <div className="picker">
        {order.map((at) => {
          const place = placeOf(at);
          const art = cardArt(placing.cards[at], placing.type);
          return (
            <button
              key={at}
              type="button"
              className={`tile card-pick place-card ${place ? 'picked' : ''}`.trim()}
              data-place={place ?? 'none'}
              aria-pressed={place !== null}
              aria-label={`${label(at)}: ${state(at)}`}
              disabled={place === null && full}
              onClick={() => click(at)}
            >
              {slot(at, 'top')}
              {art && <ArtImg art={art} />}
              <span className="pick-label">{label(at)}</span>
              {slot(at, 'bottom')}
            </button>
          );
        })}
      </div>
      {count > 0 && (
        <p className="place-deck">{placeResult(placed.top.map(label), placed.bottom.map(label))}</p>
      )}
      <div className="actions">
        {buttons()}
        <FullHand title={title} detail={status} actions={buttons} sections={[{
            cards: order.map((at) => {
              const place = placeOf(at);
              return {
                art: cardArt(placing.cards[at], placing.type),
                label: label(at),
                pressed: place !== null,
                disabled: place === null && full,
                above: slot(at, 'top'),
                below: slot(at, 'bottom'),
                title: state(at),
                onClick: () => click(at),
              };
            }),
          }]} />
      </div>
    </div>
  );
}

function cardArt(card: unknown, type: Placing['type']): ArtRef | null {
  if (type.t === 'ref' && type.name === 'SkillCard') {
    return skillCardArt(card as SkillCard);
  }
  return enumArt(type.name ?? '', card as string);
}

function cardLabel(card: unknown, type: Placing['type']): string {
  if (type.t === 'ref' && type.name === 'SkillCard') {
    return skillCardLabel(card as SkillCard);
  }
  return constantLabel(type.name ?? '', card as string);
}
