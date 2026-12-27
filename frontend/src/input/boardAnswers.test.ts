import { describe, expect, it } from 'vitest';
import { afterPick, goesOnOnBoard, offerOf, pickOffer, SELECT_HINT, withHovered } from './boardAnswers';
import { moves } from './answers';
import { layoutFor } from '../table/board/layout';
import { schema } from '../wire/schema';
import type { InputProjection, SkillCard } from '../wire/types';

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

    expect(keys(offerOf(moves(movement), []).targets)).toEqual(['card:SkillCard:PREVENTIVE_POLICY:5', 'location:COMMAND', 'location:PRESS_ROOM']);
  });

  it('asks what a card clicked in the hand is for where an interrupt window takes it two ways: played, or discarded for Hotshot', () => {
    const planning = card('STRATEGIC_PLANNING', 3);
    const repair = card('REPAIR', 1);
    const answer = (cards: SkillCard[], discard: SkillCard | null = null) => ({ kind: 'PlayInterruptCardEvent', playerNumber: 1, cards, calculationsModifier: null, ability: discard ? 'HOTSHOT' : null, discard, result: null });
    const window = (...events: unknown[]) => moves({ kind: 'Decide', player: 1, action: 'PlayInterruptCardEvent', constraints: [], answers: { events, shapes: [] } } as unknown as InputProjection);
    const click = (all: ReturnType<typeof moves>, clicked: SkillCard) => afterPick(all, [], { type: 'card', deck: 'SkillCard', card: clicked });
    const kat = window(answer([]), answer([planning]), answer([], planning), answer([], repair));

    expect(click(kat, planning).left).toEqual([kat[1], kat[2]]);
    expect(click(kat, planning).send).toBeNull();
    expect(click(kat, repair).send).toEqual(kat[3]);
    // without the ability, as on its tile in the panel
    const plain = window(answer([]), answer([planning]));
    expect(keys(offerOf(plain, []).targets)).toEqual(['card:SkillCard:STRATEGIC_PLANNING:3']);
    expect(click(plain, planning).send).toEqual(plain[1]);
  });

  it('sends a move to a destination at once, and picks the discard of one to another ship', () => {
    const all = moves(pendingMove);

    expect(afterPick(all, [], { type: 'location', location: 'COMMAND' }).send?.event?.destination).toBe('COMMAND');
    expect(afterPick(all, [], { type: 'location', location: 'PRESS_ROOM' }).send?.pick?.component).toBe('discardCard');
  });

  it("lights only what starts a kind in the Action step: the location's Act chip and the cards", () => {
    const offer = offerOf(moves(actionStep), []);

    expect(keys(offer.targets)).toEqual(['card:SkillCard:EXECUTIVE_ORDER:2']);
    expect([...offer.acts.entries()].map(([location, act]) => [location, act.kind, act.moves.length])).toEqual([['RESEARCH_LAB', 'ResearchLabEvent', 1]]);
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
    expect(afterPick(all, [], { type: 'ship', id: 1 }).left).toHaveLength(2);
    expect(keys(offerOf(all, [{ type: 'ship', id: 1 }]).targets)).toEqual(['location:GALACTICA_SPACE_1', 'ship:30']);
    expect(afterPick(all, [{ type: 'ship', id: 1 }], { type: 'ship', id: 30 }).send).toEqual(all[1]);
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

  it("opens no popover beside an Act chip whose action goes on on the board, and keeps it for one that doesn't", () => {
    const comms = (a: number, b: number) => ({ kind: 'CommunicationsEvent', playerNumber: 1, civilianShipId1: a, civilianShipId2: b, anywhere: false });
    const lab = (skillCardColor: string) => ({ kind: 'ResearchLabEvent', playerNumber: 1, skillCardColor });
    const all = moves(choice([decision('ActionEvent'), noOp], [{ option: 0, answers: { events: [comms(41, 47), comms(41, 52), comms(47, 52), lab('ENGINEERING'), lab('TACTICS')], shapes: [] } }]));

    // Communications lights the civilian ships; the Research Lab's draw lights nothing
    expect(goesOnOnBoard(all, [], { type: 'kind', kind: 'CommunicationsEvent' })).toBe(true);
    expect(goesOnOnBoard(all, [], { type: 'kind', kind: 'ResearchLabEvent' })).toBe(false);
    // only the chip: a ship's click keeps its popover
    expect(goesOnOnBoard(all, [], { type: 'ship', id: 41 })).toBe(false);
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

    const offer = pickOffer(raiders, [1019], [card])!;
    expect(keys(offer.targets)).toEqual(['ship:1018', 'ship:1020', 'ship:1021']);
    expect([...offer.picked].sort()).toEqual(['card:QuorumCard:AUTHORIZATION_OF_BRUTAL_FORCE', 'ship:1019']);
    // only its own picks take a click back
    expect([...offer.unpicks!]).toEqual(['ship:1019']);
    expect(offer.hint).toBe(SELECT_HINT);
    // full, it lights nothing more
    expect(keys(pickOffer(raiders, [1018, 1019, 1020], [])!.targets)).toEqual([]);
    // a picker of cards keeps the panel's picks, and the board lights what the moves name
    expect(pickOffer(moves(pendingMove)[1], [], [])).toBeNull();
    expect(pickOffer(null, [], [])).toBeNull();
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
