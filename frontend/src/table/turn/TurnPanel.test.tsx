import { fireEvent, render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { TurnPanel } from './TurnPanel';
import { RevealLayer, useReveal } from '../reveal';
import { usePreview } from '../../art/Art';
import { Table, tableContext } from '../tableContext';
import type { GameProjection } from '../../wire/types';

const players = [
  { number: 1, character: 'WILLIAM_ADAMA' },
  { number: 2, character: 'LAURA_ROSLIN' },
];

function renderPanel(turn: { step: string; currentPlayer: number; actingPlayer: number; crisisCards?: string[] }, more: object = {}, sandbox = false) {
  const game = { objective: 'KOBOL', distanceTraveled: 0, nukes: 1, players, turn: { number: 4, ...turn }, ...more } as unknown as GameProjection;
  return render(
    <Table.Provider value={tableContext(game, sandbox, null)}>
      <TurnPanel name="Sandbox" connection="open" />
      <RevealLayer />
    </Table.Provider>,
  ).container;
}

describe('the turn', () => {
  function turnLines(panel: HTMLElement) {
    return [...panel.querySelectorAll('h2 .turn-line')].map((line) => [line.textContent, line.classList.contains('acting')]);
  }

  function frames(check: Element) {
    return [...check.querySelectorAll('fieldset.check-pile > legend')].map((legend) => legend.textContent);
  }

  function playerRows(frame: Element) {
    return [...frame.querySelectorAll('.pile-row')].map((row) => ({
      portrait: row.querySelector('.pile-player img')?.getAttribute('alt'),
      title: row.getAttribute('title'),
      cards: row.querySelectorAll('.pile-cards .card-tile').length,
    }));
  }

  function chips(check: Element) {
    return [...check.querySelectorAll('.check-chip')].map((chip) => chip.textContent);
  }

  function track(check: Element) {
    const strength = check.querySelector('.check-strength')!;
    return {
      tone: [...strength.classList].find((name) => name !== 'check-strength'),
      marks: [...strength.querySelectorAll('.mark-label')].map((label) => label.textContent),
      figure: strength.querySelector('.strength-figure')?.textContent,
      status: strength.querySelector('.check-status')?.textContent,
    };
  }

  function positions(check: Element) {
    const fill = check.querySelector('.check-strength .fill') as HTMLElement;
    return {
      marks: [...check.querySelectorAll('.check-strength .mark:not(.zero)')].map((mark) => (mark as HTMLElement).style.left),
      fill: [fill.style.left, fill.style.width],
    };
  }

  it("names the current character after the turn's number, in red while he acts", () => {
    const panel = renderPanel({ step: 'CRISIS', currentPlayer: 1, actingPlayer: 1 });

    expect(turnLines(panel)).toEqual([['T4William Adama', true]]);
  });

  it('names the acting character in red beside the current one, in amber, when it is another, with no word before him', () => {
    const panel = renderPanel({ step: 'ACTION', currentPlayer: 1, actingPlayer: 2 });

    expect(turnLines(panel)).toEqual([
      ['T4William Adama', false],
      ['Laura Roslin', true],
    ]);
    // the lines share a row with the steps; their titles and the heading's name say what the lines are, and the titles
    // name the characters where the lines cut the names short
    expect(panel.querySelector('.turn-row > h2 + .steps')).not.toBeNull();
    expect([...panel.querySelectorAll('h2 .turn-line')].map((line) => line.getAttribute('title'))).toEqual([
      'Turn 4, current player: William Adama',
      'acting player: Laura Roslin',
    ]);
    expect(panel.querySelector('h2')).toHaveAttribute('aria-label', 'Turn 4: William Adama, acting: Laura Roslin');
  });

  it('names an alternate character without his version', () => {
    const alternates = [
      { number: 1, character: 'TOM_ZAREK_ALT' },
      { number: 2, character: 'KARL_HELO_AGATHON_ALT' },
    ];
    const panel = renderPanel({ step: 'ACTION', currentPlayer: 1, actingPlayer: 2 }, { players: alternates });

    expect(turnLines(panel)).toEqual([
      ['T4Tom Zarek', false],
      ['Karl "Helo" Agathon', true],
    ]);
  });

  it('shows the steps as icons, the step the turn is at named beside its icon', () => {
    const panel = renderPanel({ step: 'CRISIS', currentPlayer: 1, actingPlayer: 1 });
    const steps = [...panel.querySelectorAll('.steps li')];

    expect(steps.every((step) => step.querySelector('svg.step-icon'))).toBe(true);
    expect(steps.map((step) => step.className)).toEqual(['done', 'done', 'done', 'now', '', '', '']);
    expect(panel.querySelector('[aria-current="step"]')?.textContent).toBe('Crisis');
  });

  it('lists every step with its icon in one popover on hover, whatever step the turn is at', () => {
    const panel = renderPanel({ step: 'CRISIS', currentPlayer: 1, actingPlayer: 1 });

    fireEvent.mouseEnter(panel.querySelector('[data-reveal="turn-steps"]')!);
    const items = [...document.querySelectorAll('.reveal-pop ol.pile.icons li')];
    expect(items.map((item) => item.textContent)).toEqual([
      'Receive Skills',
      'Movement',
      'Action',
      'Crisis',
      'Activate Cylon Ships',
      'Prepare for Jump',
      'Discard',
    ]);
    expect(items.every((item) => item.querySelector('svg.step-icon'))).toBe(true);
    expect(document.querySelector('.reveal-pop .reveal-section-title')).toBeNull();
    expect(document.querySelector('.reveal-pop .now, .reveal-pop [aria-current]')).toBeNull();
    useReveal.getState().hide();
  });

  it("shows a Crisis Card at full size with its skill check beside it, without the card again and without a meter", () => {
    const skillCheck = {
      type: 'CRIPPLED_RAIDER',
      targetPlayer: null,
      difficulty: 10,
      playedBefore: [{ player: 2, cards: { count: 1, cards: null } }],
      cards: { count: 3, cards: null },
      strength: null,
      totalStrength: null,
    };
    const panel = renderPanel({ step: 'CRISIS', currentPlayer: 1, actingPlayer: 1, crisisCards: ['CRIPPLED_RAIDER'] }, { skillCheck });
    const cards = panel.querySelector('section.turn [aria-label="cards of the turn"]')!;
    const check = panel.querySelector('section.turn [aria-label="skill check"]')!;

    // the whole scan, uncropped
    expect([...cards.querySelectorAll('.card-tile')].map((tile) => tile.className)).toEqual(['tile card-tile size-full']);
    expect(cards.nextElementSibling?.contains(check)).toBe(true);
    expect(track(check)).toEqual({ tone: 'unknown', marks: ['pass 10'], figure: '?', status: undefined });
    expect(check.querySelector('.card-tile')).toBeNull();
    expect(frames(check)).toEqual(['Played before', 'Face down']);
    expect(panel.querySelector('.meter-bar')).toBeNull();
  });

  it('shows the Crisis Cards without a label or their names, which the step and the cards show', () => {
    const panel = renderPanel({ step: 'ACTIVATE_CYLON_SHIPS', currentPlayer: 1, actingPlayer: 1, crisisCards: ['FULFILLER_OF_PROPHECY', 'CRIPPLED_RAIDER'] });
    const cards = panel.querySelector('section.turn [aria-label="cards of the turn"]')!;

    expect([...cards.querySelectorAll('.card-tile img')].map((image) => image.getAttribute('alt'))).toEqual(['Fulfiller of Prophecy', 'Crippled Raider']);
    expect(panel.querySelector('section.turn small')).toBeNull();
    expect(panel.textContent).not.toContain('Fulfiller of Prophecy');
    expect(panel.textContent).not.toContain('Crippled Raider');
  });

  it('opens no preview of a Crisis Card, which shows at full size', () => {
    const panel = renderPanel({ step: 'CRISIS', currentPlayer: 1, actingPlayer: 1, crisisCards: ['CRIPPLED_RAIDER'] });

    fireEvent.mouseEnter(panel.querySelector('[aria-label="cards of the turn"] img')!);
    expect(usePreview.getState().art).toBeNull();
  });

  it('shows the cards an Investigative Committee put face up, with who played them', () => {
    const skillCheck = {
      type: 'ADMIRALS_QUARTERS',
      targetPlayer: 2,
      difficulty: 7,
      shownCards: [{ player: 2, cards: [{ value: 2, type: 'EXECUTIVE_ORDER' }] }],
      cards: { count: 3, cards: null },
      strength: null,
      totalStrength: null,
    };
    const panel = renderPanel({ step: 'ACTION', currentPlayer: 1, actingPlayer: 1 }, { skillCheck });
    const check = panel.querySelector('section.turn [aria-label="skill check"]')!;

    expect(frames(check)).toEqual(['Face up', 'Face down']);
    expect(playerRows(check.querySelector('fieldset.check-pile')!)).toEqual([{ portrait: 'Laura Roslin', title: 'Put in face up by Laura Roslin', cards: 1 }]);
  });

  // a skill check with 2 cards Laura Roslin played before it, which a sandbox sees whether they are revealed or not
  function playedBeforeCheck(playedBeforeRevealed: boolean) {
    return {
      type: 'ADMIRALS_QUARTERS',
      targetPlayer: 2,
      difficulty: 7,
      playedBefore: [
        {
          player: 2,
          cards: {
            count: 2,
            cards: [
              { value: 3, type: 'INVESTIGATIVE_COMMITTEE' },
              { value: 3, type: 'SCIENTIFIC_RESEARCH' },
            ],
          },
        },
      ],
      playedBeforeRevealed,
      cards: { count: 0, cards: null },
      strength: null,
      totalStrength: null,
    };
  }

  function beforeTheCheck(panel: HTMLElement) {
    const frame = panel.querySelector('section.turn [aria-label="skill check"] fieldset.check-pile')!;
    expect(frame.querySelector('legend')?.textContent).toBe('Played before');
    const rows = playerRows(frame);
    expect(rows.map((row) => [row.portrait, row.title])).toEqual([['Laura Roslin', 'Played before the check by Laura Roslin']]);
    return { faceUp: rows[0].cards, backs: frame.querySelectorAll('.pile-row .card-back').length };
  }

  it('shows a row per player who played before the check in one frame, his portrait before his cards', () => {
    const skillCheck = {
      ...playedBeforeCheck(true),
      playedBefore: [
        { player: 1, cards: { count: 1, cards: [{ value: 4, type: 'SCIENTIFIC_RESEARCH' }] } },
        { player: 2, cards: { count: 2, cards: [{ value: 3, type: 'INVESTIGATIVE_COMMITTEE' }, { value: 1, type: 'JURY_RIGGED' }] } },
      ],
    };
    const panel = renderPanel({ step: 'ACTION', currentPlayer: 1, actingPlayer: 1 }, { skillCheck });
    const check = panel.querySelector('section.turn [aria-label="skill check"]')!;

    expect(frames(check)).toEqual(['Played before', 'Face down']);
    expect(playerRows(check.querySelector('fieldset.check-pile')!)).toEqual([
      { portrait: 'William Adama', title: 'Played before the check by William Adama', cards: 1 },
      { portrait: 'Laura Roslin', title: 'Played before the check by Laura Roslin', cards: 2 },
    ]);
  });

  it('keeps the cards played before the check face down in a sandbox until they are revealed', () => {
    const panel = renderPanel({ step: 'ACTION', currentPlayer: 1, actingPlayer: 1 }, { skillCheck: playedBeforeCheck(false) }, true);

    // one back with how many: face down, the cards don't show their colors
    expect(beforeTheCheck(panel)).toEqual({ faceUp: 0, backs: 1 });
  });

  it('shows the cards played before the check face up once they are revealed, in a sandbox too', () => {
    const live = renderPanel({ step: 'ACTION', currentPlayer: 1, actingPlayer: 1 }, { skillCheck: playedBeforeCheck(true) });
    expect(beforeTheCheck(live)).toEqual({ faceUp: 2, backs: 0 });
    live.remove();

    const sandbox = renderPanel({ step: 'ACTION', currentPlayer: 1, actingPlayer: 1 }, { skillCheck: playedBeforeCheck(true) }, true);
    expect(beforeTheCheck(sandbox)).toEqual({ faceUp: 2, backs: 0 });
  });

  function turnCards(panel: HTMLElement) {
    return [...panel.querySelectorAll('section.turn [aria-label="cards of the turn"] .card-tile.size-full img')].map((image) => image.getAttribute('alt'));
  }

  it("shows a location's skill check beside its location at full size, without its name", () => {
    const skillCheck = { type: 'ADMIRALS_QUARTERS', targetPlayer: 2, difficulty: 7, cards: { count: 0, cards: null }, strength: 8, totalStrength: 8, result: 'PASS' };
    const panel = renderPanel({ step: 'ACTION', currentPlayer: 1, actingPlayer: 1 }, { skillCheck });
    const check = panel.querySelector('section.turn [aria-label="skill check"]')!;

    expect(turnCards(panel)).toEqual(["Admiral's Quarters"]);
    expect(check.querySelector('.card-tile')).toBeNull();
    expect(check.querySelector('.check-target')?.textContent).toBe('Targets Laura Roslin');
    expect(track(check)).toEqual({ tone: 'pass', marks: ['pass 7'], figure: '8', status: undefined });
  });

  it('shows the strength of the divided cards before it is totaled, without a result', () => {
    const skillCheck = {
      type: 'ADMIRALS_QUARTERS',
      targetPlayer: 2,
      difficulty: 7,
      cards: { count: 0, cards: null },
      matchingPile: [{ value: 2, type: 'EXECUTIVE_ORDER' }],
      nonMatchingPile: [{ value: 1, type: 'CONSOLIDATE_POWER' }],
      strength: 1,
      standing: 'FAIL',
      totalStrength: null,
      result: null,
    };
    const panel = renderPanel({ step: 'ACTION', currentPlayer: 1, actingPlayer: 1 }, { skillCheck });
    const check = panel.querySelector('section.turn [aria-label="skill check"]')!;

    expect(track(check)).toEqual({ tone: 'fail', marks: ['pass 7'], figure: '1', status: undefined });
    // the shuffle left no cards face down
    expect(frames(check)).toEqual(['Matching', 'Not matching']);
    const piles = [...check.querySelectorAll('fieldset.check-pile')];
    expect(piles.map((pile) => [...pile.querySelectorAll('img')].map((image) => image.getAttribute('alt')))).toEqual([['Executive Order 2'], ['Consolidate Power 1']]);
  });

  it('frames only the piles that hold cards', () => {
    const skillCheck = {
      type: 'ADMIRALS_QUARTERS',
      targetPlayer: 2,
      difficulty: 7,
      cards: { count: 0, cards: null },
      matchingPile: [{ value: 2, type: 'EXECUTIVE_ORDER' }],
      nonMatchingPile: [],
      strength: 2,
      totalStrength: null,
      result: null,
    };
    const panel = renderPanel({ step: 'ACTION', currentPlayer: 1, actingPlayer: 1 }, { skillCheck });
    const check = panel.querySelector('section.turn [aria-label="skill check"]')!;

    expect(frames(check)).toEqual(['Matching']);
  });

  it('marks the partial pass and the difficulty on the track, the strength in the color of the result it gets so far', () => {
    const skillCheck = {
      type: 'ELECTIONS_LOOM',
      targetPlayer: null,
      difficulty: 8,
      partialPass: 5,
      cards: { count: 0, cards: null },
      matchingPile: [{ value: 2, type: 'EXECUTIVE_ORDER' }],
      strength: 6,
      standing: 'PARTIAL_PASS',
      totalStrength: null,
    };
    const panel = renderPanel({ step: 'CRISIS', currentPlayer: 1, actingPlayer: 1, crisisCards: ['ELECTIONS_LOOM'] }, { skillCheck });
    const check = panel.querySelector('section.turn [aria-label="skill check"]')!;

    expect(track(check)).toEqual({ tone: 'partial', marks: ['partial 5', 'pass 8'], figure: '6', status: undefined });
    // from 0 to 2 past the difficulty
    expect(positions(check)).toEqual({ marks: ['50%', '80%'], fill: ['0%', '60%'] });
    const meter = check.querySelector('[role="meter"]')!;
    expect(meter).toHaveAttribute('aria-valuenow', '6');
    expect(meter).toHaveAttribute('aria-valuetext', '6, partially passes so far; difficulty 8, partial pass 5');
  });

  it('draws a strength below 0 from a 0 mark, and tells screen readers that its fail is prevented', () => {
    const skillCheck = {
      type: 'CRIPPLED_RAIDER',
      targetPlayer: null,
      difficulty: 10,
      partialPass: null,
      cards: { count: 0, cards: null },
      nonMatchingPile: [{ value: 3, type: 'INVESTIGATIVE_COMMITTEE' }],
      strength: -3,
      standing: 'FAIL',
      totalStrength: -3,
      result: 'FAIL',
      failResultPrevented: true,
    };
    const panel = renderPanel({ step: 'CRISIS', currentPlayer: 1, actingPlayer: 1, crisisCards: ['CRIPPLED_RAIDER'] }, { skillCheck });
    const check = panel.querySelector('section.turn [aria-label="skill check"]')!;

    expect(track(check)).toEqual({ tone: 'fail', marks: ['0', 'pass 10'], figure: '-3', status: undefined });
    // from -3 to 12: 0 lies a fifth along
    expect(positions(check).fill).toEqual(['0%', '20%']);
    expect((check.querySelector('.mark.zero') as HTMLElement).style.left).toBe('20%');
    expect(check.querySelector('[role="meter"]')).toHaveAttribute('aria-valuetext', '-3, fails, its fail is prevented; difficulty 10');
  });

  it("marks Iron Will's no fail and its morale at 0, and A Second Chance's miracle, under the track", () => {
    const skillCheck = {
      type: 'HANGAR_ACCIDENT',
      targetPlayer: null,
      difficulty: 10,
      partialPass: 7,
      failPreventedFrom: 6,
      moraleLostAtOrBelow: 0,
      miracleFrom: 14,
      cards: { count: 0, cards: null },
      strength: 5,
      standing: 'FAIL',
      totalStrength: null,
    };
    const panel = renderPanel({ step: 'CRISIS', currentPlayer: 1, actingPlayer: 1, crisisCards: ['HANGAR_ACCIDENT'] }, { skillCheck });
    const check = panel.querySelector('section.turn [aria-label="skill check"]')!;
    const meter = check.querySelector('[role="meter"]') as HTMLElement;

    expect(track(check).marks).toEqual(['partial 7', 'pass 10', 'no fail', 'miracle', '−1 morale']);
    // from 0 to 2 past the miracle; the no fail in the first row, the morale and the miracle in the second
    const below = [...check.querySelectorAll('.mark.below-1, .mark.below-2')] as HTMLElement[];
    expect(below.map((mark) => [mark.className, mark.style.left])).toEqual([
      ['mark no-fail below-1', '37.5%'],
      ['mark miracle below-2', '87.5%'],
      ['mark morale below-2', '0%'],
    ]);
    expect(meter.style.getPropertyValue('--below')).toBe('2');
    expect(meter).toHaveAttribute('aria-valuetext', '5, fails so far; difficulty 10, partial pass 7, no fail from 6, 1 morale lost at 0 or less, a miracle from 14');
  });

  it('names what the cards played before and the abilities change, those about a color among the colors', () => {
    const skillCheck = {
      type: 'HANGAR_ACCIDENT',
      targetPlayer: null,
      colors: ['TACTICS', 'PILOTING', 'ENGINEERING'],
      difficulty: 10,
      cards: { count: 0, cards: null },
      strength: null,
      totalStrength: null,
      effects: ['ENGINEERING_COUNTS_POSITIVE', 'TREACHERY_COUNTS_POSITIVE', 'RECKLESS', 'NO_SKILL_CHECK_ABILITIES', 'ONE_STRENGTH_COUNTS_POSITIVE', 'ZERO_STRENGTH_ADDS_ONE', 'ENGINEERING_DOUBLED'],
      emergencyDeclared: true,
    };
    const panel = renderPanel({ step: 'CRISIS', currentPlayer: 1, actingPlayer: 1, crisisCards: ['HANGAR_ACCIDENT'] }, { skillCheck });

    expect(chips(panel.querySelector('section.turn [aria-label="skill check"]')!)).toEqual([
      'Tactics',
      'Piloting',
      'Engineering',
      'Engineering counts positive',
      '2x strength Engineering',
      'Treachery counts positive',
      '1 strength positive',
      '0 strength adds 1',
      'Reckless',
      'No skill check abilities',
      'Emergency declared',
    ]);
    // the colored, then what counts for every color in the Destiny deck's colors, then the grey ones
    const kinds = [...panel.querySelectorAll('.check-chip')].slice(-5).map((chip) => chip.className);
    expect(kinds).toEqual(['check-chip destiny', 'check-chip destiny', 'check-chip grey', 'check-chip grey', 'check-chip grey']);
  });

  it('names the colors that count and what changed how they count', () => {
    const skillCheck = {
      type: 'CRIPPLED_RAIDER',
      targetPlayer: null,
      colors: ['TACTICS', 'ENGINEERING'],
      difficulty: 8,
      cards: { count: 0, cards: null },
      strength: null,
      totalStrength: null,
      politicsCountPositive: true,
      zeroStrengthColor: 'TACTICS',
      emergencyDeclared: true,
    };
    const panel = renderPanel({ step: 'CRISIS', currentPlayer: 1, actingPlayer: 1, crisisCards: ['CRIPPLED_RAIDER'] }, { skillCheck });
    const check = panel.querySelector('section.turn [aria-label="skill check"]')!;

    // in the order of the colors (yellow, green, purple, red, blue, brown), a color that counts 0 showing only that,
    // the emergency after them
    expect(chips(check)).toEqual(['Politics counts positive', 'Tactics counts 0', 'Engineering', 'Emergency declared']);
    expect(check.querySelectorAll('.check-chip')[2]).toHaveAttribute('title', 'Engineering cards count positive');
    // before the shuffle the face-down cards have their frame, empty or not
    expect(frames(check)).toEqual(['Face down']);
    expect(check.querySelector('fieldset.check-pile .muted')?.textContent).toBe('none yet');
  });

  it('puts a color that counts 0, which the card does not print, among its colors in their order', () => {
    const skillCheck = {
      type: 'ADMIRALS_QUARTERS',
      targetPlayer: 2,
      colors: ['LEADERSHIP', 'ENGINEERING'],
      difficulty: 7,
      cards: { count: 0, cards: null },
      strength: null,
      totalStrength: null,
      zeroStrengthColor: 'PILOTING',
    };
    const panel = renderPanel({ step: 'ACTION', currentPlayer: 1, actingPlayer: 1 }, { skillCheck });

    expect(chips(panel.querySelector('section.turn [aria-label="skill check"]')!)).toEqual(['Leadership', 'Piloting counts 0', 'Engineering']);
  });

  it("shows a Super Crisis Card's skill check beside the card at full size", () => {
    const skillCheck = { type: 'CYLON_INTRUDERS', targetPlayer: null, difficulty: 18, cards: { count: 0, cards: null }, strength: null, totalStrength: null };
    const panel = renderPanel({ step: 'ACTION', currentPlayer: 1, actingPlayer: 1 }, { skillCheck });

    expect(turnCards(panel)).toEqual(['Cylon Intruders']);
    // the whole scan, like a Crisis Card's
    expect(panel.querySelector('section.turn .card-tile.size-full')?.className).toBe('tile card-tile size-full');
  });

  it("shows a skill check about none of the turn's Crisis Cards with its card after them", () => {
    const skillCheck = { type: 'BRIG', targetPlayer: 1, difficulty: 7, cards: { count: 0, cards: null }, strength: null, totalStrength: null };
    const panel = renderPanel({ step: 'ACTIVATE_CYLON_SHIPS', currentPlayer: 1, actingPlayer: 1, crisisCards: ['CRIPPLED_RAIDER'] }, { skillCheck });

    expect(turnCards(panel)).toEqual(['Crippled Raider', 'Brig']);
  });

  it('says when the Politics Cards count positive', () => {
    const skillCheck = { type: 'BRIG', targetPlayer: 1, difficulty: 7, cards: { count: 0, cards: null }, strength: null, totalStrength: null, politicsCountPositive: true };
    const panel = renderPanel({ step: 'ACTION', currentPlayer: 1, actingPlayer: 1 }, { skillCheck });
    const check = panel.querySelector('section.turn [aria-label="skill check"]')!;

    expect(chips(check)).toContain('Politics counts positive');
  });

  it('leaves the objective to the board', () => {
    const panel = renderPanel({ step: 'CRISIS', currentPlayer: 1, actingPlayer: 1 });

    expect(panel.textContent).not.toContain('Objective');
    expect(panel.querySelector('.people')).toBeNull();
  });
});
