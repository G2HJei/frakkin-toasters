import { describe, expect, it } from 'vitest';
import { afterPick, boardAsks, litHint, offerOf, pickOffer, SELECT_HINT, withHovered } from './boardAnswers';
import { moves, tableMoves } from './answers';
import { layoutFor } from '../table/board/layout';
import { tableContext } from '../table/tableContext';
import { schema } from '../wire/schema';
import type { GameProjection, InputProjection, SkillCard } from '../wire/types';
import { useSelection } from './selection';

const card = (type: string, value: number) => ({ type, value }) as SkillCard;
const decision = (action: string) => ({ kind: 'Single', event: { kind: 'PlayerDecisionEvent', playerNumber: 1, action, eventConstraints: [] } });
const noOp = { kind: 'Single', event: { kind: 'NoOpEvent', playerNumber: 1 } };

// A move on Galactica needs no discard, one to Colonial One picks a card of the hand.
const pendingMove = {
  kind: 'Decide',
  player: 1,
  action: 'MoveEvent',
  constraints: [],
  answers: {
    events: [{ kind: 'MoveEvent', playerNumber: 1, destination: 'COMMAND', discardCard: null }],
    shapes: [
      {
        example: { kind: 'MoveEvent', playerNumber: 1, destination: 'PRESS_ROOM', discardCard: card('EXECUTIVE_ORDER', 2) },
        pick: { kind: 'SkillCardPick', component: 'discardCard', cards: [card('EXECUTIVE_ORDER', 2)], min: 1, max: 1, ordered: false, minStrength: 0 },
      },
    ],
  },
} as unknown as InputProjection;

function choice(options: unknown[], answers: unknown[]): InputProjection {
  return { kind: 'Choose', player: 1, options, answers } as unknown as InputProjection;
}

const order = (target: number) => ({ kind: 'ExecutiveOrderEvent', playerNumber: 1, card: card('EXECUTIVE_ORDER', 2), targetPlayerNumber: target });
const actionStep = choice(
  [decision('ActionEvent'), noOp],
  [{ option: 0, answers: { events: [{ kind: 'ResearchLabEvent', playerNumber: 1, skillCardColor: 'TACTICS' }, order(2), order(3), { kind: 'LaunchNukeEvent', playerNumber: 1, area: 'GALACTICA_SPACE_1' }], shapes: [] } }],
);

const activation = (fighter: number, moveLocation: string | null, attack: number | null) => ({
  kind: 'ActivateViperEvent',
  playerNumber: 1,
  activation: { launchShipType: null, launchLocation: null, humanFighterId: fighter, moveLocation, attackCylonShipId: attack, escortCivilianShipId: null },
});
const viperDecision = {
  kind: 'Decide',
  player: 1,
  action: 'ActivateViperEvent',
  constraints: [],
  answers: { events: [activation(1, 'GALACTICA_SPACE_1', null), activation(1, null, 30), activation(2, 'GALACTICA_SPACE_1', null)], shapes: [] },
} as unknown as InputProjection;

const keys = (map: Map<string, unknown>) => [...map.keys()].sort();
const tableOf = (game: unknown) => tableContext(game as GameProjection, false, 1);
const empty = tableOf({ players: [] });

describe('the board', () => {
  it.each(['KOBOL', 'EARTH'])('places every location of the schema under %s', (objective) => {
    // Demetrius and the Rebel Basestar come only with Earth, in its ship box; the New Caprica board only with New
    // Caprica, in Colonial One's place
    const newCaprica = ['MEDICAL_CENTER', 'RESISTANCE_HQ', 'DETENTION', 'OCCUPATION_AUTHORITY', 'BREEDERS_CANYON', 'SHIPYARD'];
    const earth = ['HYBRID_TANK', 'DATASTREAM', 'RAIDER_BAY', 'BRIDGE', 'TACTICAL_PLOT', 'CAPTAINS_CABIN'];
    const offBoard = objective === 'EARTH' ? newCaprica : [...earth, ...newCaprica];
    const locations = (schema.types.Location as { values: string[] }).values
      .filter((location) => !offBoard.includes(location));
    const placed = layoutFor(objective).locations;

    expect(locations.filter((location) => !(location in placed))).toEqual([]);
    expect(Object.keys(placed).filter((location) => !locations.includes(location))).toEqual([]);
  });

  it("lights a move's destinations, also while the Movement step offers it beside a card", () => {
    expect(keys(offerOf(moves(pendingMove), []).targets)).toEqual(['location:COMMAND', 'location:PRESS_ROOM']);
    const movement = choice(
      [decision('MoveEvent'), decision('MovementAbilityEvent'), noOp],
      [
        { option: 0, answers: (pendingMove as { answers: unknown }).answers },
        { option: 1, answers: { events: [{ kind: 'PreventivePolicyEvent', playerNumber: 1, card: card('PREVENTIVE_POLICY', 5), resource: 'FUEL' }], shapes: [] } },
      ],
    );

    expect(keys(offerOf(moves(movement), []).targets)).toEqual(['card:SkillCard:PREVENTIVE_POLICY:5', 'location:COMMAND', 'location:PRESS_ROOM', 'piece:resource:FUEL']);
  });

  it('asks what a card clicked in the hand is for where an interrupt window takes it two ways: played, or discarded for Hotshot', () => {
    const planning = card('STRATEGIC_PLANNING', 3);
    const repair = card('REPAIR', 1);
    const answer = (cards: SkillCard[], discard: SkillCard | null = null) => ({ kind: 'PlayInterruptCardEvent', playerNumber: 1, cards, calculationsModifier: null, ability: discard ? 'HOTSHOT' : null, discard, result: null });
    const window = (...events: unknown[]) => moves({ kind: 'Decide', player: 1, action: 'PlayInterruptCardEvent', constraints: [], answers: { events, shapes: [] } } as unknown as InputProjection);
    const click = (all: ReturnType<typeof moves>, clicked: SkillCard) => afterPick(all, [], { type: 'card', deck: 'SkillCard', card: clicked }, empty);
    const kat = window(answer([]), answer([planning]), answer([], planning), answer([], repair));

    expect(click(kat, planning).left).toEqual([kat[1], kat[2]]);
    expect(click(kat, planning).send).toBeNull();
    expect(click(kat, repair).send).toEqual(kat[3]);
    // without the ability, as on its tile in the panel
    const plain = window(answer([]), answer([planning]));
    expect(keys(offerOf(plain, []).targets)).toEqual(['card:SkillCard:STRATEGIC_PLANNING:3']);
    expect(click(plain, planning).send).toEqual(plain[1]);
  });

  it('sends a pair picked in either order, which the engine takes both ways', () => {
    const pair = (one: SkillCard, other: SkillCard) => ({ kind: 'EngineRoomEvent', playerNumber: 1, discardCard1: one, discardCard2: other });
    const [repair, order] = [card('REPAIR', 1), card('EXECUTIVE_ORDER', 2)];
    const all = moves({ ...pendingMove, action: 'ActionEvent', answers: { events: [pair(repair, order), pair(order, repair), pair(repair, repair)], shapes: [] } } as unknown as InputProjection);
    const target = (picked: SkillCard) => ({ type: 'card', deck: 'SkillCard', card: picked }) as const;

    expect(afterPick(all, [], target(repair), empty).send).toBeNull();
    expect(afterPick(all, [target(repair)], target(order), empty).send).toEqual(all[0]);
  });

  it('sends a move to a destination at once, and picks the discard of one to another ship', () => {
    const all = moves(pendingMove);

    expect(afterPick(all, [], { type: 'location', location: 'COMMAND' }, empty).send?.event?.destination).toBe('COMMAND');
    expect(afterPick(all, [], { type: 'location', location: 'PRESS_ROOM' }, empty).send?.pick?.component).toBe('discardCard');
  });

  it('lights everything the actions of the Action step name at once: the cards, their targets, the nukes and where they go', () => {
    const offer = offerOf(moves(actionStep), []);

    expect(keys(offer.targets)).toEqual(['card:SkillCard:EXECUTIVE_ORDER:2', 'location:GALACTICA_SPACE_1', 'piece:nukes', 'player:2', 'player:3']);
    expect([...offer.acts.entries()].map(([location, act]) => [location, act.kind, act.moves.length])).toEqual([['RESEARCH_LAB', 'ResearchLabEvent', 1]]);
  });

  it('keeps every answer a place names, whatever they do, for the popover beside its click', () => {
    const area = (kind: string, more: Record<string, unknown>) => ({ kind, playerNumber: 1, ...more });
    const all = moves(
      choice([decision('ActionEvent')], [
        { option: 0, answers: { events: [area('LaunchNukeEvent', { area: 'GALACTICA_SPACE_1' }), area('MainBatteriesEvent', { spaceLocation: 'GALACTICA_SPACE_1' }), area('MainBatteriesEvent', { spaceLocation: 'GALACTICA_SPACE_2' })], shapes: [] } },
      ]),
    );
    const space1 = { type: 'location', location: 'GALACTICA_SPACE_1' } as const;
    const { left, send } = afterPick(all, [], space1, empty);

    expect(send).toBeNull();
    expect(left.map((move) => move.event?.kind)).toEqual(['LaunchNukeEvent', 'MainBatteriesEvent']);
    // they do different things, so what they light next doesn't say which is meant
    expect(boardAsks(left, offerOf(all, [space1]), empty)).toBe(false);
  });

  it('takes the plays that wait for no input beside the pending ones', () => {
    const anytime = [{ player: 1, answers: { events: [{ kind: 'DiscardNukeTokenEvent', playerNumber: 1 }], shapes: [] } }];
    const all = tableMoves({ input: pendingMove, anytime } as unknown as GameProjection);

    expect(keys(offerOf(all, []).targets)).toEqual(['location:COMMAND', 'location:PRESS_ROOM', 'piece:nukes']);
    expect(all.filter((move) => move.anytime).map((move) => move.event?.kind)).toEqual(['DiscardNukeTokenEvent']);
  });

  it("lights a card's targets once it is picked", () => {
    const offer = offerOf(moves(actionStep), [{ type: 'card', deck: 'SkillCard', card: card('EXECUTIVE_ORDER', 2) }]);

    expect(keys(offer.targets)).toEqual(['player:2', 'player:3']);
    expect(offer.picked.has('card:SkillCard:EXECUTIVE_ORDER:2')).toBe(true);
    expect(offer.acts.size).toBe(0);
  });

  it("lights a viper's activations: its fighters, where they go and what they attack", () => {
    const all = moves(viperDecision);

    expect(keys(offerOf(all, []).targets)).toEqual(['location:GALACTICA_SPACE_1', 'ship:1', 'ship:2', 'ship:30']);
    // a fighter keeps its own activations, which a popover lists
    expect(afterPick(all, [], { type: 'ship', id: 1 }, empty).left).toHaveLength(2);
    expect(keys(offerOf(all, [{ type: 'ship', id: 1 }]).targets)).toEqual(['location:GALACTICA_SPACE_1', 'ship:30']);
    expect(afterPick(all, [{ type: 'ship', id: 1 }], { type: 'ship', id: 30 }, empty).send).toEqual(all[1]);
  });

  it('lights the space areas a choice of the raider activation order names', () => {
    const area = (location: string) => ({ kind: 'Single', event: { kind: 'ActivateRaiderAreaEvent', area: location } });
    const order = choice([area('GALACTICA_SPACE_1'), area('GALACTICA_SPACE_7_8')], []);

    expect(keys(offerOf(moves(order), []).targets)).toEqual(['location:GALACTICA_SPACE_1', 'location:GALACTICA_SPACE_7_8']);
  });

  it('lights nothing for a viewer who is not asked', () => {
    const offer = offerOf(moves({ kind: 'WaitingFor', players: [2] } as InputProjection), []);

    expect(offer.targets.size + offer.acts.size).toBe(0);
  });

  it("asks on the board what an Act chip's action takes where it lights it, and beside the chip where it doesn't", () => {
    const comms = (a: number, b: number) => ({ kind: 'CommunicationsEvent', playerNumber: 1, civilianShipId1: a, civilianShipId2: b, anywhere: false });
    const lab = (skillCardColor: string) => ({ kind: 'ResearchLabEvent', playerNumber: 1, skillCardColor });
    const all = moves(choice([decision('ActionEvent'), noOp], [{ option: 0, answers: { events: [comms(41, 47), comms(41, 52), comms(47, 52), lab('ENGINEERING'), lab('TACTICS')], shapes: [] } }]));

    // Communications lights the civilian ships; the Research Lab's draw lights nothing
    const asks = (kind: string) => {
      const picked = [{ type: 'kind', kind } as const];
      return boardAsks(afterPick(all, [], picked[0], empty).left, offerOf(all, picked), empty);
    };
    expect(asks('CommunicationsEvent')).toBe(true);
    expect(asks('ResearchLabEvent')).toBe(false);
  });

  it('shows as picked what every lit move names while each names something else there: the ship whose areas light', () => {
    const move = (civilianShipId: number, location: string) => ({ kind: 'Single', event: { kind: 'MoveCivilianShipEvent', civilianShipId, location } });
    const destroy = (shipId: number) => ({ kind: 'Single', event: { kind: 'DestroyCivilianShipEvent', shipId, escortOffered: false } });
    const lit = (options: unknown[]) => [...offerOf(moves(choice(options, [])), []).targets.keys()].sort();
    const picked = (options: unknown[]) => [...offerOf(moves(choice(options, [])), []).picked].sort();

    // Communications moves ship 41: its two areas light, it shows as picked, the pass is in the panel
    expect(lit([noOp, move(41, 'GALACTICA_SPACE_4'), move(41, 'GALACTICA_SPACE_5_6')])).toEqual(['location:GALACTICA_SPACE_4', 'location:GALACTICA_SPACE_5_6']);
    expect(picked([noOp, move(41, 'GALACTICA_SPACE_4'), move(41, 'GALACTICA_SPACE_5_6')])).toEqual(['ship:41']);
    // each ship its own answer
    expect(lit([destroy(41), destroy(47)])).toEqual(['ship:41', 'ship:47']);
    expect(picked([destroy(41), destroy(47)])).toEqual([]);
    // a lone move keeps all it names: either click sends it
    expect(lit([noOp, move(41, 'GALACTICA_SPACE_4')])).toEqual(['location:GALACTICA_SPACE_4', 'ship:41']);
  });

  it("lights an open picker's ships while it takes more, and shows its picks as picked", () => {
    const brutalForce = {
      kind: 'Decide',
      player: 1,
      action: 'AuthorizationOfBrutalForceEvent',
      constraints: [],
      answers: {
        events: [],
        shapes: [
          {
            example: { kind: 'AuthorizationOfBrutalForceEvent', playerNumber: 1, shipIds: [1019, 1020, 1021] },
            pick: { kind: 'ShipPick', component: 'shipIds', shipIds: [1018, 1019, 1020, 1021], min: 3, max: 3 },
          },
        ],
      },
    } as unknown as InputProjection;
    const [raiders] = moves(brutalForce);
    const card = { type: 'card', deck: 'QuorumCard', card: 'AUTHORIZATION_OF_BRUTAL_FORCE' } as const;

    // before it opens they start it, and the one clicked is the first it takes
    expect(keys(offerOf([raiders], []).targets)).toEqual(['card:QuorumCard:AUTHORIZATION_OF_BRUTAL_FORCE', 'ship:1018', 'ship:1019', 'ship:1020', 'ship:1021']);
    useSelection.getState().pick({ type: 'ship', id: 1019 });
    useSelection.getState().startPick(afterPick([raiders], [], { type: 'ship', id: 1019 }, empty).send);
    expect(useSelection.getState().filled).toEqual([1]);
    useSelection.getState().clear();
    expect(keys(pickOffer(raiders, [], [{ type: 'ship', id: 1019 }], empty)!.targets)).toContain('ship:1019');
    // nothing says yet which it hits
    expect([...withHovered(offerOf([raiders], []), raiders).picked]).toEqual([]);

    const offer = pickOffer(raiders, [1], [card], empty)!;
    expect(keys(offer.targets)).toEqual(['ship:1018', 'ship:1020', 'ship:1021']);
    expect([...offer.picked].sort()).toEqual(['card:QuorumCard:AUTHORIZATION_OF_BRUTAL_FORCE', 'ship:1019']);
    // only its own picks take a click back
    expect([...offer.unpicks!]).toEqual(['ship:1019']);
    expect(litHint(offer, 'ship:1018', empty)).toBe(SELECT_HINT);
    // full, it lights nothing more
    expect(keys(pickOffer(raiders, [0, 1, 2], [], empty)!.targets)).toEqual([]);
    expect(pickOffer(null, [], [], empty)).toBeNull();
  });

  it("lights the cards of the hand an open picker takes, each copy its own, and none that don't come from it", () => {
    const repair = card('REPAIR', 1);
    const discard = moves({
      ...pendingMove,
      action: 'DiscardSkillCardsEvent',
      answers: {
        events: [],
        shapes: [
          {
            example: { kind: 'DiscardSkillCardsEvent', playerNumber: 1, cards: [repair, repair], discardLimit: null },
            pick: { kind: 'SkillCardPick', component: 'cards', cards: [repair, card('EXECUTIVE_ORDER', 2), repair], min: 2, max: 2, ordered: false, minStrength: 0 },
          },
        ],
      },
    } as unknown as InputProjection)[0];
    const holding = (cards: SkillCard[]) => tableOf({ players: [{ number: 1, skillCards: { cards, count: cards.length } }] });
    const hand = holding([repair, repair, card('EXECUTIVE_ORDER', 2)]);

    const offer = pickOffer(discard, [0], [], hand)!;
    expect([...offer.picked]).toEqual(['card:SkillCard:REPAIR:1']);
    expect(keys(offer.targets)).toEqual(['card:SkillCard:EXECUTIVE_ORDER:2', 'card:SkillCard:REPAIR:1:2']);
    expect(pickOffer(discard, [], [], holding([repair]))).toBeNull();
  });

  it("lights the Quorum Cards discarded from the President's hand, not the drawn ones a pick is of", () => {
    const pick = (kind: string) =>
      moves({
        ...pendingMove,
        action: kind,
        answers: {
          events: [],
          shapes: [
            {
              example: { kind, playerNumber: 1, cards: ['EULOGY'], discardLimit: null },
              pick: { kind: 'QuorumCardPick', component: 'cards', cards: ['EULOGY', 'PROBATION'], min: 1, max: 1, ordered: false },
            },
          ],
        },
      } as unknown as InputProjection)[0];
    const president = tableOf({ players: [{ number: 1 }], presidentHand: { cards: ['EULOGY', 'PROBATION'], count: 2 } });

    expect(keys(pickOffer(pick('DiscardQuorumCardsEvent'), [], [], president)!.targets)).toEqual(['card:QuorumCard:EULOGY', 'card:QuorumCard:PROBATION']);
    expect(pickOffer(pick('SetTheAgendaChoiceEvent'), [], [], president)).toBeNull();
  });
});

describe('a hovered answer', () => {
  it('shows what it names as picked, not lit: the viper and where it moves, the viper and what it attacks', () => {
    const all = moves(viperDecision);
    const offer = offerOf(all, []);

    const moving = withHovered(offer, all[0]);
    expect([...moving.picked].sort()).toEqual(['location:GALACTICA_SPACE_1', 'ship:1']);
    expect(keys(moving.targets)).toEqual(['ship:2', 'ship:30']);

    const attacking = withHovered(offer, all[1]);
    expect([...attacking.picked].sort()).toEqual(['ship:1', 'ship:30']);
    expect(keys(attacking.targets)).toEqual(['location:GALACTICA_SPACE_1', 'ship:2']);

    expect(withHovered(offer, null)).toBe(offer);
  });
});
