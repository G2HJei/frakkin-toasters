import { useState } from 'react';
import { ArtImg } from '../art/Art';
import { type ArtRef, deckPlaceArt, enumArt, skillCardArt } from '../art/images';
import { constantLabel, skillCardLabel } from '../labels/describe';
import { sortedPositions } from '../table/skillCards';
import type { SkillCard } from '../wire/types';
import { CardFace, CardRow } from './CardRow';
import { CardViewSwitch, useCardView } from './cardView';
import { placeAct, placeResult, placeState } from './moveLabels';
import { GroupTitle, PickCount, useHoldsPass } from './PickerParts';
import type { Place, Placed, Placing } from './placements';

const NONE: Placed = { top: [], bottom: [] };

/**
 * Cards to put back on a deck: a click on a card puts it in the next place it may go (on top, then at the bottom), and
 * past the last back where it was. Each place numbers its cards from the top of the deck down, a new one under the ones
 * before. Sent once as many are placed as the answers take.
 */
export function PlaceWidget({ title, placing, sendLabel, onSend }: { title: string; placing: Placing; sendLabel: string; onSend(placed: Placed): void }) {
  const [placed, setPlaced] = useState<Placed>(NONE);
  // whose covered cards show no more than their top
  const stacked = useCardView() === 'STACK';
  const skillCards = placing.type.t === 'ref' && placing.type.name === 'SkillCard';
  const order = skillCards ? sortedPositions(placing.cards as SkillCard[]) : placing.cards.map((_, at) => at);
  const count = placed.top.length + placed.bottom.length;
  const ok = count >= placing.min && count <= placing.max;
  const full = count >= placing.max;
  useHoldsPass(count > 0);
  const all = placing.min === placing.cards.length;
  const placeOf = (at: number): Place | null => (placed.top.includes(at) ? 'top' : placed.bottom.includes(at) ? 'bottom' : null);
  const state = (at: number) => {
    const place = placeOf(at);
    return placeState(place, place ? placed[place].indexOf(at) + 1 : 0, all, placing.cards.length > 1);
  };
  const nextPlace = (at: number) => {
    const cycle: (Place | null)[] = [null, ...placing.places];
    return cycle[(cycle.indexOf(placeOf(at)) + 1) % cycle.length];
  };
  const click = (at: number) => {
    if (placeOf(at) === null && full) {
      return;
    }
    const next = nextPlace(at);
    const without = { top: placed.top.filter((other) => other !== at), bottom: placed.bottom.filter((other) => other !== at) };
    setPlaced(next ? { ...without, [next]: [...without[next], at] } : without);
  };
  const label = (at: number) => cardLabel(placing.cards[at], placing.type);
  const slot = (at: number, side: Place) => {
    const place = placeOf(at);
    const shown = stacked || place === null || place === side;
    return (
      <span className="place-slot" data-place={place ?? 'none'}>
        {shown && place && <ArtImg art={deckPlaceArt(place === 'top' ? 'DECK_TOP' : 'DECK_BOTTOM')} preview={false} />}
        {shown && state(at)}
      </span>
    );
  };
  return (
    <div className="place-widget">
      <GroupTitle title={title} />
      <CardRow className="picker" picked={[...placed.top, ...placed.bottom].join()} act={(index) => placeAct(nextPlace(order[index]))}>
        {order.map((at) => {
          const place = placeOf(at);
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
              <CardFace art={cardArt(placing.cards[at], placing.type)} label={label(at)} />
              {!stacked && slot(at, 'bottom')}
            </button>
          );
        })}
      </CardRow>
      {count > 0 && (
        <p className="place-deck">{placeResult(placed.top.map(label), placed.bottom.map(label))}</p>
      )}
      <div className="actions">
        <button type="button" className="primary" disabled={!ok} onClick={() => onSend(placed)}>
          {sendLabel}
        </button>
        <button type="button" className="link" disabled={count === 0} onClick={() => setPlaced(NONE)}>
          Clear
        </button>
        <PickCount picked={count} most={placing.max} ok={ok} word="returned" />
        <CardViewSwitch />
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
