import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AnswerPanel } from './AnswerPanel';
import { useSelection } from './selection';
import { Table, tableContext } from '../table/tableContext';
import type { GameProjection } from '../wire/types';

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
    expect(screen.getByText('2 of 2')).toBeInTheDocument();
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
    expect(screen.getByText('3 of 5')).toBeInTheDocument();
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

  it("pick a shape's cards, sorted, and send them once there are enough", () => {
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

    fireEvent.click(screen.getByRole('button', { name: /Discard Skill Cards/ }));
    expect([...container.querySelectorAll('.pick-widget .card-pick')].map((tile) => tile.getAttribute('aria-label'))).toEqual(['Consolidate Power 2', 'Repair 1', 'Bait 0']);
    const send = screen.getByRole('button', { name: 'Send' });
    fireEvent.click(screen.getByRole('button', { name: 'Bait 0' }));
    expect(send).toBeDisabled();
    fireEvent.click(screen.getByRole('button', { name: 'Repair 1' }));
    // two is the most
    fireEvent.click(screen.getByRole('button', { name: 'Consolidate Power 2' }));
    expect(screen.getByRole('button', { name: 'Consolidate Power 2' })).toHaveAttribute('aria-pressed', 'false');
    fireEvent.click(send);
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ pick: expect.anything() }), { ...example, cards: [card('BAIT', 0), card('REPAIR', 1)] });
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
    const pool = screen.getByRole('group', { name: 'Discard card' });
    expect([...pool.querySelectorAll('.part-value')].map((tile) => tile.getAttribute('aria-label'))).toEqual(['Executive Order 2', 'Launch Scout 3', 'Repair 1', 'Bait 0']);
    expect(screen.getByText('discard 2 cards')).toBeInTheDocument();
    const send = screen.getByRole('button', { name: 'Engine Room' });
    fireEvent.click(screen.getByRole('button', { name: 'Bait 0' }));
    expect(send).toBeDisabled();
    fireEvent.click(screen.getByRole('button', { name: 'Repair 1' }));
    // a pair: the others are closed
    expect(screen.getByRole('button', { name: 'Launch Scout 3' })).toBeDisabled();
    fireEvent.click(send);
    const listed = { kind: 'EngineRoomEvent', playerNumber: 1, discardCard1: hand[0], discardCard2: hand[1] };
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: listed }), listed);
  });

  it('leave three pairs of the Engine Room as chips, each pair once', () => {
    const { container } = renderPanel(game(engineRoom([card('REPAIR', 1), card('BAIT', 0), card('EXECUTIVE_ORDER', 2)])));

    expect(container.querySelector('.parts-widget')).toBeNull();
    expect(container.querySelectorAll('button.chip')).toHaveLength(3);
  });

  it("pick a choice's damage tokens, the returned ones implied, and choose that option", () => {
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
    const resolved = screen.getByRole('group', { name: 'Resolved' });
    const returned = screen.getByRole('group', { name: 'Returned' });
    fireEvent.click(within(resolved).getByRole('button', { name: 'Food' }));
    fireEvent.click(within(resolved).getByRole('button', { name: 'Armory' }));
    expect([...returned.querySelectorAll('.implied')].map((tile) => tile.getAttribute('aria-label'))).toEqual(['Command', 'Fuel']);
    fireEvent.click(container.querySelector('.parts-widget button.primary')!);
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

  it('group the characters to choose by their pool, in the order of the setup, each in its line of succession', () => {
    const select = (character: string) => ({ kind: 'SelectCharacterEvent', playerNumber: 1, selectedCharacter: character });
    const events = [
      'KARA_STARBUCK_THRACE', 'CAVIL', 'CHIEF_GALEN_TYROL', 'GAIUS_BALTAR', 'LAURA_ROSLIN', 'LEE_APOLLO_ADAMA', 'SAUL_TIGH',
      'SHERMAN_DOC_COTTLE', 'ANASTASIA_DEE_DUALLA', 'WILLIAM_ADAMA', 'HELENA_CAIN',
    ].map(select);
    const { onMove, container } = renderPanel(game({ kind: 'Decide', player: 1, action: 'SelectCharacterEvent', constraints: [], answers: { events, shapes: [] } }));

    const pools = [...container.querySelectorAll('.pool')].map((pool) => [pool.getAttribute('aria-label'), [...pool.querySelectorAll('button.chip')].map((chip) => chip.getAttribute('aria-label'))]);
    expect(pools).toEqual([
      ['Military Leader', ['Helena Cain', 'William Adama', 'Saul Tigh']],
      ['Political Leader', ['Laura Roslin', 'Gaius Baltar']],
      ['Pilot', ['Lee "Apollo" Adama', 'Kara "Starbuck" Thrace']],
      ['Support', ['Chief Galen Tyrol', 'Sherman "Doc" Cottle', 'Anastasia "Dee" Dualla']],
      ['Cylon Leader', ['Cavil']],
    ]);
    fireEvent.click(within(screen.getByRole('group', { name: 'Cylon Leader' })).getByRole('button', { name: 'Cavil' }));
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: events[1] }), events[1]);
  });

  const labels = (container: HTMLElement) => [...container.querySelectorAll('button.answer-row')].map((button) => button.getAttribute('aria-label'));
  const images = (button: Element) => [...button.querySelectorAll('img')].map((image) => image.getAttribute('data-art'));

  it("list a choice's Pass last, with its icon, wherever the choice has it", () => {
    const { container } = renderPanel(
      game({
        kind: 'Choose',
        player: 1,
        options: [
          { kind: 'Single', event: { kind: 'NoOpEvent', playerNumber: 1 } },
          { kind: 'Single', event: { kind: 'MementoEvent', playerNumber: 1 } },
          { kind: 'Single', event: { kind: 'DrawQuorumCardEvent' } },
        ],
        answers: [],
      }),
    );

    const rows = [...container.querySelectorAll('.options > button.answer-row')];
    expect(rows.at(-1)).toHaveClass('pass');
    expect(rows.at(-1)!.querySelector('.art-slot.pass-icon svg')).not.toBeNull();
    // every row has its slot, so their words line up
    expect(rows.every((row) => row.firstElementChild?.classList.contains('art-slot'))).toBe(true);
    expect(images(rows[1])).toEqual(['DeckId/QUORUM']);
  });

  it("show the Movement step's icon on the moves and their section, which keep it on every row", () => {
    const move = (destination: string, discardCard: unknown) => ({ kind: 'MoveEvent', playerNumber: 1, destination, discardCard });
    const { container } = renderPanel(
      game({
        kind: 'Choose',
        player: 1,
        options: [decision('MoveEvent'), { kind: 'Single', event: { kind: 'NoOpEvent', playerNumber: 1 } }],
        answers: [{ option: 0, answers: { events: [move('ARMORY', null), move('PRESS_ROOM', card('REPAIR', 1))], shapes: [] } }],
      }),
    );

    expect(images(container.querySelector('button.section-head')!)).toEqual(['StepIcon/MOVEMENT']);
    fireEvent.click(container.querySelector('button.section-head')!);
    const rows = [...container.querySelectorAll('.answer-section .chips button.answer-row')];
    expect(rows.map(images)).toEqual([['StepIcon/MOVEMENT'], ['StepIcon/MOVEMENT', 'SkillCardType/REPAIR_1']]);
  });

  it('show the Destination back on each destination to choose, the cards both name once above them', () => {
    const choose = (chosen: string, other: string) => ({ kind: 'Single', event: { kind: 'ChooseDestinationEvent', playerNumber: 1, chosen, others: [other] } });
    const { container } = renderPanel(
      game({
        kind: 'Choose',
        player: 1,
        options: [choose('A_CIVILIAN_CONVOY', 'DERELICT_BASESTAR'), choose('DERELICT_BASESTAR', 'A_CIVILIAN_CONVOY')],
        answers: [],
      }),
    );

    const rows = [...container.querySelectorAll('.options > button.answer-row')];
    expect(rows.map(images)).toEqual([['DeckId/DESTINATION'], ['DeckId/DESTINATION']]);
  });

  it('list every civilian ship to destroy apart, numbered and ordered as the pile on the board, even where they read alike', () => {
    const destroy = (shipId: number) => ({ kind: 'Single', event: { kind: 'DestroyCivilianShipEvent', shipId, escortOffered: false } });
    const civilian = (id: number) => ({ id, type: 'CIVILIAN', location: 'GALACTICA_SPACE_9_OCLOCK', pilot: null, damage: [], cargo: null });
    const { onMove, container } = renderPanel({
      ...game({ kind: 'Choose', player: 1, options: [destroy(48), destroy(41), destroy(45)], answers: [] }),
      galactica: { ships: [civilian(41), civilian(45), civilian(48)], reserves: [], damagedVipers: [], boardingParty: [] },
    } as unknown as GameProjection);

    const rows = [...container.querySelectorAll('.options > button.answer-row')];
    expect(rows.map((row) => row.textContent)).toEqual([
      "1. Civilian ship · Space 9 o'clock is destroyed",
      "2. Civilian ship · Space 9 o'clock is destroyed",
      "3. Civilian ship · Space 9 o'clock is destroyed",
    ]);
    fireEvent.click(rows[2]);
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ option: 0 }), expect.objectContaining({ shipId: 48 }));
  });

  it("hold the civilian ships picked on the board pressed in Communications' picker, and pick them on the board from it", () => {
    const comms = (a: number, b: number) => ({ kind: 'CommunicationsEvent', playerNumber: 1, civilianShipId1: a, civilianShipId2: b, anywhere: false });
    const civilian = (id: number) => ({ id, type: 'CIVILIAN', location: 'GALACTICA_SPACE_9_OCLOCK', pilot: null, damage: [], cargo: null });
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
    const ships = () => [...container.querySelectorAll('.parts-widget .part-value')].map((chip) => `${chip.getAttribute('aria-label')}${chip.getAttribute('aria-pressed') === 'true' ? ' (picked)' : ''}`);
    const send = () => container.querySelector('.parts-widget .actions .primary') as HTMLButtonElement;

    // every ship stays to pick, the one picked on the board pressed, not the pairs it leaves
    expect(ships()).toEqual(["1. Civilian ship · Space 9 o'clock", "2. Civilian ship · Space 9 o'clock (picked)", "3. Civilian ship · Space 9 o'clock"]);
    expect(send()).toBeDisabled();
    // a chip picks its ship on the board too, and lets go of it
    fireEvent.click(screen.getByRole('button', { name: "3. Civilian ship · Space 9 o'clock" }));
    expect(useSelection.getState().picked).toContainEqual({ type: 'ship', id: 52 });
    expect(ships()).toEqual(["1. Civilian ship · Space 9 o'clock", "2. Civilian ship · Space 9 o'clock (picked)", "3. Civilian ship · Space 9 o'clock (picked)"]);
    fireEvent.click(screen.getByRole('button', { name: "2. Civilian ship · Space 9 o'clock" }));
    expect(useSelection.getState().picked).not.toContainEqual({ type: 'ship', id: 47 });
    fireEvent.click(screen.getByRole('button', { name: "1. Civilian ship · Space 9 o'clock" }));
    fireEvent.click(send());
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: comms(41, 52) }), comms(41, 52));
  });

  it("keep the pick of a single ship in the panel's picker, as a pick on the board would narrow the answers under it", () => {
    const attack = (humanFighterId: number, cylonShipId: number) => ({ kind: 'Single', event: { kind: 'AttackCylonShipEvent', humanFighterId, cylonShipId } });
    const inSpace = (id: number, type: string, location: string) => ({ id, type, location, pilot: null, damage: [], cargo: null });
    const { container } = renderPanel({
      ...game({ kind: 'Choose', player: 1, options: [attack(1, 1016), attack(1, 1017), attack(2, 1016), attack(2, 1017)], answers: [] }),
      galactica: {
        ships: [inSpace(1, 'VIPER', 'GALACTICA_SPACE_3_OCLOCK'), inSpace(2, 'VIPER', 'GALACTICA_SPACE_5_OCLOCK'), inSpace(1016, 'RAIDER', 'GALACTICA_SPACE_3_OCLOCK'), inSpace(1017, 'RAIDER', 'GALACTICA_SPACE_5_OCLOCK')],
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

  it("put a decision's pass after its other answers, and name the answer left by what told them apart", () => {
    const play = { kind: 'PlayInterruptCardEvent', playerNumber: 1, card: card('STRATEGIC_PLANNING', 3), calculationsModifier: null };
    const pass = { ...play, card: null };
    const { onMove, container } = renderPanel(game({ kind: 'Decide', player: 1, action: 'PlayInterruptCardEvent', constraints: [], answers: { events: [pass, play], shapes: [] } }));

    expect(labels(container)).toEqual(['Play an interrupt card: Strategic Planning 3', 'Pass']);
    expect(images(screen.getByRole('button', { name: /Strategic Planning/ }))).toEqual(['SkillCardType/STRATEGIC_PLANNING_3']);
    fireEvent.click(screen.getByRole('button', { name: 'Pass' }));
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: pass }), pass);
  });

  it('offer a card asked about in secret with its pass, the card without it', () => {
    const play = { kind: 'DeclareEmergencyEvent', playerNumber: 1, declareEmergencyCard: card('DECLARE_EMERGENCY', 4) };
    const decline = { ...play, declareEmergencyCard: null };
    const { onMove } = renderPanel(game({ kind: 'Decide', player: 1, action: 'DeclareEmergencyEvent', constraints: [], answers: { events: [decline, play], shapes: [] } }));

    fireEvent.click(screen.getByRole('button', { name: 'Pass' }));
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: decline }), decline);
  });

  it('tell the pass of "Political Prowess" from its choice of result', () => {
    const prowess = card('POLITICAL_PROWESS', 6);
    const passes = { kind: 'PoliticalProwessEvent', playerNumber: 1, politicalProwessCard: prowess, pass: true };
    const fails = { ...passes, pass: false };
    const decline = { ...fails, politicalProwessCard: null };
    const { onMove, container } = renderPanel(game({ kind: 'Decide', player: 1, action: 'PoliticalProwessEvent', constraints: [], answers: { events: [decline, passes, fails], shapes: [] } }));

    expect(labels(container)).toHaveLength(3);
    expect(labels(container).at(-1)).toBe('Pass');
    fireEvent.click(screen.getByRole('button', { name: 'Pass' }));
    expect(onMove).toHaveBeenCalledWith(expect.objectContaining({ event: decline }), decline);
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

  it('show the Skill Card back on the cards to play into a skill check, and the Pass after them', () => {
    const hand = [card('REPAIR', 1), card('BAIT', 0)];
    const example = { kind: 'PlayCardsIntoSkillCheckEvent', playerNumber: 1, skillCards: [hand[0]] };
    const pick = { kind: 'SkillCardPick', component: 'skillCards', cards: hand, min: 1, max: 2, ordered: false, minStrength: 0 };
    const { container } = renderPanel(
      game({
        kind: 'Decide',
        player: 1,
        action: 'PlayCardsIntoSkillCheckEvent',
        constraints: [],
        answers: { events: [{ ...example, skillCards: [] }], shapes: [{ example, pick }] },
      }),
    );

    const [play, pass] = [...container.querySelectorAll('button.answer-row')];
    expect(play).toHaveAttribute('aria-label', 'Play cards into the skill check: choose 1 to 2 cards');
    expect(images(play)).toEqual(['Back/SKILL']);
    expect(pass).toHaveClass('pass');
  });

  it("lie a choice among the players' characters as rows with their portraits, not as the characters to choose", () => {
    const make = (character: string) => ({ kind: 'MakePresidentEvent', character });
    const { container } = renderPanel(game({ kind: 'Decide', player: 1, action: 'MakePresidentEvent', constraints: [], answers: { events: [make('WILLIAM_ADAMA'), make('LAURA_ROSLIN')], shapes: [] } }));

    expect(container.querySelector('.card-grid, .pool')).toBeNull();
    expect(labels(container)).toEqual(['William Adama', 'Laura Roslin']);
    expect(images(screen.getByRole('button', { name: 'Laura Roslin' }))).toEqual(['Character/player-token/LAURA_ROSLIN']);
    // the title it gives, once with the group's name
    expect(images(container.querySelector('.group-title')!)).toEqual(['TitleIcon/PRESIDENT']);
  });

  it('keep the miracle token on every answer of a miracle ability, its character with the group', () => {
    const detect = (target: number) => ({ kind: 'CylonDetectorEvent', playerNumber: 1, targetPlayerNumber: target });
    const { container } = renderPanel(game({ kind: 'Decide', player: 1, action: 'ActionEvent', constraints: [], answers: { events: [detect(1), detect(2)], shapes: [] } }));

    expect(images(container.querySelector('.group-title')!)).toEqual(['Character/player-token/GAIUS_BALTAR']);
    expect(images(screen.getByRole('button', { name: 'Laura Roslin' }))).toEqual(['Character/player-token/LAURA_ROSLIN', 'Token/MIRACLE']);
    expect(images(screen.getByRole('button', { name: 'William Adama' }))).toEqual(['Character/player-token/WILLIAM_ADAMA', 'Token/MIRACLE']);
  });

  it("keep what every answer shows on each of them where it is all they show, e.g. Calculations' card on each change of the roll", () => {
    const calculations = (modifier: number) => ({ kind: 'PlayInterruptCardEvent', playerNumber: 1, card: card('CALCULATIONS', 3), calculationsModifier: modifier });
    const { container } = renderPanel(game({ kind: 'Decide', player: 1, action: 'PlayInterruptCardEvent', constraints: [], answers: { events: [calculations(1), calculations(-1)], shapes: [] } }));

    expect(images(container.querySelector('.group-title')!)).toEqual([]);
    const answers = [...container.querySelectorAll('.chips button')] as HTMLElement[];
    expect(answers.map(images)).toEqual([['SkillCardType/CALCULATIONS_3'], ['SkillCardType/CALCULATIONS_3']]);
  });

  it('show a group among other answers as a row that opens it, its answers on the next step', () => {
    const nuke = (area: string) => ({ kind: 'LaunchNukeEvent', playerNumber: 1, area });
    const order = { kind: 'ExecutiveOrderEvent', playerNumber: 1, card: card('EXECUTIVE_ORDER', 2), targetPlayerNumber: 2 };
    const images = (element: Element) => [...element.querySelectorAll('img')].map((image) => image.getAttribute('data-art'));
    const events = [nuke('GALACTICA_SPACE_3_OCLOCK'), nuke('GALACTICA_SPACE_5_OCLOCK'), order];
    renderPanel(game({ kind: 'Decide', player: 1, action: 'ActionEvent', constraints: [], answers: { events, shapes: [] } }));

    // no targets yet: the nukes are one row, with what every one shows and the step still to come
    expect(screen.queryByRole('button', { name: /3 o'clock/ })).toBeNull();
    const row = screen.getByRole('button', { name: 'Launch a nuke' });
    expect(images(row)).toEqual(['Token/NUKE']);
    expect(row.querySelector('.next-icon')).not.toBeNull();

    // its kind is picked, so the board lights the targets too
    fireEvent.click(row);
    expect(useSelection.getState().picked).toEqual([{ type: 'kind', kind: 'LaunchNukeEvent' }]);
    expect(screen.queryByRole('button', { name: /Executive Order/ })).toBeNull();
    expect(images(screen.getByRole('button', { name: /3 o'clock/ }))).toEqual(['Glyph/LOCATION/GALACTICA_SPACE_3_OCLOCK']);
    fireEvent.click(screen.getByRole('button', { name: 'Back' }));
    expect(screen.getByRole('button', { name: 'Launch a nuke' })).toBeInTheDocument();
  });

  it('show only what the picks on the board left, with a way back', () => {
    const move = (destination: string) => ({ kind: 'MoveEvent', playerNumber: 1, destination, discardCard: null });
    renderPanel(game({ kind: 'Decide', player: 1, action: 'MoveEvent', constraints: [], answers: { events: [move('ARMORY'), move('ADMIRALS_QUARTERS')], shapes: [] } }));

    expect(screen.getAllByRole('button', { name: /Armory|Admiral/ })).toHaveLength(2);
    // the board picked a location
    act(() => useSelection.getState().pick({ type: 'location', location: 'ARMORY' }));
    expect(screen.getAllByRole('button', { name: /Armory|Admiral/ })).toHaveLength(1);
    expect(screen.getByText('1 answer left')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Back' }));
    expect(screen.getAllByRole('button', { name: /Armory|Admiral/ })).toHaveLength(2);
  });

  it('name the ships to pick by their type, and by where they are where two read the same', () => {
    const ship = (id: number, type: string, location: string) => ({ id, type, location, pilot: null, damage: [], cargo: null });
    const brutalForce = { kind: 'AuthorizationOfBrutalForceEvent', playerNumber: 1, shipIds: [1016] };
    const pick = { kind: 'ShipPick', component: 'shipIds', shipIds: [1016, 1017, 1021], min: 1, max: 3 };
    renderPanel({
      ...game({ kind: 'Decide', player: 1, action: 'AuthorizationOfBrutalForceEvent', constraints: [], answers: { events: [], shapes: [{ example: brutalForce, pick }] } }),
      galactica: {
        ships: [ship(1016, 'RAIDER', 'GALACTICA_SPACE_7_OCLOCK'), ship(1017, 'RAIDER', 'GALACTICA_SPACE_9_OCLOCK'), ship(1021, 'HEAVY_RAIDER', 'GALACTICA_SPACE_7_OCLOCK')],
        reserves: [],
        damagedVipers: [],
        boardingParty: [],
      },
    } as unknown as GameProjection);

    fireEvent.click(screen.getByRole('button', { name: /Authorization of Brutal Force/ }));
    const tiles = [...document.querySelectorAll('.picker .card-pick')].map((tile) => tile.getAttribute('aria-label'));
    expect(tiles).toEqual(["Raider · Space 7 o'clock", "Raider · Space 9 o'clock", 'Heavy Raider']);
  });
});

describe('a card of the hand to pick', () => {
  const tiles = (container: HTMLElement) => [...container.querySelectorAll('.hand-cards button.hand-card')] as HTMLElement[];
  const art = (element: Element) => element.querySelector('img')?.getAttribute('data-art');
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

  it('lies as the hand: a tile per card, each copy its own, sorted as the hand lies', () => {
    const { onMove, container } = renderPanel(holding(adroit(distinctCards.map((given) => give(2, given)))));

    fireEvent.click(container.querySelector('button.section-head')!);
    expect(container.querySelector('.answer-section .chips')).toBeNull();
    expect(tiles(container).map((tile) => tile.getAttribute('aria-label'))).toEqual(['Consolidate Power 2', 'Consolidate Power 2', 'Executive Order 1', 'Launch Scout 1']);
    expect(tiles(container).map(art)).toEqual(['SkillCardType/CONSOLIDATE_POWER_2', 'SkillCardType/CONSOLIDATE_POWER_2', 'SkillCardType/EXECUTIVE_ORDER_1', 'SkillCardType/LAUNCH_SCOUT_1']);

    // either copy gives the card
    const consolidate = give(2, card('CONSOLIDATE_POWER', 2));
    fireEvent.click(tiles(container)[1]);
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ option: 0, submits: true, event: consolidate }), consolidate);
    fireEvent.click(tiles(container)[0]);
    expect(onMove).toHaveBeenLastCalledWith(expect.objectContaining({ event: consolidate }), consolidate);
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

  it('stays rows for cards that lie face up in the skill check, where the answer may take them from', () => {
    const fix = (fixed: unknown) => ({ kind: 'QuickFixEvent', playerNumber: 1, card: fixed });
    const matching = [card('CONSOLIDATE_POWER', 2), card('EXECUTIVE_ORDER', 1)];
    const { container } = renderPanel(
      holding(
        { kind: 'Decide', player: 1, action: 'QuickFixEvent', constraints: [], answers: { events: matching.map(fix), shapes: [] } },
        { skillCheck: { matchingPile: matching, nonMatchingPile: [], cards: { count: 0, cards: null } } } as unknown as Partial<GameProjection>,
      ),
    );

    expect(tiles(container)).toEqual([]);
    expect([...container.querySelectorAll('.chips button.answer-row')].map((row) => row.getAttribute('aria-label'))).toEqual(['Consolidate Power 2', 'Executive Order 1']);
  });
});
