import { describe, expect, it } from 'vitest';
import type { InputProjection } from '../wire/types';
import { moves } from './answers';
import { placedList, placingChoice, placingOption, placingShape } from './placements';
import { placeEvent, placements } from '../test/placements';

const place = placeEvent;
const single = (event: unknown) => ({ kind: 'Single', event });
const choose = (options: unknown[]) => ({ kind: 'Choose', player: 1, options, answers: [], topic: null }) as unknown as InputProjection;

const [A, B, C] = ['FOOD_SHORTAGE', 'REUNITE_THE_FLEET', 'TERRORIST_INVESTIGATIONS'];

describe('a choice of placements', () => {
  it("is Gas Cloud's cards, each on top or at the bottom", () => {
    expect(placingChoice(moves(choose(placements([A, B, C]))))).toEqual(
      expect.objectContaining({ deck: 'CRISIS', cards: [A, B, C], places: ['top', 'bottom'], min: 3, max: 3 }),
    );
  });

  it('counts equal cards apart', () => {
    expect(placingChoice(moves(choose(placements([A, A, B]))))?.cards).toEqual([A, A, B]);
  });

  it("is Raptor Pilot's Destination Cards", () => {
    const input = choose(placements(['ICY_MOON', 'DEEP_SPACE'], 'PlaceDestinationCardsEvent'));

    expect(placingChoice(moves(input))).toEqual(expect.objectContaining({ deck: 'DESTINATION', cards: ['ICY_MOON', 'DEEP_SPACE'] }));
  });

  it('is a single card too', () => {
    expect(placingChoice(moves(choose(placements([C]))))?.cards).toEqual([C]);
  });

  it('leaves a choice with another option to its options', () => {
    expect(placingChoice(moves(choose([...placements([A, B]), single({ kind: 'NoOpEvent', playerNumber: 1 })])))).toBeNull();
  });

  it('sends the option that puts each place in its order, the first highest', () => {
    const all = moves(choose(placements([A, B, C])));
    const placing = placingChoice(all)!;

    // C, then A on top; B at the bottom
    expect(placingOption(all, placing, { top: [2, 0], bottom: [1] })?.event).toEqual(place([C, A], [B]));
    expect(placingOption(all, placing, { top: [], bottom: [1, 2, 0] })?.event).toEqual(place([], [B, C, A]));
  });

  it('finds no option for a placement the choice lacks', () => {
    const all = moves(choose(placements([A, B])));
    const placing = placingChoice(all)!;

    expect(placingOption(all, placing, { top: [0], bottom: [] })).toBeNull();
  });
});

describe('an ordered pick', () => {
  const shape = (kind: string, component: string, pick: string, cards: string[], ordered = true, min = cards.length) =>
    moves({
      kind: 'Decide',
      player: 1,
      action: kind,
      constraints: [],
      answers: { events: [], shapes: [{ example: { kind, playerNumber: 1, [component]: cards }, pick: { kind: pick, component, cards, min, max: min, ordered } }] },
      topic: null,
    } as unknown as InputProjection)[0];

  it("puts Hybrid Tank's cards on top, the first highest", () => {
    const placing = placingShape(shape('ReorderTopCrisisCardsEvent', 'order', 'CrisisCardPick', [A, B, C]))!;

    expect(placing).toEqual(expect.objectContaining({ deck: 'CRISIS', places: ['top'], min: 3, max: 3 }));
    expect(placedList(placing, { top: [1, 2, 0], bottom: [] })).toEqual([B, C, A]);
  });

  it("puts Set the Agenda's cards at the bottom", () => {
    const placing = placingShape(shape('SetTheAgendaChoiceEvent', 'cards', 'QuorumCardPick', ['FOOD_RATIONING', 'RESIGNATION', 'ARREST_ORDER'], true, 2))!;

    expect(placing).toEqual(expect.objectContaining({ deck: 'QUORUM', places: ['bottom'], min: 2, max: 2 }));
    expect(placedList(placing, { top: [], bottom: [2, 0] })).toEqual(['ARREST_ORDER', 'FOOD_RATIONING']);
  });

  it('is no placement unordered', () => {
    expect(placingShape(shape('ReorderTopCrisisCardsEvent', 'order', 'CrisisCardPick', [A, B], false))).toBeNull();
  });
});
