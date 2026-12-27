import { act, cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AnswerPanel, choiceCardKeys } from './AnswerPanel';
import { useSelection } from './selection';
import { Table, tableContext } from '../table/tableContext';
import type { GameProjection } from '../wire/types';
import { placeEvent, placements } from '../test/placements';

const card = (type: string, value: number) => ({ type, value });
const players = [
  { number: 1, character: 'WILLIAM_ADAMA', location: 'COMMAND' },
  { number: 2, character: 'LAURA_ROSLIN', location: 'PRESIDENTS_OFFICE' },
];

function game(input: unknown): GameProjection {
  return { viewer: { kind: 'PlayerViewer', playerNumber: 1 }, players, input } as unknown as GameProjection;
}

function renderPanel(projection: GameProjection) {
  const onMove = vi.fn();
  const view = render(
    <Table.Provider value={tableContext(projection, false, 1)}>
      <AnswerPanel onMove={onMove} />
    </Table.Provider>,
  );
  return { onMove, ...view };
}

const decision = (action: string) => ({ kind: 'Single', event: { kind: 'PlayerDecisionEvent', playerNumber: 1, action, eventConstraints: [] } });

beforeEach(() => useSelection.getState().clear());

const count = (container: HTMLElement) => container.querySelector('.pick-count');
const titles = (container: HTMLElement) => [...container.querySelectorAll('.group-title')].map((title) => title.textContent);

describe('the answers', () => {
  it("unfold the Action step's action on a click, and send an answer with its option", () => {
    const order = { kind: 'ExecutiveOrderEvent', playerNumber: 1, card: card('EXECUTIVE_ORDER', 2), targetPlayerNumber: 2 };
    const { onMove } = renderPanel(
      game({
        kind: 'Choose',
        player: 1,
        options: [decision('ActionEvent'), { kind: 'Single', event: { kind: 'NoOpEvent', playerNumber: 1 } }],
        answers: [{ option: 0, answers: { events: [{ kind: 'CommandEvent', playerNumber: 1, anywhere: false }, order], shapes: [] } }],
      }),
    );

    // every section starts closed
    expect(screen.getByRole('button', { name: 'Take an action' })).toHaveAttribute('aria-expanded', 'false');
    expect(screen.queryByRole('button', { name: /Executive Order/ })).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Take an action' }));
    expect(screen.getByRole('button', { name: 'Take an action' })).toHaveAttribute('aria-expanded', 'true');
    fireEvent.click(screen.getByRole('button', { name: /Executive Order/ }));
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ option: 0, submits: true, event: order }), order);

    fireEvent.click(screen.getByRole('button', { name: /Pass/ }));
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ option: 1, submits: false }), { kind: 'NoOpEvent', playerNumber: 1 });
  });

  const drawOf = (limit: string) => (selection: Record<string, number>) => ({ kind: 'DrawSkillCardsEvent', playerNumber: 1, selection, drawLimit: limit });
  const drawing = (limit: string, selections: Record<string, number>[]) =>
    game({ kind: 'Decide', player: 1, action: 'DrawSkillCardsEvent', constraints: [limit], answers: { events: selections.map(drawOf(limit)), shapes: [] } });
  it('passes a draw a player may leave, under its counts', () => {
    const pick = (selection: Record<string, number>) => ({ kind: 'PickDrawEvent', playerNumber: 1, selection, drawLimit: 'MAY_DRAW_2' });
    const events = [pick({}), pick({ TACTICS: 2 }), pick({ TACTICS: 1, PILOTING: 1 }), pick({ PILOTING: 2 })];
    const { container, onMove } = renderPanel(game({ kind: 'Decide', player: 1, action: 'PickDrawEvent', constraints: ['MAY_DRAW_2'], answers: { events, shapes: [] } }));

    expect(container.querySelectorAll('.count-key')).toHaveLength(2);
    expect(container.querySelector('.constraint')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Tactics' }));
    expect(screen.getByRole('button', { name: 'Pass' })).toBeDisabled();
    fireEvent.click(screen.getByRole('button', { name: 'Clear' }));
    fireEvent.click(screen.getByRole('button', { name: 'Pass' }));
    expect(onMove.mock.calls[0][1]).toMatchObject({ kind: 'PickDrawEvent', selection: {} });
  });

  const offered = (container: HTMLElement) => [...container.querySelectorAll('.count-key')].map((key) => key.getAttribute('aria-label'));
  const open = (container: HTMLElement) => [...container.querySelectorAll('.count-key:enabled')].map((key) => key.getAttribute('aria-label'));
  const counted = (container: HTMLElement) => Object.fromEntries([...container.querySelectorAll('.count-key')].map((key) => [key.getAttribute('aria-label'), key.querySelectorAll('.pip.on').length]));

  it('count a draw per color, a click taking one more and going back to none past the most an answer allows', () => {
    const draw = drawOf('DRAW_EXACTLY_2');
    const { onMove, container } = renderPanel(drawing('DRAW_EXACTLY_2', [{ LEADERSHIP: 2 }, { LEADERSHIP: 1, TACTICS: 1 }, { TACTICS: 1, ENGINEERING: 1 }]));
    const send = screen.getByRole('button', { name: 'Draw Skill Cards' });

    expect(offered(container)).toEqual(['Leadership', 'Tactics', 'Engineering']);
    expect(send).toBeDisabled();
    fireEvent.click(screen.getByRole('button', { name: 'Leadership' }));
    fireEvent.click(screen.getByRole('button', { name: 'Leadership' }));
    expect(counted(container)).toEqual({ Leadership: 2, Tactics: 0, Engineering: 0 });
    // full: Tactics and Engineering stay in their place, closed
    expect(open(container)).toEqual(['Leadership']);
    // two is the most: the next click puts them back
    fireEvent.click(screen.getByRole('button', { name: 'Leadership' }));
    expect(counted(container)).toEqual({ Leadership: 0, Tactics: 0, Engineering: 0 });
    expect(screen.getByRole('button', { name: 'Leadership' })).toHaveAttribute('aria-pressed', 'false');
    fireEvent.click(screen.getByRole('button', { name: 'Tactics' }));
    // no answer has 2 Tactics
    fireEvent.click(screen.getByRole('button', { name: 'Tactics' }));
    expect(counted(container)).toEqual({ Leadership: 0, Tactics: 0, Engineering: 0 });
    fireEvent.click(screen.getByRole('button', { name: 'Tactics' }));
    fireEvent.click(screen.getByRole('button', { name: 'Leadership' }));
    expect(counted(container)).toEqual({ Leadership: 1, Tactics: 1, Engineering: 0 });
    fireEvent.click(send);
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: draw({ LEADERSHIP: 1, TACTICS: 1 }) }), draw({ LEADERSHIP: 1, TACTICS: 1 }));
  });

  const pips = (name: string) => screen.getByRole('button', { name }).querySelectorAll('.pip').length;

  it("close the colors the draw's picks leave no room for, in their place", () => {
    // Tactics 2, Piloting 2 and Leadership or Engineering 1
    const { container } = renderPanel(
      drawing('DRAW_EXACTLY_5', [
        { TACTICS: 2, PILOTING: 2, LEADERSHIP: 1 },
        { TACTICS: 2, PILOTING: 2, ENGINEERING: 1 },
      ]),
    );

    expect(open(container)).toEqual(['Leadership', 'Engineering']);
    fireEvent.click(screen.getByRole('button', { name: 'Engineering' }));
    expect(offered(container)).toEqual(['Tactics', 'Piloting', 'Leadership', 'Engineering']);
    expect(screen.getByRole('button', { name: 'Leadership' })).toBeDisabled();
    // back to none: Leadership fits again
    fireEvent.click(screen.getByRole('button', { name: 'Engineering' }));
    expect(open(container)).toEqual(['Leadership', 'Engineering']);
  });

  it('pick what every answer of a draw has from the start, first and fixed, and leave the colors that share a count', () => {
    const draw = drawOf('DRAW_EXACTLY_5');
    // the Receive Skills step of "1xTa, 2xPi, 2xL/Po"
    const { onMove, container } = renderPanel(
      drawing('DRAW_EXACTLY_5', [
        { TACTICS: 1, PILOTING: 2, LEADERSHIP: 2 },
        { TACTICS: 1, PILOTING: 2, LEADERSHIP: 1, POLITICS: 1 },
        { TACTICS: 1, PILOTING: 2, POLITICS: 2 },
      ]),
    );
    const send = screen.getByRole('button', { name: 'Draw Skill Cards' });

    expect(offered(container)).toEqual(['Tactics', 'Piloting', 'Politics', 'Leadership']);
    expect(counted(container)).toEqual({ Tactics: 1, Piloting: 2, Politics: 0, Leadership: 0 });
    expect(screen.getByRole('button', { name: 'Tactics' })).toHaveAttribute('aria-pressed', 'true');
    expect(open(container)).toEqual(['Politics', 'Leadership']);
    expect(send).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Clear' })).toBeDisabled();
    // the 2 of Leadership or Politics: one of each leaves room for no more of either
    expect([pips('Politics'), pips('Leadership')]).toEqual([2, 2]);
    fireEvent.click(screen.getByRole('button', { name: 'Leadership' }));
    expect(pips('Politics')).toBe(1);
    fireEvent.click(screen.getByRole('button', { name: 'Politics' }));
    expect(counted(container)).toEqual({ Tactics: 1, Piloting: 2, Politics: 1, Leadership: 1 });
    expect(screen.getByRole('button', { name: 'Leadership' })).toHaveAttribute('data-full', 'true');
    // the cards every answer has stay
    fireEvent.click(screen.getByRole('button', { name: 'Clear' }));
    expect(counted(container)).toEqual({ Tactics: 1, Piloting: 2, Politics: 0, Leadership: 0 });
    fireEvent.click(screen.getByRole('button', { name: 'Politics' }));
    fireEvent.click(screen.getByRole('button', { name: 'Politics' }));
    fireEvent.click(send);
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: draw({ TACTICS: 1, PILOTING: 2, POLITICS: 2 }) }), draw({ TACTICS: 1, PILOTING: 2, POLITICS: 2 }));
  });

  it('take a color of a draw back to what every answer has, not to none', () => {
    const draw = drawOf('DRAW_EXACTLY_5');
    // Helena Cain's "2xL, 2xTa, 1xTa/L": 2 of each, and one more of either
    const { onMove, container } = renderPanel(
      drawing('DRAW_EXACTLY_5', [
        { LEADERSHIP: 3, TACTICS: 2 },
        { LEADERSHIP: 2, TACTICS: 3 },
      ]),
    );

    expect(counted(container)).toEqual({ Leadership: 2, Tactics: 2 });
    expect(open(container)).toEqual(['Leadership', 'Tactics']);
    fireEvent.click(screen.getByRole('button', { name: 'Leadership' }));
    expect(counted(container)).toEqual({ Leadership: 3, Tactics: 2 });
    // its 2 stay picked, without room for more
    expect(screen.getByRole('button', { name: 'Tactics' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Tactics' })).toHaveAttribute('aria-pressed', 'true');
    fireEvent.click(screen.getByRole('button', { name: 'Leadership' }));
    expect(counted(container)).toEqual({ Leadership: 2, Tactics: 2 });
    fireEvent.click(screen.getByRole('button', { name: 'Tactics' }));
    fireEvent.click(screen.getByRole('button', { name: 'Draw Skill Cards' }));
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: draw({ LEADERSHIP: 2, TACTICS: 3 }) }), draw({ LEADERSHIP: 2, TACTICS: 3 }));
  });

  it('close the other colors once a draw of any colors is full, and offer none that no answer has', () => {
    const any = ['POLITICS', 'LEADERSHIP', 'TACTICS', 'PILOTING', 'ENGINEERING', 'TREACHERY'];
    const pairs = any.flatMap((first, at) => any.slice(at).map((second) => (first === second ? { [first]: 2 } : { [first]: 1, [second]: 1 })));
    const { container } = renderPanel(drawing('DRAW_EXACTLY_2_OF_ANY_COLOR', pairs));

    expect(open(container)).toHaveLength(6);
    fireEvent.click(screen.getByRole('button', { name: 'Politics' }));
    fireEvent.click(screen.getByRole('button', { name: 'Treachery' }));
    expect(offered(container)).toHaveLength(6);
    expect(open(container)).toEqual(['Politics', 'Treachery']);
    expect(screen.getByRole('button', { name: 'Draw Skill Cards' })).toBeEnabled();
    fireEvent.click(screen.getByRole('button', { name: 'Clear' }));
    expect(open(container)).toHaveLength(6);
  });

  it("pick a shape's cards and send them once there are enough", () => {
    const cards = [card('REPAIR', 1), card('CONSOLIDATE_POWER', 2), card('BAIT', 0)];
    const example = { kind: 'DiscardSkillCardsEvent', playerNumber: 1, cards: [cards[0], cards[1]], discardLimit: 'DISCARD_EXACTLY_2' };
    const { onMove, container } = renderPanel(
      game({
        kind: 'Decide',
        player: 1,
        action: 'DiscardSkillCardsEvent',
        constraints: ['DISCARD_EXACTLY_2'],
        answers: { events: [], shapes: [{ example, pick: { kind: 'SkillCardPick', component: 'cards', cards, min: 2, max: 2, ordered: false, minStrength: 0 } }] },
      }),
    );

    // the only answer: its picker is there at once, and only the count says how many
    expect(screen.queryByRole('button', { name: 'Back to the answers' })).toBeNull();
    expect(container.querySelector('.constraint')).toBeNull();
    expect(titles(container)).toEqual([]);
    const send = screen.getByRole('button', { name: 'Confirm' });
    fireEvent.click(screen.getByRole('button', { name: 'Bait 0' }));
    expect(send).toBeDisabled();
    expect(count(container)).toHaveTextContent(/^1 of 2 selected$/);
    expect(count(container)).toHaveClass('count-off');
    fireEvent.click(screen.getByRole('button', { name: 'Repair 1' }));
    expect(count(container)).toHaveTextContent(/^2 of 2 selected$/);
    expect(count(container)).toHaveClass('count-ok');
    // two is the most
    fireEvent.click(screen.getByRole('button', { name: 'Consolidate Power 2' }));
    expect(screen.getByRole('button', { name: 'Consolidate Power 2' })).toHaveAttribute('aria-pressed', 'false');
    fireEvent.click(send);
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ pick: expect.anything() }), { ...example, cards: [card('BAIT', 0), card('REPAIR', 1)] });
  });

  // "Selfish" discards to a strength, not a number of cards
  it('say the strength a pick needs, and how much of it is picked', () => {
    const cards = [card('EXECUTIVE_ORDER', 2), card('MAXIMUM_FIREPOWER', 4)];
    const example = { kind: 'RevealPersonalGoalEvent', playerNumber: 1, goal: 'SELFISH', discards: cards };
    const { container } = renderPanel(
      game({
        kind: 'Decide',
        player: 1,
        action: 'ActionEvent',
        constraints: [],
        answers: { events: [], shapes: [{ example, pick: { kind: 'SkillCardPick', component: 'discards', cards, min: 2, max: 2, ordered: false, minStrength: 6 } }] },
      }),
    );

    expect(screen.getByText('Discard skill cards with combined strength of 6')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Executive Order 2' }));
    expect(count(container)).toHaveTextContent(/^1 selected, strength 2 of 6$/);
    fireEvent.click(screen.getByRole('button', { name: 'Maximum Firepower 4' }));
    expect(count(container)).toHaveTextContent(/^2 selected, strength 6 of 6$/);
    expect(count(container)).toHaveClass('count-ok');
  });

  // every ordered pair of different cards, as the search lists the Engine Room's two discards
  const engineRoom = (hand: { type: string; value: number }[]) => ({
    kind: 'Decide',
    player: 1,
    action: 'ActionEvent',
    constraints: [],
    answers: {
      events: hand.flatMap((first, at) => hand.filter((_, other) => other !== at).map((second) => ({ kind: 'EngineRoomEvent', playerNumber: 1, discardCard1: first, discardCard2: second }))),
      shapes: [],
    },
  });

  it("pick the Engine Room's two cards from one pool, held to the answers", () => {
    const hand = [card('REPAIR', 1), card('BAIT', 0), card('EXECUTIVE_ORDER', 2), card('LAUNCH_SCOUT', 3)];
    const { onMove, container } = renderPanel(game(engineRoom(hand)));

    expect(container.querySelectorAll('button.chip')).toHaveLength(0);
    expect(screen.getByRole('group', { name: 'Discard card' })).toHaveTextContent(/^Discard 2 cards to activate/);
    // the location's name at its pin
    expect(container.querySelector('.group-title [data-art^="Glyph/LOCATION"]')).toBeInTheDocument();
    const send = screen.getByRole('button', { name: 'Activate' });
    fireEvent.click(screen.getByRole('button', { name: 'Bait 0' }));
    expect(send).toBeDisabled();
    expect(count(container)).toHaveTextContent(/^1 of 2 selected$/);
    expect(count(container)).toHaveClass('count-off');
    fireEvent.click(screen.getByRole('button', { name: 'Repair 1' }));
    expect(count(container)).toHaveClass('count-ok');
    // a pair: the others are closed
    expect(screen.getByRole('button', { name: 'Launch Scout 3' })).toBeDisabled();
    fireEvent.click(send);
    const listed = { kind: 'EngineRoomEvent', playerNumber: 1, discardCard1: hand[0], discardCard2: hand[1] };
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: listed }), listed);
  });

  it("pick a shape's cards full size, the panel's tiles pressed alike, and send them from there", () => {
    const cards = [card('REPAIR', 1), card('CONSOLIDATE_POWER', 2), card('BAIT', 0)];
    const example = { kind: 'DiscardSkillCardsEvent', playerNumber: 1, cards: [cards[0], cards[1]], discardLimit: 'DISCARD_EXACTLY_2' };
    const { onMove, container } = renderPanel(
      game({
        kind: 'Decide',
        player: 1,
        action: 'DiscardSkillCardsEvent',
        constraints: ['DISCARD_EXACTLY_2'],
        answers: { events: [], shapes: [{ example, pick: { kind: 'SkillCardPick', component: 'cards', cards, min: 2, max: 2, ordered: false, minStrength: 0 } }] },
      }),
    );

    fireEvent.click(screen.getByRole('button', { name: 'Full size' }));
    const full = within(screen.getByRole('dialog', { name: 'Discard Skill Cards' }));
    // sorted as the panel's tiles, as the hand lies
    const labels = (tiles: NodeListOf<Element>) => [...tiles].map((tile) => tile.getAttribute('aria-label'));
    expect(labels(screen.getByRole('dialog').querySelectorAll('button.full-card'))).toEqual(labels(container.querySelectorAll('.pick-widget .card-pick')));
    fireEvent.click(full.getByRole('button', { name: 'Bait 0' }));
    fireEvent.click(full.getByRole('button', { name: 'Repair 1' }));
    expect(full.getByText('2 of 2 selected')).toBeInTheDocument();
    expect(container.querySelector('.pick-widget .card-pick[aria-label="Bait 0"]')).toHaveAttribute('aria-pressed', 'true');

    fireEvent.click(full.getByRole('button', { name: 'Confirm' }));
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ pick: expect.anything() }), { ...example, cards: [card('BAIT', 0), card('REPAIR', 1)] });
    expect(screen.queryByRole('dialog', { name: 'Discard Skill Cards' })).toBeNull();
  });

  it("pick the Engine Room's two cards full size, held to the answers as in the panel", () => {
    const hand = [card('REPAIR', 1), card('BAIT', 0), card('EXECUTIVE_ORDER', 2), card('LAUNCH_SCOUT', 3)];
    const { onMove } = renderPanel(game(engineRoom(hand)));

    fireEvent.click(screen.getByRole('button', { name: 'Full size' }));
    const full = within(screen.getByRole('dialog', { name: 'Engine Room' }));
    fireEvent.click(full.getByRole('button', { name: 'Bait 0' }));
    fireEvent.click(full.getByRole('button', { name: 'Repair 1' }));
    expect(full.getByRole('button', { name: 'Launch Scout 3' })).toBeDisabled();
    // closed, the panel holds the same picks
    fireEvent.click(full.getByRole('button', { name: 'Close' }));
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(screen.getByRole('button', { name: 'Repair 1' })).toHaveAttribute('aria-pressed', 'true');

    fireEvent.click(screen.getByRole('button', { name: 'Full size' }));
    fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Activate' }));
    const listed = { kind: 'EngineRoomEvent', playerNumber: 1, discardCard1: hand[0], discardCard2: hand[1] };
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: listed }), listed);
  });

  it('leave three pairs of the Engine Room as chips, each pair once', () => {
    const { container } = renderPanel(game(engineRoom([card('REPAIR', 1), card('BAIT', 0), card('EXECUTIVE_ORDER', 2)])));

    expect(container.querySelector('.parts-widget')).toBeNull();
    expect(container.querySelectorAll('button.chip')).toHaveLength(3);
  });

  it("pick a choice's damage tokens to resolve, the returned ones left out, and choose that option", () => {
    const tokens = ['FUEL', 'FOOD', 'COMMAND', 'ARMORY'];
    const options = [];
    for (let first = 0; first < tokens.length; first++) {
      for (let second = first + 1; second < tokens.length; second++) {
        const event = { kind: 'ChooseGalacticaDamageTokensEvent', playerNumber: 1, resolved: [tokens[first], tokens[second]], returned: tokens.filter((_, at) => at !== first && at !== second) };
        options.push({ kind: 'Single', event });
      }
    }
    const { onMove, container } = renderPanel(game({ kind: 'Choose', player: 1, options, answers: [] }));

    expect(container.querySelectorAll('.parts-widget')).toHaveLength(1);
    expect(titles(container)).toEqual(['Choose damage tokens to resolve']);
    expect(container.querySelectorAll('.parts-widget .part')).toHaveLength(1);
    expect(container.querySelector('.part-name')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Food' }));
    fireEvent.click(screen.getByRole('button', { name: 'Armory' }));
    expect(count(container)).toHaveTextContent(/^2 of 2 selected$/);
    fireEvent.click(screen.getByRole('button', { name: 'Resolve' }));
    // FOOD and ARMORY are the fifth pair
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ option: 4, submits: false }), options[4].event);
  });

  it('offer none beside the cards of a part, and settle what the others leave no choice about', () => {
    const ability = (name: string, used: unknown, result: number | null) => ({ kind: 'UseRollAbilityEvent', playerNumber: 1, ability: name, card: used, result });
    const events = [
      ability('ECO_OFFICER', null, null),
      ability('HOTSHOT', card('REPAIR', 1), null),
      ability('HOTSHOT', card('BAIT', 0), null),
      ...[1, 2, 3, 4, 5, 6, 7, 8].map((result) => ability('LONGSHOT', null, result)),
    ];
    const { onMove, container } = renderPanel(game({ kind: 'Decide', player: 1, action: 'UseRollAbilityEvent', constraints: [], answers: { events, shapes: [] } }));

    const cards = screen.getByRole('group', { name: 'Card' });
    expect([...cards.querySelectorAll('.part-value')].map((tile) => tile.getAttribute('aria-label'))).toEqual(['none', 'Repair 1', 'Bait 0']);
    fireEvent.click(within(screen.getByRole('group', { name: 'Ability' })).getByRole('button', { name: /Longshot/ }));
    expect(within(cards).getByRole('button', { name: 'none' })).toHaveClass('implied');
    fireEvent.click(within(screen.getByRole('group', { name: 'Result' })).getByRole('button', { name: '5' }));
    fireEvent.click(container.querySelector('.parts-widget button.primary')!);
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: events[7] }), events[7]);
  });

  it('list every civilian ship to destroy apart, even where they read alike', () => {
    const destroy = (shipId: number) => ({ kind: 'Single', event: { kind: 'DestroyCivilianShipEvent', shipId, escortOffered: false } });
    const civilian = (id: number) => ({ id, type: 'CIVILIAN', location: 'GALACTICA_SPACE_7_8', pilot: null, damage: [], cargo: null });
    const { onMove, container } = renderPanel({
      ...game({ kind: 'Choose', player: 1, options: [destroy(48), destroy(41), destroy(45)], answers: [] }),
      galactica: { ships: [civilian(41), civilian(45), civilian(48)], reserves: [], damagedVipers: [], boardingParty: [] },
    } as unknown as GameProjection);

    const rows = [...container.querySelectorAll('.options > button.answer-row')];
    fireEvent.click(rows[2]);
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ option: 0 }), expect.objectContaining({ shipId: 48 }));
  });

  it("hold the civilian ships picked on the board pressed in Communications' picker, and pick them on the board from it", () => {
    const comms = (a: number, b: number) => ({ kind: 'CommunicationsEvent', playerNumber: 1, civilianShipId1: a, civilianShipId2: b, anywhere: false });
    const civilian = (id: number) => ({ id, type: 'CIVILIAN', location: 'GALACTICA_SPACE_7_8', pilot: null, damage: [], cargo: null });
    useSelection.getState().pick({ type: 'kind', kind: 'CommunicationsEvent' });
    useSelection.getState().pick({ type: 'ship', id: 47 });
    const { onMove, container } = renderPanel({
      ...game({
        kind: 'Choose',
        player: 1,
        options: [decision('ActionEvent'), { kind: 'Single', event: { kind: 'NoOpEvent', playerNumber: 1 } }],
        answers: [{ option: 0, answers: { events: [comms(41, 47), comms(41, 52), comms(47, 52)], shapes: [] } }],
      }),
      galactica: { ships: [civilian(41), civilian(47), civilian(52)], reserves: [], damagedVipers: [], boardingParty: [] },
    } as unknown as GameProjection);
    const pressed = () => [...container.querySelectorAll('.parts-widget .part-value')].map((chip) => chip.getAttribute('aria-pressed') === 'true');
    const send = () => container.querySelector('.parts-widget .actions .primary') as HTMLButtonElement;

    // every ship stays to pick, the one picked on the board pressed, not the pairs it leaves
    expect(pressed()).toEqual([false, true, false]);
    expect(send()).toBeDisabled();
    // a chip picks its ship on the board too, and lets go of it
    fireEvent.click(screen.getByRole('button', { name: "Civilian ship #3 in Space 7–8" }));
    expect(useSelection.getState().picked).toContainEqual({ type: 'ship', id: 52 });
    expect(pressed()).toEqual([false, true, true]);
    fireEvent.click(screen.getByRole('button', { name: "Civilian ship #2 in Space 7–8" }));
    expect(useSelection.getState().picked).not.toContainEqual({ type: 'ship', id: 47 });
    fireEvent.click(screen.getByRole('button', { name: "Civilian ship #1 in Space 7–8" }));
    expect(screen.getByText('Choose 2 ships to look at')).toBeInTheDocument();
    expect(send()).toHaveTextContent(/^Look$/);
    fireEvent.click(send());
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: comms(41, 52) }), comms(41, 52));
  });

  it("keep the pick of a single ship in the panel's picker, as a pick on the board would narrow the answers under it", () => {
    const attack = (humanFighterId: number, cylonShipId: number) => ({ kind: 'Single', event: { kind: 'AttackCylonShipEvent', humanFighterId, cylonShipId } });
    const inSpace = (id: number, type: string, location: string) => ({ id, type, location, pilot: null, damage: [], cargo: null });
    const { container } = renderPanel({
      ...game({ kind: 'Choose', player: 1, options: [attack(1, 1016), attack(1, 1017), attack(2, 1016), attack(2, 1017)], answers: [] }),
      galactica: {
        ships: [inSpace(1, 'VIPER', 'GALACTICA_SPACE_1'), inSpace(2, 'VIPER', 'GALACTICA_SPACE_2'), inSpace(1016, 'RAIDER', 'GALACTICA_SPACE_1'), inSpace(1017, 'RAIDER', 'GALACTICA_SPACE_2')],
        reserves: [],
        damagedVipers: [],
        boardingParty: [],
      },
    } as unknown as GameProjection);

    const viper = container.querySelector('.parts-widget .part-value')!;
    fireEvent.click(viper);
    expect(container.querySelector('.parts-widget .part-value')?.getAttribute('aria-pressed')).toBe('true');
    expect(useSelection.getState().picked).toEqual([]);
  });

  it("send a decision's pass", () => {
    const play = { kind: 'PlayInterruptCardEvent', playerNumber: 1, cards: [card('STRATEGIC_PLANNING', 3)], calculationsModifier: null };
    const pass = { ...play, cards: [] };
    const { onMove } = renderPanel(game({ kind: 'Decide', player: 1, action: 'PlayInterruptCardEvent', constraints: [], answers: { events: [pass, play], shapes: [] } }));

    fireEvent.click(screen.getByRole('button', { name: 'Pass' }));
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: pass }), pass);
  });

  const interrupt = (cards: { type: string; value: number }[], calculationsModifier: number | null = null) => ({
    kind: 'PlayInterruptCardEvent',
    playerNumber: 1,
    cards,
    calculationsModifier,
  });
  const interrupts = (events: unknown[]) => game({ kind: 'Decide', player: 1, action: 'PlayInterruptCardEvent', constraints: [], answers: { events, shapes: [] } });

  // "Strategic Planning" and "Best of the Best" both go before a piloted viper's attack, one after the other
  it('send an interrupt card with a click, beside the pass', () => {
    const cards = [card('STRATEGIC_PLANNING', 3), card('STRATEGIC_PLANNING', 4), card('BEST_OF_THE_BEST', 5)];
    const events = [interrupt([]), ...cards.map((played) => interrupt([played]))];
    const { onMove, container } = renderPanel(interrupts(events));

    // the pause line says it, so no title and no heading over the cards do
    expect(titles(container)).toEqual([]);
    expect(container.querySelector('.part-name')).toBeNull();
    expect(screen.queryByRole('button', { name: 'Confirm' })).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: /^Strategic Planning 4/ }));
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ event: events[2] }), events[2]);
    fireEvent.click(screen.getByRole('button', { name: /^Best of the Best/i }));
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ event: events[3] }), events[3]);
    fireEvent.click(screen.getByRole('button', { name: 'Pass' }));
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ event: events[0] }), events[0]);
  });

  const using = (event: ReturnType<typeof interrupt>, ability: string | null, result: number | null = null) => ({ ...event, ability, discard: null, result });

  it('list the interrupt cards and the ability apart where one answer takes either', () => {
    const calculations = card('CALCULATIONS', 5);
    const events = [
      using(interrupt([]), null),
      using(interrupt([]), 'ECO_OFFICER'),
      using(interrupt([calculations], 1), null),
      using(interrupt([calculations], -1), null),
    ];
    const { onMove, container } = renderPanel(interrupts(events));

    // both lie open, each a click, under the line that asks for either
    expect(container.querySelector('.group-row')).toBeNull();
    expect(container.querySelector('.parts-widget')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Use an ability on the roll: ECO Officer' }));
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ event: events[1] }), events[1]);
    fireEvent.click(screen.getByRole('button', { name: /^Calculations 5.*\+1/ }));
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ event: events[2] }), events[2]);
    fireEvent.click(screen.getByRole('button', { name: 'Pass' }));
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ event: events[0] }), events[0]);
  });

  const longshots = (event: ReturnType<typeof interrupt>) => [1, 2, 3, 4, 5, 6, 7, 8].map((result) => using(event, 'LONGSHOT', result));

  it('pick the result of an ability beside the cards', () => {
    const plannings = [card('STRATEGIC_PLANNING', 3), card('STRATEGIC_PLANNING', 4)].map((planning) => using(interrupt([planning]), null));
    const results = longshots(interrupt([]));
    const { onMove, container } = renderPanel(interrupts([using(interrupt([]), null), ...plannings, ...results]));

    expect(titles(container)).toEqual(['Use an ability on the roll']);
    // each as without the other, which has no part among its answers
    expect(screen.queryByRole('group', { name: 'Ability' })).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: /Longshot.*7/ }));
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ event: results[6] }), results[6]);
  });

  // an attacked viper takes both, one at a time
  it('send "Evasive Maneuvers" or "Calculations" with a click', () => {
    const calculations = card('CALCULATIONS', 1);
    const evasive = card('EVASIVE_MANOEUVRES', 1);
    const events = [interrupt([]), interrupt([calculations], -1), interrupt([calculations], 1), interrupt([evasive])];
    const { onMove, container } = renderPanel(interrupts(events));

    expect(container.querySelector('.parts-widget')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: /^Evasive/ }));
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ event: events[3] }), events[3]);
    fireEvent.click(screen.getByRole('button', { name: /^Calculations.*\+1/ }));
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ event: events[2] }), events[2]);
  });

  // more ways than cards, so the card and its +1 or -1 are picked apart: "Evasive Maneuvers" names neither
  it('send "Evasive Maneuvers" without a change of the roll, and one of two "Calculations" with its own', () => {
    const [weaker, stronger] = [card('CALCULATIONS', 1), card('CALCULATIONS', 2)];
    const evasive = card('EVASIVE_MANOEUVRES', 1);
    const events = [interrupt([]), ...[weaker, stronger].flatMap((calculations) => [interrupt([calculations], -1), interrupt([calculations], 1)]), interrupt([evasive])];
    const { onMove, container } = renderPanel(interrupts(events));
    const send = container.querySelector('.parts-widget button.primary')!;

    expect(send).toBeDisabled();
    fireEvent.click(screen.getByRole('button', { name: /^Evasive/ }));
    expect(count(container)).toHaveTextContent(/^1 of 1 selected$/);
    expect(count(container)).toHaveClass('count-ok');
    expect(screen.getByRole('button', { name: /^Calculations 1/ })).toBeDisabled();
    // the Pass is off until the card is let go
    expect(screen.getByRole('button', { name: 'Pass' })).toBeDisabled();
    fireEvent.click(send);
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ event: events[5] }), events[5]);
    fireEvent.click(screen.getByRole('button', { name: 'Clear' }));
    expect(screen.getByRole('button', { name: 'Pass' })).toBeEnabled();
    fireEvent.click(screen.getByRole('button', { name: /^Calculations 2/ }));
    expect(send).toBeDisabled();
    const change = within(screen.getByRole('group', { name: 'Calculations' }));
    expect(change.getAllByRole('button').map((button) => button.textContent)).toEqual(['−1 to the roll', '+1 to the roll', 'not played']);
    fireEvent.click(change.getByRole('button', { name: '+1 to the roll' }));
    fireEvent.click(send);
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ event: events[4] }), events[4]);
  });

  it('word a change with its sign and what it changes', () => {
    const calculations = card('CALCULATIONS', 1);
    renderPanel(interrupts([interrupt([]), interrupt([calculations], -1), interrupt([calculations], 1)]));
    expect(screen.getByRole('button', { name: 'Calculations 1 · +1 to the roll' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Calculations 1 · −1 to the roll' })).toBeInTheDocument();
    cleanup();

    const friends = (adjustment: number) => ({ kind: 'FriendsInLowPlacesEvent', playerNumber: 1, adjustment });
    renderPanel(game({ kind: 'Decide', player: 1, action: 'FriendsInLowPlacesEvent', constraints: [], answers: { events: [friends(2), friends(-2)], shapes: [] } }));
    expect(screen.getByRole('button', { name: '+2 to the difficulty' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: '−2 to the difficulty' })).toBeInTheDocument();
    cleanup();

    const arbitrator = (adjustment: number) => ({ kind: 'Single', event: { kind: 'UseArbitratorEvent', playerNumber: 1, adjustment } });
    renderPanel(game({ kind: 'Choose', player: 1, options: [arbitrator(3), arbitrator(-3)], answers: [] }));
    expect(screen.getByRole('button', { name: 'Use Assign Arbitrator to change the difficulty by +3' })).toBeInTheDocument();
  });

  // two "Calculations" revealed in a window may change the roll each its own way
  it('name the change of the "Calculations" a tiebreak keeps', () => {
    const kept = (playerNumber: number, calculationsModifier: number) => ({
      kind: 'Single',
      event: { kind: 'TiebreakInterruptCardsEvent', keptCards: [{ playerNumber, card: card('CALCULATIONS', 1), calculationsModifier }] },
    });
    renderPanel(game({ kind: 'Choose', player: 1, options: [kept(1, 1), kept(2, -1)], answers: [] }));
    expect(screen.getByRole('button', { name: "Keep William Adama's Calculations 1 (+1 to the roll)" })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: "Keep Laura Roslin's Calculations 1 (−1 to the roll)" })).toBeInTheDocument();
  });

  // two "Strategic Planning" revealed in a window: the current player keeps one (rule 13.3)
  it('word the interrupt card a tiebreak keeps as an order', () => {
    const kept = (playerNumber: number, value: number) => ({
      kind: 'TiebreakInterruptCardsEvent',
      keptCards: [{ playerNumber, card: card('STRATEGIC_PLANNING', value), calculationsModifier: null }],
    });
    renderPanel(game({ kind: 'Choose', player: 1, options: [kept(1, 3), kept(2, 4)].map((event) => ({ kind: 'Single', event })), answers: [] }));

    expect(screen.getAllByRole('button').map((button) => button.getAttribute('aria-label'))).toEqual([
      "Keep William Adama's Strategic Planning 3",
      "Keep Laura Roslin's Strategic Planning 4",
    ]);
  });

  // two "Guts and Initiative" revealed before a skill check: the current player keeps one (rule 10.3)
  it('word the card a tiebreak before a skill check keeps as an order', () => {
    const kept = (playerNumber: number, value: number) => ({
      kind: 'TiebreakCardsBeforeSkillCheckEvent',
      keptCards: [{ playerNumber, skillCard: card('GUTS_AND_INITIATIVE', value) }],
    });
    renderPanel(game({ kind: 'Decide', player: 1, action: 'TiebreakCardsBeforeSkillCheckEvent', constraints: [], answers: { events: [kept(1, 2), kept(2, 4)], shapes: [] } }));

    expect(screen.getByRole('button', { name: "Keep William Adama's Guts and Initiative 2" })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: "Keep Laura Roslin's Guts and Initiative 4" })).toBeInTheDocument();
  });

  it('never take an action that names nothing for a pass, e.g. "Repair" of the location', () => {
    const repair = (viperIds: number[]) => ({ kind: 'RepairEvent', playerNumber: 1, card: card('REPAIR', 1), viperIds });
    const negotiation = { kind: 'NegotiationEvent', playerNumber: 1, card: card('NEGOTIATION', 5) };
    const { onMove, container } = renderPanel(
      game({
        kind: 'Choose',
        player: 1,
        options: [decision('ActionEvent'), { kind: 'Single', event: { kind: 'NoOpEvent', playerNumber: 1 } }],
        answers: [{ option: 0, answers: { events: [negotiation, repair([])], shapes: [] } }],
      }),
    );

    fireEvent.click(screen.getByRole('button', { name: 'Take an action' }));
    expect(container.querySelectorAll('button.answer-row.pass')).toHaveLength(1);
    fireEvent.click(screen.getByRole('button', { name: 'Repair' }));
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ option: 0, event: repair([]) }), repair([]));
  });

  it('show a group among other answers as a row that opens it, its answers on the next step', () => {
    const nuke = (area: string) => ({ kind: 'LaunchNukeEvent', playerNumber: 1, area });
    const order = { kind: 'ExecutiveOrderEvent', playerNumber: 1, card: card('EXECUTIVE_ORDER', 2), targetPlayerNumber: 2 };
    const events = [nuke('GALACTICA_SPACE_1'), nuke('GALACTICA_SPACE_2'), order];
    renderPanel(game({ kind: 'Decide', player: 1, action: 'ActionEvent', constraints: [], answers: { events, shapes: [] } }));

    // no targets yet: the nukes are one row, with what every one shows and the step still to come
    expect(screen.queryByRole('button', { name: /Space 1/ })).toBeNull();
    const row = screen.getByRole('button', { name: 'Launch a nuke' });

    // its kind is picked, so the board lights the targets too
    fireEvent.click(row);
    expect(useSelection.getState().picked).toEqual([{ type: 'kind', kind: 'LaunchNukeEvent' }]);
    expect(screen.queryByRole('button', { name: /Executive Order/ })).toBeNull();
    expect(screen.getByRole('button', { name: /Space 1/ })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Back to the answers' }));
    expect(screen.getByRole('button', { name: 'Launch a nuke' })).toBeInTheDocument();
  });

  it('show only what the picks on the board left, with a way back', () => {
    const move = (destination: string) => ({ kind: 'MoveEvent', playerNumber: 1, destination, discardCard: null });
    renderPanel(game({ kind: 'Decide', player: 1, action: 'MoveEvent', constraints: [], answers: { events: [move('ARMORY'), move('ADMIRALS_QUARTERS')], shapes: [] } }));

    expect(screen.getAllByRole('button', { name: /Armory|Admiral/ })).toHaveLength(2);
    // the board picked a location
    act(() => useSelection.getState().pick({ type: 'location', location: 'ARMORY' }));
    expect(screen.getAllByRole('button', { name: /Armory|Admiral/ })).toHaveLength(1);
    // one button, whatever is picked: no count of the answers left, no step back or clear
    expect([...document.querySelectorAll('.selection-bar > *')].map((part) => part.textContent)).toEqual(['Back to the answers']);
    fireEvent.click(screen.getByRole('button', { name: 'Back to the answers' }));
    expect(screen.getAllByRole('button', { name: /Armory|Admiral/ })).toHaveLength(2);
  });
});

describe('a card of the hand to pick', () => {
  const tiles = (container: HTMLElement) => [...container.querySelectorAll('.hand-cards button.hand-card')] as HTMLElement[];
  // Ellen Tigh's hand, with a card twice
  const hand = [card('LAUNCH_SCOUT', 1), card('CONSOLIDATE_POWER', 2), card('EXECUTIVE_ORDER', 1), card('CONSOLIDATE_POWER', 2)];
  const holding = (input: unknown, extra: Partial<GameProjection> = {}): GameProjection =>
    ({
      ...game(input),
      players: [{ ...players[0], skillCards: { count: hand.length, cards: hand } }, players[1], { number: 3, character: 'GAIUS_BALTAR', location: 'COMMAND' }],
      ...extra,
    }) as unknown as GameProjection;
  const give = (target: number, given: unknown) => ({ kind: 'PoliticallyAdroitEvent', playerNumber: 1, targetPlayerNumber: target, card: given });
  // the engine lists each card once
  const distinctCards = [card('LAUNCH_SCOUT', 1), card('CONSOLIDATE_POWER', 2), card('EXECUTIVE_ORDER', 1)];
  const adroit = (events: unknown[]) => ({
    kind: 'Choose',
    player: 1,
    options: [decision('PoliticallyAdroitEvent'), { kind: 'Single', event: { kind: 'NoOpEvent', playerNumber: 1 } }],
    answers: [{ option: 0, answers: { events, shapes: [] } }],
  });

  it('lies as the hand: a tile per card, each copy its own, picked and then sent', () => {
    const { onMove, container } = renderPanel(holding(adroit(distinctCards.map((given) => give(2, given)))));

    fireEvent.click(container.querySelector('button.section-head')!);
    expect(container.querySelector('.answer-section .chips')).toBeNull();
    expect(tiles(container)).toHaveLength(4);
    const send = screen.getByRole('button', { name: 'Confirm' });
    expect(send).toBeDisabled();

    // either copy gives the card
    const consolidate = give(2, card('CONSOLIDATE_POWER', 2));
    fireEvent.click(tiles(container)[0]);
    fireEvent.click(tiles(container)[1]);
    expect(tiles(container).map((tile) => tile.getAttribute('aria-pressed'))).toEqual(['false', 'true', 'false', 'false']);
    expect(onMove).not.toHaveBeenCalled();
    fireEvent.click(send);
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ option: 0, submits: true, event: consolidate }), consolidate);
  });

  it('names the one player it goes to, by his portrait, before it is opened', () => {
    const { container } = renderPanel(holding(adroit(distinctCards.map((given) => give(2, given)))));

    const head = screen.getByRole('button', { name: 'Give a Skill Card to Laura Roslin' });
    expect(head).toBe(container.querySelector('button.section-head'));
    expect(head.querySelector('.section-target img')).toHaveAttribute('alt', 'Laura Roslin');
  });

  it('disables the Pass beside it while a card is picked', () => {
    const { onMove, container } = renderPanel(holding(adroit(distinctCards.map((given) => give(2, given)))));
    const pass = () => screen.getByRole('button', { name: /Pass/ });

    expect(pass()).toBeEnabled();
    fireEvent.click(container.querySelector('button.section-head')!);
    fireEvent.click(tiles(container)[0]);
    expect(pass()).toBeDisabled();
    fireEvent.click(tiles(container)[0]);
    expect(pass()).toBeEnabled();
    fireEvent.click(tiles(container)[0]);
    fireEvent.click(screen.getByRole('button', { name: 'Clear' }));
    expect(pass()).toBeEnabled();
    // closed with a card picked, the section takes its pick with it
    fireEvent.click(tiles(container)[0]);
    fireEvent.click(container.querySelector('button.section-head')!);
    expect(pass()).toBeEnabled();
    fireEvent.click(pass());
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ option: 1 }), { kind: 'NoOpEvent', playerNumber: 1 });
  });

  it('of an interrupt is picked under the pause line alone, beside the Pass', () => {
    const interrupt = (cards: unknown[]) => ({ kind: 'PlayInterruptCardEvent', playerNumber: 1, cards, calculationsModifier: null });
    const play = interrupt([card('CONSOLIDATE_POWER', 2)]);
    const { onMove, container } = renderPanel(
      holding({ kind: 'Decide', player: 1, action: 'PlayInterruptCardEvent', constraints: [], answers: { events: [interrupt([]), play, interrupt([card('EXECUTIVE_ORDER', 1)])], shapes: [] } }),
    );

    expect(titles(container)).toEqual([]);
    expect(tiles(container)).toHaveLength(3);
    fireEvent.click(tiles(container)[0]);
    expect(screen.getByRole('button', { name: 'Pass' })).toBeDisabled();
    fireEvent.click(screen.getByRole('button', { name: 'Confirm' }));
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: play }), play);
  });

  it('opens full size, where a click on a copy picks the card too', () => {
    const { onMove, container } = renderPanel(holding(adroit(distinctCards.map((given) => give(2, given)))));

    fireEvent.click(container.querySelector('button.section-head')!);
    fireEvent.click(screen.getByRole('button', { name: 'Full size' }));
    const dialog = screen.getByRole('dialog', { name: 'Give a Skill Card' });
    const full = [...dialog.querySelectorAll('button.full-card')] as HTMLElement[];
    expect(full.map((tile) => tile.getAttribute('aria-label'))).toEqual(tiles(container).map((tile) => tile.getAttribute('aria-label')));

    fireEvent.click(full[1]);
    expect(full[1]).toHaveAttribute('aria-pressed', 'true');
    expect(tiles(container)[1]).toHaveAttribute('aria-pressed', 'true');
    expect(onMove).not.toHaveBeenCalled();
    fireEvent.click(within(dialog).getByRole('button', { name: 'Confirm' }));
    const consolidate = give(2, card('CONSOLIDATE_POWER', 2));
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ event: consolidate }), consolidate);
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('shows each copy among the values of a part, when a target is picked too', () => {
    const events = [2, 3].flatMap((target) => distinctCards.map((given) => give(target, given)));
    const { onMove, container } = renderPanel(holding(adroit(events)));

    fireEvent.click(container.querySelector('button.section-head')!);
    const cards = () => [...container.querySelectorAll('.parts-widget [aria-label="Card"] button.part-value')] as HTMLElement[];
    expect(cards().map((tile) => tile.getAttribute('aria-label'))).toEqual(['Consolidate Power 2', 'Consolidate Power 2', 'Executive Order 1', 'Launch Scout 1']);

    // a copy is pressed alone, and picks the card
    fireEvent.click(cards()[1]);
    expect(cards().map((tile) => tile.getAttribute('aria-pressed'))).toEqual(['false', 'true', 'false', 'false']);
    fireEvent.click(screen.getByRole('button', { name: 'Gaius Baltar' }));
    fireEvent.click(container.querySelector('.parts-widget .actions button.primary')!);
    const given = give(3, card('CONSOLIDATE_POWER', 2));
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ event: given }), given);
  });
});

describe('the characters to choose', () => {
  const select = (selectedCharacter: string) => ({ kind: 'SelectCharacterEvent', playerNumber: 1, selectedCharacter });
  const characters = ['LAURA_ROSLIN', 'KARA_STARBUCK_THRACE', 'CHIEF_GALEN_TYROL', 'WILLIAM_ADAMA'].map(select);
  const choosing = game({ kind: 'Decide', player: 1, action: 'SelectCharacterEvent', constraints: [], answers: { events: characters, shapes: [] } });

  it('lie by pool, one picked and then sent', () => {
    const { onMove, container } = renderPanel(choosing);

    // the pause line asks it
    expect(titles(container)).toEqual([]);
    const send = screen.getByRole('button', { name: 'Confirm' });
    expect(send).toBeDisabled();
    fireEvent.click(screen.getByRole('button', { name: 'Laura Roslin' }));
    fireEvent.click(screen.getByRole('button', { name: 'William Adama' }));
    expect(screen.getByRole('button', { name: 'Laura Roslin' })).toHaveAttribute('aria-pressed', 'false');
    expect(onMove).not.toHaveBeenCalled();
    fireEvent.click(send);
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: characters[3] }), characters[3]);
  });

  it('lie by pool as well to ban one before', () => {
    const bans = ['LAURA_ROSLIN', 'CAVIL'].map((character) => ({ kind: 'BanCharacterEvent', playerNumber: 1, character }));
    const { onMove } = renderPanel(game({ kind: 'Decide', player: 1, action: 'BanCharacterEvent', constraints: [], answers: { events: bans, shapes: [] } }));

    expect(screen.getAllByRole('group').map((group) => group.getAttribute('aria-label'))).toEqual(expect.arrayContaining(['Political Leader', 'Cylon Leader']));
    fireEvent.click(screen.getByRole('button', { name: 'Cavil' }));
    fireEvent.click(screen.getByRole('button', { name: 'Ban' }));
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: bans[1] }), bans[1]);
  });

  it('are led by an answer that picks one of them at random', () => {
    const random = vi.spyOn(Math, 'random').mockReturnValue(0.6);
    try {
      const { onMove, container } = renderPanel(choosing);

      expect(screen.getAllByRole('group').map((group) => group.getAttribute('aria-label'))).toEqual(
        expect.arrayContaining(['Military Leader', 'Political Leader', 'Pilot', 'Support']),
      );
      const randomPick = screen.getByRole('button', { name: 'Random character' });
      // first, before every pool, by a die's face
      expect(container.querySelector('.answer-group button, .answer-group .pool')).toBe(randomPick);
      expect([...randomPick.querySelectorAll('img')].map((img) => img.getAttribute('alt'))).toEqual(['Die: 8']);
      fireEvent.click(randomPick);
      expect(screen.getByRole('button', { name: /Tyrol/ })).toHaveAttribute('aria-pressed', 'true');
      fireEvent.click(screen.getByRole('button', { name: 'Confirm' }));
      // the third of the answers as the engine listed them, not as the pools lie
      expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: characters[2] }), characters[2]);
    } finally {
      random.mockRestore();
    }
  });
});

describe('cards to put back on a deck', () => {
  const [food, reunite, terrorists] = ['FOOD_SHORTAGE', 'REUNITE_THE_FLEET', 'TERRORIST_INVESTIGATIONS'];
  // "Gas Cloud": every placement of the cards
  const gasCloud = (cards: string[]) => game({ kind: 'Choose', player: 1, options: placements(cards), answers: [] });
  const tile = (name: string) => screen.getByRole('button', { name: new RegExp(`^${name}:`) });
  const states = (container: HTMLElement) => [...container.querySelectorAll('.place-card')].map((card) => card.getAttribute('aria-label'));

  it("lie as tiles that a click puts on top, the next at the bottom and the next back, numbered from the top down", () => {
    const { container } = renderPanel(gasCloud([food, reunite, terrorists]));
    const send = screen.getByRole('button', { name: 'Confirm' });

    expect(count(container)).toHaveTextContent(/^0 of 3 returned$/);
    expect(states(container)).toEqual(['Food Shortage: Undecided', 'Reunite the Fleet: Undecided', 'Terrorist Investigations: Undecided']);
    expect(send).toBeDisabled();
    fireEvent.click(tile('Food Shortage'));
    fireEvent.click(tile('Terrorist Investigations'));
    expect(states(container)).toEqual(['Food Shortage: Top 1', 'Reunite the Fleet: Undecided', 'Terrorist Investigations: Top 2']);
    fireEvent.click(tile('Terrorist Investigations'));
    fireEvent.click(tile('Reunite the Fleet'));
    expect(states(container)).toEqual(['Food Shortage: Top 1', 'Reunite the Fleet: Top 2', 'Terrorist Investigations: Bottom 1']);
    expect(count(container)).toHaveTextContent(/^3 of 3 returned$/);
    expect(count(container)).toHaveClass('count-ok');
    expect(container.querySelector('.place-deck')?.textContent).toBe('Result: Food Shortage, Reunite the Fleet, …, Terrorist Investigations');
    // the next goes under the bottom's, and the next takes it back; the ones under it move up
    fireEvent.click(tile('Food Shortage'));
    expect(states(container)).toEqual(['Food Shortage: Bottom 2', 'Reunite the Fleet: Top 1', 'Terrorist Investigations: Bottom 1']);
    fireEvent.click(tile('Food Shortage'));
    expect(states(container)).toEqual(['Food Shortage: Undecided', 'Reunite the Fleet: Top 1', 'Terrorist Investigations: Bottom 1']);
    expect(send).toBeDisabled();
  });

  it("say a card's place above it for the top and below it for the bottom, undecided on both sides", () => {
    const { container } = renderPanel(gasCloud([food, reunite]));
    const sides = () => [...container.querySelectorAll('.place-card')].map((card) => [...card.querySelectorAll('.place-slot')].map((slot) => slot.textContent));

    expect(sides()).toEqual([['Undecided', 'Undecided'], ['Undecided', 'Undecided']]);
    fireEvent.click(tile('Food Shortage'));
    fireEvent.click(tile('Reunite the Fleet'));
    fireEvent.click(tile('Reunite the Fleet'));
    expect(sides()).toEqual([['Top 1', ''], ['', 'Bottom 1']]);
  });

  it('go as the one option that places them so', () => {
    const { onMove } = renderPanel(gasCloud([food, reunite, terrorists]));

    fireEvent.click(tile('Reunite the Fleet'));
    fireEvent.click(tile('Food Shortage'));
    fireEvent.click(tile('Terrorist Investigations'));
    fireEvent.click(tile('Terrorist Investigations'));
    fireEvent.click(screen.getByRole('button', { name: 'Confirm' }));

    // Reunite the Fleet, then Food Shortage on top; Terrorist Investigations at the bottom
    const event = placeEvent([reunite, food], [terrorists]);
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ submits: false, event }), event);
  });

  it('of one go on top or at the bottom, unnumbered', () => {
    const { onMove, container } = renderPanel(gasCloud([food]));

    fireEvent.click(tile('Food Shortage'));
    fireEvent.click(tile('Food Shortage'));
    expect(states(container)).toEqual(['Food Shortage: Bottom']);
    fireEvent.click(screen.getByRole('button', { name: 'Confirm' }));

    const event = placeEvent([], [food]);
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event }), event);
  });

  it('place full size, the panel holding the same, and go from there', () => {
    const { onMove, container } = renderPanel(gasCloud([food, reunite]));

    fireEvent.click(screen.getByRole('button', { name: 'Full size' }));
    const full = within(screen.getByRole('dialog', { name: 'Put the cards back to the Crisis deck' }));
    fireEvent.click(full.getByRole('button', { name: 'Reunite the Fleet' }));
    fireEvent.click(full.getByRole('button', { name: 'Food Shortage' }));
    fireEvent.click(full.getByRole('button', { name: 'Food Shortage' }));
    expect(states(container)).toEqual(['Food Shortage: Bottom 1', 'Reunite the Fleet: Top 1']);
    fireEvent.click(full.getByRole('button', { name: 'Confirm' }));

    const event = placeEvent([reunite], [food]);
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event }), event);
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  const ordered = (kind: string, component: string, pick: string, cards: string[], count = cards.length, inOrder = true) =>
    game({
      kind: 'Decide',
      player: 1,
      action: kind,
      constraints: [],
      answers: { events: [], shapes: [{ example: { kind, playerNumber: 1, [component]: cards }, pick: { kind: pick, component, cards, min: count, max: count, ordered: inOrder } }] },
    });

  it('of an unordered pick show full size too', () => {
    const { container } = renderPanel(ordered('ReorderTopCrisisCardsEvent', 'order', 'CrisisCardPick', [food, reunite], 2, false));

    fireEvent.click(screen.getByRole('button', { name: 'Full size' }));
    fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Reunite the Fleet' }));
    expect(container.querySelector('.pick-widget .card-pick[aria-label="Reunite the Fleet"]')).toHaveAttribute('aria-pressed', 'true');
  });

  it('of an ordered pick go only where its list goes, and send the list from the top down', () => {
    const { onMove, container } = renderPanel(ordered('ReorderTopCrisisCardsEvent', 'order', 'CrisisCardPick', [food, reunite, terrorists]));

    expect(titles(container)).toEqual([]);
    fireEvent.click(tile('Terrorist Investigations'));
    fireEvent.click(tile('Food Shortage'));
    // on top only: the next click takes it back
    fireEvent.click(tile('Food Shortage'));
    fireEvent.click(tile('Reunite the Fleet'));
    fireEvent.click(tile('Food Shortage'));
    expect(states(container)).toEqual(['Food Shortage: Top 3', 'Reunite the Fleet: Top 2', 'Terrorist Investigations: Top 1']);
    fireEvent.click(screen.getByRole('button', { name: 'Confirm' }));

    const order = { kind: 'ReorderTopCrisisCardsEvent', playerNumber: 1, order: [terrorists, reunite, food] };
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ option: null }), order);
  });

  it('of a pick of some of them leave the rest where they are, closed once it has as many as it takes', () => {
    const hand = ['FOOD_RATIONING', 'RESIGNATION', 'ARREST_ORDER'];
    const { onMove, container } = renderPanel(ordered('SetTheAgendaChoiceEvent', 'cards', 'QuorumCardPick', hand, 2));

    expect(titles(container)).toEqual([]);
    expect(container.querySelector('.constraint')).toBeNull();
    fireEvent.click(tile('Arrest Order'));
    expect(count(container)).toHaveTextContent(/^1 of 2 returned$/);
    fireEvent.click(tile('Food Rationing'));
    expect(states(container)).toEqual(['Food Rationing: Bottom 2', 'Resignation: Not placed', 'Arrest Order: Bottom 1']);
    expect(tile('Resignation')).toBeDisabled();
    expect(container.querySelector('.place-deck')?.textContent).toBe('Result: …, Arrest Order, Food Rationing');
    fireEvent.click(screen.getByRole('button', { name: 'Confirm' }));

    const agenda = { kind: 'SetTheAgendaChoiceEvent', playerNumber: 1, cards: ['ARREST_ORDER', 'FOOD_RATIONING'] };
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ option: null }), agenda);
  });
});

describe('answers that each name a card', () => {
  const caprica = (play: string, bottom: string) => ({ kind: 'ResolveCapricaCrisisCardEvent', playerNumber: 1, crisisCardToPlay: play, crisisCardToPutAtBottom: bottom });

  it('show them full size, where one is picked and sent too', () => {
    const answers = [caprica('FOOD_SHORTAGE', 'DETENTE'), caprica('DETENTE', 'FOOD_SHORTAGE')];
    const { onMove } = renderPanel(game({ kind: 'Decide', player: 1, action: 'ResolveCapricaCrisisCardEvent', constraints: [], answers: { events: answers, shapes: [] } }));

    fireEvent.click(screen.getByRole('button', { name: 'Full size' }));
    fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Détente' }));
    expect(onMove).not.toHaveBeenCalled();
    fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Resolve' }));

    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: answers[1] }), answers[1]);
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('show the options of a choice full size', () => {
    const destination = (chosen: string, others: string[]) => ({ kind: 'Single', event: { kind: 'ChooseDestinationEvent', playerNumber: 1, chosen, others } });
    const { onMove } = renderPanel(game({ kind: 'Choose', player: 1, options: [destination('ICY_MOON', ['DEEP_SPACE']), destination('DEEP_SPACE', ['ICY_MOON'])], answers: [] }));

    fireEvent.click(screen.getByRole('button', { name: 'Full size' }));
    fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Deep Space' }));
    fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Confirm' }));

    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ option: 1 }), expect.objectContaining({ chosen: 'DEEP_SPACE' }));
  });

  const visions = (play: string, bottom: string) => ({ kind: 'Single', event: { kind: 'ReligiousVisionsEvent', playerNumber: 1, crisisCardToPlay: play, crisisCardToPutAtBottom: bottom } });

  it('lie as those cards, under what is done with the one picked, which its button sends', () => {
    const { onMove, container } = renderPanel(game({ kind: 'Choose', player: 1, options: [visions('FOOD_SHORTAGE', 'DETENTE'), visions('DETENTE', 'FOOD_SHORTAGE')], answers: [] }));

    expect(container.querySelector('.options > button.option')).toBeNull();
    expect(container.querySelector('.card-choice')?.textContent).toMatch(/^Choose the Crisis Card to resolve/);
    expect(screen.queryByText(/The other goes/)).toBeNull();
    expect(screen.getByRole('button', { name: 'Resolve' })).toBeDisabled();
    expect([...container.querySelectorAll('.choice-card')].map((tile) => tile.getAttribute('aria-label'))).toEqual(['Food Shortage', 'Détente']);
    fireEvent.click(screen.getByRole('button', { name: 'Food Shortage' }));
    fireEvent.click(screen.getByRole('button', { name: 'Détente' }));
    expect(screen.getByRole('button', { name: 'Food Shortage' })).toHaveAttribute('aria-pressed', 'false');
    fireEvent.click(screen.getByRole('button', { name: 'Resolve' }));

    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ option: 1 }), expect.objectContaining({ crisisCardToPlay: 'DETENTE' }));
  });

  it('say the same full size', () => {
    renderPanel(game({ kind: 'Choose', player: 1, options: [visions('FOOD_SHORTAGE', 'DETENTE'), visions('DETENTE', 'FOOD_SHORTAGE')], answers: [] }));

    fireEvent.click(screen.getByRole('button', { name: 'Full size' }));
    const full = within(screen.getByRole('dialog', { name: 'Choose the Crisis Card to resolve' }));
    expect(full.getAllByRole('button', { name: /Food Shortage|Détente/ })).toHaveLength(2);
  });

  it('show the cards the options lie as only once', () => {
    const destination = (chosen: string, others: string[]) => ({ kind: 'Single', event: { kind: 'ChooseDestinationEvent', playerNumber: 1, chosen, others } });
    const options = [destination('ICY_MOON', ['DEEP_SPACE', 'BARREN_PLANET']), destination('DEEP_SPACE', ['ICY_MOON', 'BARREN_PLANET']), destination('BARREN_PLANET', ['ICY_MOON', 'DEEP_SPACE'])];
    const projection = game({ kind: 'Choose', player: 1, options, answers: [] });
    const { container } = renderPanel(projection);

    expect(container.querySelectorAll('.choice-card')).toHaveLength(3);
    expect(choiceCardKeys(projection.input, tableContext(projection, false, 1)).size).toBe(3);
  });

  it('show the cards drawn that can not be picked after them, with the reason', () => {
    const drawn = ['CONTROVERSIAL_SPEECH', 'WEAPONS_ARMED', 'SET_THE_AGENDA', 'BLACKMAIL'];
    const abuse = (chosen: string) => ({ kind: 'Single', event: { kind: 'AbusePowerChoiceEvent', playerNumber: 1, chosen, others: drawn.filter((card) => card !== chosen) } });
    const projection = game({ kind: 'Choose', player: 1, options: [abuse(drawn[0]), abuse(drawn[1])], answers: [] });
    const { container } = renderPanel(projection);

    expect(container.querySelector('.card-choice')?.textContent).toMatch(/^Choose the Mutiny Card to play/);
    expect([...container.querySelectorAll('button.choice-card')].map((tile) => tile.getAttribute('aria-label'))).toEqual(['Controversial Speech', 'Weapons Armed']);
    expect(screen.getByRole('button', { name: 'Weapons Armed' })).toHaveAttribute('title', 'Pick Weapons Armed to play, with Controversial Speech, Set the Agenda and Blackmail put at the bottom');
    expect([...container.querySelectorAll('.card-left')].map((tile) => tile.textContent)).toEqual(["Set the Agendacan't be played now", "Blackmailcan't be played now"]);
    expect(choiceCardKeys(projection.input, tableContext(projection, false, 1)).size).toBe(4);

    fireEvent.click(screen.getByRole('button', { name: 'Full size' }));
    const full = within(screen.getByRole('dialog', { name: 'Choose the Mutiny Card to play' }));
    expect(full.getByRole('button', { name: 'Weapons Armed' })).toBeEnabled();
    expect(full.getByRole('button', { name: 'Blackmail' })).toBeDisabled();
  });

  describe('of the Quorum Cards Aaron Doral looks at', () => {
    const [speech, probation, food] = ['INSPIRATIONAL_SPEECH', 'PROBATION', 'FOOD_RATIONING'];
    const take = (chosen: string, bottom: string[]) => ({ kind: 'Single', event: { kind: 'TakeQuorumCardEvent', playerNumber: 1, card: chosen, bottom } });
    const asked = (options: unknown[]) => game({ kind: 'Choose', player: 1, options, answers: [] });
    const keys = (projection: GameProjection) => choiceCardKeys(projection.input, tableContext(projection, false, 1)).size;

    it('show each once, whatever the order of the others', () => {
      const orders = (chosen: string, a: string, b: string) => [take(chosen, [a, b]), take(chosen, [b, a])];
      const projection = asked([...orders(speech, probation, food), ...orders(probation, speech, food), ...orders(food, speech, probation)]);
      const { container, onMove } = renderPanel(projection);

      expect(container.querySelectorAll('button.choice-card')).toHaveLength(3);
      expect(container.querySelector('.card-left')).toBeNull();
      expect(keys(projection)).toBe(3);
      fireEvent.click(screen.getByRole('button', { name: 'Inspirational Speech' }));
      fireEvent.click(screen.getByRole('button', { name: 'Confirm' }));
      expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ option: 0 }), expect.objectContaining({ card: speech }));
    });
  });

  it('that differ in more than cards stay rows', () => {
    const order = (value: number, target: number) => ({ kind: 'ExecutiveOrderEvent', playerNumber: 1, card: card('EXECUTIVE_ORDER', value), targetPlayerNumber: target });
    const { container } = renderPanel(game({ kind: 'Decide', player: 1, action: 'ExecutiveOrderEvent', constraints: [], answers: { events: [order(1, 2), order(2, 1)], shapes: [] } }));

    expect(container.querySelector('.choice-card')).toBeNull();
    expect(container.querySelectorAll('.chips > button.chip')).toHaveLength(2);
  });
});

describe("a skill check's plays of cards", () => {
  const cards = [card('LAUNCH_SCOUT', 3), card('EXECUTIVE_ORDER', 2)];
  const asked = (action: string) => {
    const play = (skillCards: unknown[]) => ({ kind: action, playerNumber: 1, skillCards });
    return game({
      kind: 'Decide',
      player: 1,
      action,
      constraints: [],
      answers: { events: [play([])], shapes: [{ example: play([cards[0]]), pick: { kind: 'SkillCardPick', component: 'skillCards', cards, min: 1, max: 2, ordered: false, minStrength: 0 } }] },
    });
  };

  it.each([
    ['PlayCardsBeforeSkillCheckEvent', 'before'],
    ['PlayCardsIntoSkillCheckEvent', 'into'],
  ])('%s shows "%s" bold in its color full size, where no pause line says it', (action, word) => {
    const { container } = renderPanel(asked(action));

    expect(titles(container)).toEqual([]);
    fireEvent.click(screen.getByRole('button', { name: 'Full size' }));
    const name = screen.getByRole('heading', { name: `Play cards ${word} the skill check` });
    expect(name.querySelector(`strong.check-stage.check-stage-${word}`)).toHaveTextContent(word);
  });

  it('count the cards picked, enough with the first', () => {
    const { container } = renderPanel(asked('PlayCardsIntoSkillCheckEvent'));

    expect(count(container)).toHaveTextContent(/^0 of 2 selected$/);
    expect(count(container)).toHaveClass('count-off');
    fireEvent.click(screen.getByRole('button', { name: 'Executive Order 2' }));
    expect(count(container)).toHaveTextContent(/^1 of 2 selected$/);
    expect(count(container)).toHaveClass('count-ok');
  });

  it.each(['PlayCardsBeforeSkillCheckEvent', 'PlayCardsIntoSkillCheckEvent'])('%s opens its picker at once, its Pass under the picker\'s actions', (action) => {
    const { container, onMove } = renderPanel(asked(action));

    const picker = container.querySelector<HTMLElement>('.pick-widget')!;
    expect(screen.queryByRole('button', { name: 'Back to the answers' })).toBeNull();
    expect(screen.queryByRole('button', { name: /^Play cards/ })).toBeNull();
    expect(picker.querySelector('.actions + .pick-below button.pass')).toBeInTheDocument();
    fireEvent.click(within(picker).getByRole('button', { name: 'Pass' }));
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ pick: null }), { kind: action, playerNumber: 1, skillCards: [] });

    fireEvent.click(within(picker).getByRole('button', { name: 'Executive Order 2' }));
    fireEvent.click(within(picker).getByRole('button', { name: 'Confirm' }));
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ pick: expect.anything() }), { kind: action, playerNumber: 1, skillCards: [cards[1]] });
  });

  it.each(['PlayCardsBeforeSkillCheckEvent', 'PlayCardsIntoSkillCheckEvent'])('%s disables its Pass while a card is picked', (action) => {
    const { container, onMove } = renderPanel(asked(action));
    const picker = within(container.querySelector<HTMLElement>('.pick-widget')!);
    const pass = () => picker.getByRole('button', { name: 'Pass' });

    fireEvent.click(picker.getByRole('button', { name: 'Executive Order 2' }));
    expect(pass()).toBeDisabled();
    fireEvent.click(pass());
    expect(onMove).not.toHaveBeenCalled();

    fireEvent.click(picker.getByRole('button', { name: 'Clear' }));
    expect(pass()).toBeEnabled();

    fireEvent.click(picker.getByRole('button', { name: 'Launch Scout 3' }));
    fireEvent.click(picker.getByRole('button', { name: 'Launch Scout 3' }));
    expect(pass()).toBeEnabled();
  });

  it('leaves every other answer plain', () => {
    const { container } = renderPanel(game({ kind: 'Decide', player: 1, action: 'DrawSkillCardsEvent', constraints: [], answers: { events: [{ kind: 'DrawSkillCardsEvent', playerNumber: 1, selection: { POLITICS: 1 }, drawLimit: 'DRAW_EXACTLY_1' }], shapes: [] } }));

    expect(container.querySelector('.check-stage')).toBeNull();
  });
});

describe("a Cylon Leader's answers", () => {
  const images = (button: HTMLElement) => [...button.querySelectorAll('img')].map((img) => img.getAttribute('alt'));
  const action = (events: unknown[]) => game({ kind: 'Decide', player: 1, action: 'ActionEvent', constraints: [], answers: { events, shapes: [] } });
  const choice = (events: unknown[]) => game({ kind: 'Choose', player: 1, options: events.map((event) => ({ kind: 'Single', event })), answers: [] });

  // the Human Fleet offers three actions, Caprica two: each its own row, not the location's name three times
  it('name each action of a location with several by what it does, with the deck it draws from or looks at', () => {
    renderPanel(action([
      ...['FTL_CONTROL', 'COMMAND'].map((galacticaLocation) => ({ kind: 'HumanFleetInfiltrateEvent', playerNumber: 1, galacticaLocation })),
      { kind: 'HumanFleetLookAtTopCrisisCardEvent', playerNumber: 1 },
      { kind: 'HumanFleetLookAtTopDestinationCardEvent', playerNumber: 1 },
      { kind: 'CapricaDrawAndResolveCrisisCardsEvent', playerNumber: 1 },
    ]));

    expect(images(screen.getByRole('button', { name: 'Infiltrate Galactica' }))).toEqual(['Infiltrating', 'Human Fleet']);
    expect(images(screen.getByRole('button', { name: 'Look at the top Crisis Card, then draw 2 Skill Cards' }))).toEqual(['Crisis', 'Human Fleet']);
    expect(images(screen.getByRole('button', { name: 'Look at the top Destination Card, then draw 2 Skill Cards' }))).toEqual(['Destination', 'Human Fleet']);
    expect(images(screen.getByRole('button', { name: 'Draw 2 Crisis Cards and resolve 1' }))).toEqual(['Crisis', 'Caprica']);
    expect(screen.queryByRole('button', { name: 'Human Fleet' })).toBeNull();
  });

  // "Primacy" with every basestar in play: one placed, or one taken off the board, each with the raiders or without
  it("word each of Primacy's answers whole, never its parts as yes or no", () => {
    const primacy = (removedBasestarId: number | null, placeRaidersAndCivilianShip: boolean) => ({ kind: 'PrimacyEvent', playerNumber: 1, removedBasestarId, placeRaidersAndCivilianShip });
    const ships = [{ id: 7, type: 'BASESTAR', location: 'GALACTICA_SPACE_1' }, { id: 8, type: 'BASESTAR', location: 'GALACTICA_SPACE_5_6' }];
    const { onMove, container } = renderPanel({ ...action([primacy(null, false), primacy(null, true), primacy(7, false), primacy(8, true)]), galactica: { ships } } as unknown as GameProjection);

    expect(images(screen.getByRole('button', { name: 'Place a basestar in front of Galactica' }))).toEqual(['Basestar']);
    expect(images(screen.getByRole('button', { name: 'Place a basestar in front of Galactica, then place 3 raiders in front and a civilian ship behind' }))).toEqual(['Basestar', 'Raider', 'Civilian ship']);
    expect(screen.getByRole('button', { name: 'Remove Basestar · Space 1' })).toBeInTheDocument();
    // the ability's portrait goes with its name, as every answer shows a ship of its own
    expect(images(container.querySelector('.group-title') as HTMLElement)).toEqual(['Cavil']);
    fireEvent.click(screen.getByRole('button', { name: 'Remove Basestar · Space 5–6, then place 3 raiders in front and a civilian ship behind' }));
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: primacy(8, true) }), primacy(8, true));
    expect(screen.queryByRole('button', { name: /^(yes|no|none)$/ })).toBeNull();
  });

  it('name an ability by the name its sheet prints', () => {
    renderPanel(action([{ kind: 'DontTrustAnyoneEvent', playerNumber: 1 }, { kind: 'AggressiveTacticsEvent', playerNumber: 1 }]));

    expect(images(screen.getByRole('button', { name: "Don't Trust Anyone" }))).toEqual(['Super Crisis', "D'Anna Biers", 'Miracle token']);
    expect(screen.getByRole('button', { name: 'Aggressive Tactics' })).toBeInTheDocument();
  });

  it("word the Cylon Fleet's launch, which names no ship type, with the ships it launches", () => {
    renderPanel(action([null, 'RAIDER'].map((typeToActivate) => ({ kind: 'CylonFleetEvent', playerNumber: 1, typeToActivate }))));

    expect(images(screen.getByRole('button', { name: 'Launch 2 raiders and a heavy raider from each basestar' }))).toEqual(['Basestar', 'Raider', 'Heavy Raider', 'Cylon Fleet']);
    expect(screen.getByRole('button', { name: 'Activate the raiders' })).toBeInTheDocument();
  });

  // Aaron Doral's "Meticulous" spends its token only on another Cylon location, which then grants an action
  it('show the miracle token only on the answers that spend it', () => {
    renderPanel(choice(['RESURRECTION_SHIP', 'CAPRICA'].map((location) => ({ kind: 'MeticulousEvent', playerNumber: 1, location }))));

    expect(images(screen.getByRole('button', { name: 'Return to the Resurrection Ship' }))).not.toContain('Miracle token');
    expect(images(screen.getByRole('button', { name: 'Go to Caprica and take another action' }))).toContain('Miracle token');
  });

  it('word declining "For Love" as an order, with the Treachery card the ability draws', () => {
    renderPanel(choice([
      { kind: 'ForLoveEvent', playerNumber: 1, discarderPlayerNumber: 2, discard: 'CHOSEN', count: 2 },
      { kind: 'ForcedDiscardEvent', discarderPlayerNumber: 2, discard: 'CHOSEN', count: 2, forLoveAsked: true },
    ]));

    expect(images(screen.getByRole('button', { name: 'Draw a Treachery card so that Laura Roslin discards 1 fewer' }))).toContain('Treachery');
    expect(screen.getByRole('button', { name: 'Let Laura Roslin discard as asked' })).toBeInTheDocument();
  });

  it("name the parts of Intimate's answer by what each picks", () => {
    renderPanel(game({ kind: 'Decide', player: 1, action: 'MovementAbilityEvent', constraints: [], answers: {
      events: [2, 3].flatMap((targetPlayerNumber) => ['POLITICS', 'TACTICS'].map((deck) => ({ kind: 'IntimateEvent', playerNumber: 1, targetPlayerNumber, deck }))),
      shapes: [],
    } }));

    expect(screen.getByRole('group', { name: 'Take a random Skill Card from' })).toBeInTheDocument();
    expect(screen.getByRole('group', { name: 'Who then draws a card from' })).toBeInTheDocument();
  });
});
