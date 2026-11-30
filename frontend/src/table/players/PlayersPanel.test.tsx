import { fireEvent, render } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { AnsweringContext } from '../../input/boardAnswers';
import type { Move } from '../../input/answers';
import { PlayersPanel } from './PlayersPanel';
import { RevealLayer, useReveal } from '../reveal';
import { ArtPreview, usePreview } from '../../art/Art';
import { Table, tableContext } from '../tableContext';
import type { GameProjection } from '../../wire/types';

// Player 1's view: his own cards face up, player 2's only counted, his Skill Cards in all and the others by deck.
const game = {
  viewer: { kind: 'PlayerViewer', playerNumber: 1 },
  titles: { president: 'LAURA_ROSLIN', admiral: 'WILLIAM_ADAMA', cag: null },
  turn: { currentPlayer: 1, actingPlayer: 1 },
  presidentHand: { count: 2, revealed: [], cards: null },
  players: [
    {
      number: 1,
      character: 'WILLIAM_ADAMA',
      location: 'ADMIRALS_QUARTERS',
      skillCards: { count: 2, cards: [{ type: 'EXECUTIVE_ORDER', value: 2 }, { type: 'LAUNCH_SCOUT', value: 1 }] },
      loyaltyCards: { count: 1, revealed: [], cards: ['NOT_CYLON'] },
      turns: 1,
      handLimit: 10,
    },
    {
      number: 2,
      character: 'LAURA_ROSLIN',
      location: 'PRESIDENTS_OFFICE',
      skillCards: { count: 3, cards: null },
      loyaltyCards: { count: 1, revealed: [], cards: null },
      turns: 0,
      handLimit: 10,
    },
  ],
} as unknown as GameProjection;

function renderPanel() {
  return render(
    <Table.Provider value={tableContext(game, false, null)}>
      <PlayersPanel />
    </Table.Provider>,
  ).container;
}

describe('the players', () => {
  it('lays the Quorum Cards in play in front of their holders, and the ones without a holder by the President', () => {
    const inPlay = {
      ...game,
      quorumCardsInPlay: [{ card: 'PROBATION', holderPlayerNumber: 1 }, { card: 'ACCEPT_PROPHECY', holderPlayerNumber: null }],
    } as unknown as GameProjection;
    const container = render(
      <Table.Provider value={tableContext(inPlay, false, null)}>
        <PlayersPanel />
      </Table.Provider>,
    ).container;
    const inPlayOf = (playerNumber: number) =>
      Array.from(container.querySelectorAll(`[data-player="${playerNumber}"] [aria-label="Quorum Cards in play"] img`)).map((img) => img.getAttribute('alt'));

    expect(inPlayOf(1)).toEqual([expect.stringMatching(/probation/i)]);
    expect(inPlayOf(2)).toEqual([expect.stringMatching(/accept prophecy/i)]);
  });

  it("lays the viewer's own mat first, then the others in turn order from his", () => {
    const four = {
      ...game,
      players: [1, 2, 3, 4].map((number) => ({ ...game.players![0], number })),
    } as unknown as GameProjection;
    const order = (viewer: object) =>
      Array.from(
        render(
          <Table.Provider value={tableContext({ ...four, viewer } as unknown as GameProjection, false, null)}>
            <PlayersPanel />
          </Table.Provider>,
        ).container.querySelectorAll('.mat'),
      ).map((mat) => mat.getAttribute('data-player'));

    expect(order({ kind: 'PlayerViewer', playerNumber: 3 })).toEqual(['3', '4', '1', '2']);
    expect(order({ kind: 'Observer' })).toEqual(['1', '2', '3', '4']);
  });

  it('shows a hand the viewer may see face up, by the cards\' images', () => {
    const panel = renderPanel();
    const own = panel.querySelector('[data-player="1"]');

    expect([...(own?.querySelectorAll('.tile:not(.back) img') ?? [])].map((image) => image.getAttribute('alt'))).toEqual([
      'Executive Order 2',
      'Launch Scout 1',
      'You Are Not a Cylon',
    ]);
    expect(own?.querySelector('img.avatar')?.getAttribute('alt')).toBe('William Adama');
  });

  it('shows the whole of a face-up hand on hover, in rows like the mat, without a preview of each card', () => {
    const panel = render(
      <Table.Provider value={tableContext(game, false, null)}>
        <PlayersPanel />
        <RevealLayer />
        <ArtPreview />
      </Table.Provider>,
    ).container;
    const hand = panel.querySelector('[data-player="1"] [data-reveal="hand-1"]')!;

    fireEvent.mouseEnter(hand.querySelector('img')!);
    fireEvent.mouseEnter(hand);
    expect(document.querySelector('.reveal-pop .reveal-title')?.textContent).toBe('William Adama: Skill Cards');
    expect(document.querySelector('.reveal-pop .sandbox-only')).toBeNull();
    expect([...document.querySelectorAll('.reveal-pop ol.pile li img')].map((image) => image.getAttribute('alt'))).toEqual(['Executive Order 2', 'Launch Scout 1']);
    expect(document.querySelector('.reveal-pop ol.pile')?.classList).toContain('hand');
    expect(usePreview.getState().art).toBeNull();
    useReveal.getState().hide();
  });

  it("shows another player's hand as a single Skill Card back with how many", () => {
    const hand = renderPanel().querySelector('[data-player="2"] .hand');

    expect(hand?.querySelectorAll('.card-back')).toHaveLength(1);
    expect(hand?.querySelector('.back-count')?.getAttribute('aria-label')).toBe('3 Skill Cards');
  });

  it("rings another player's Loyalty Cards when the viewer looked at one, and lists the cards he looked at on hover", () => {
    const looked = {
      ...game,
      players: game.players!.map((player) =>
        player.number === 1
          ? { ...player, seenLoyaltyCards: [{ ownerPlayerNumber: 2, card: 'NOT_CYLON_SELFISH' }] }
          : { ...player, loyaltyCards: { count: 2, revealed: [], cards: null } },
      ),
    } as unknown as GameProjection;
    const loyalty = (projection: GameProjection) =>
      render(
        <Table.Provider value={tableContext(projection, false, null)}>
          <PlayersPanel />
          <RevealLayer />
        </Table.Provider>,
      ).container.querySelector('[data-player="2"] .pile');

    const seen = loyalty(looked);
    // every card stays face down in the halo, which doesn't tell which one he looked at
    expect(seen?.querySelector('.known .card-back')?.getAttribute('title')).toBe('2 face down');
    expect(seen?.querySelectorAll('.tile:not(.back)')).toHaveLength(0);
    fireEvent.mouseEnter(seen!.querySelector('.known')!);
    expect([...document.querySelectorAll('.reveal-pop .reveal-section-title')].map((heading) => heading.textContent)).toEqual(['Loyalty Cards looked at · 1']);
    expect([...document.querySelectorAll('.reveal-pop ol.pile li img')].map((image) => image.getAttribute('alt'))).toEqual(['Personal Goal: Selfish']);
    useReveal.getState().hide();

    const observed = loyalty({ ...looked, viewer: { kind: 'Observer' } } as unknown as GameProjection);
    expect(observed?.querySelector('.known')).toBeNull();
    expect(observed?.querySelector('[data-reveal]')).toBeNull();
  });

  it("keeps the halo and the cards looked at once the player holds none of his Loyalty Cards", () => {
    const empty = {
      ...game,
      players: game.players!.map((player) =>
        player.number === 1
          ? { ...player, seenLoyaltyCards: [{ ownerPlayerNumber: 2, card: 'NOT_CYLON' }] }
          : { ...player, loyaltyCards: { count: 0, revealed: [], cards: null } },
      ),
    } as unknown as GameProjection;
    const pile = render(
      <Table.Provider value={tableContext(empty, false, null)}>
        <PlayersPanel />
      </Table.Provider>,
    ).container.querySelector('[data-player="2"] .pile .known');

    expect(pile?.querySelector('.card-back')?.getAttribute('title')).toBe('0 face down');
  });

  it('names a player by his character first, and the user in the seat under it', () => {
    const panel = render(
      <Table.Provider value={tableContext(game, false, null, { 1: 'atlas', 2: 'kestrel' })}>
        <PlayersPanel />
      </Table.Provider>,
    ).container;

    expect(panel.querySelector('[data-player="2"] .who strong')?.textContent).toBe('Laura Roslin');
    expect(panel.querySelector('[data-player="2"] .who .user')?.textContent).toBe('kestrel');
    expect(panel.querySelector('[data-player="2"] .badges')?.textContent).toContain('President');
  });

  it('lays out a sandbox like a live table, every hand face down, and shows a hand on hover', () => {
    const sandbox = {
      ...game,
      viewer: { kind: 'Sandbox' },
      players: game.players!.map((player) =>
        player.number === 2 ? { ...player, skillCards: { ...player.skillCards!, cards: [{ type: 'RED_TAPE', value: 0 }, { type: 'RED_TAPE', value: 0 }, { type: 'EXECUTIVE_ORDER', value: 1 }] } } : player,
      ),
    } as unknown as GameProjection;
    const panel = render(
      <Table.Provider value={tableContext(sandbox, true, null)}>
        <PlayersPanel />
        <RevealLayer />
      </Table.Provider>,
    ).container;

    expect(panel.querySelectorAll('.tile:not(.back)')).toHaveLength(0);
    fireEvent.mouseEnter(panel.querySelector('[data-reveal="hand-2"]')!);
    expect([...document.querySelectorAll('.reveal-pop ol.pile li img')].map((card) => card.getAttribute('alt'))).toEqual(['Red Tape 0', 'Red Tape 0', 'Executive Order 1']);
    useReveal.getState().hide();
  });

  it('lays the titles and tokens under the portrait, and previews one from anywhere on its badge', () => {
    const panel = renderPanel();
    const side = panel.querySelector('[data-player="1"] .mat-side');

    // the portrait first, a button that opens the character sheet in the reference
    expect(side?.firstElementChild?.matches('.portrait')).toBe(true);
    expect(side?.firstElementChild?.firstElementChild?.matches('button.avatar-button')).toBe(true);
    expect(side?.firstElementChild?.querySelector('img.avatar')).not.toBeNull();
    expect(side?.querySelector('.badges')?.textContent).toBe('Admiral');
    const admiral = side!.querySelector('.badge.title')!;
    // the title's insignia as an icon, and the card itself as the preview
    expect(admiral.querySelector('img')?.matches('.icon')).toBe(true);
    expect(admiral.querySelector('img')?.getAttribute('alt')).toBe('Admiral');
    fireEvent.mouseEnter(admiral);
    expect(usePreview.getState().art?.label).toBe('Admiral');
    expect(usePreview.getState().art?.key).toBe('Title/ADMIRAL');
    fireEvent.mouseLeave(admiral);
    expect(usePreview.getState().art).toBeNull();
  });

  it("marks the acting player's mat and rings his portrait, not the current player's", () => {
    const panel = render(
      <Table.Provider value={tableContext({ ...game, turn: { currentPlayer: 1, actingPlayer: 2 } } as GameProjection, false, null)}>
        <PlayersPanel />
      </Table.Provider>,
    ).container;

    expect(panel.querySelector('[data-player="2"]')?.classList).toContain('acting');
    expect(panel.querySelector('[data-player="2"] .badges')?.textContent).toContain('Acting');
    expect(panel.querySelector('[data-player="1"]')?.classList).not.toContain('acting');
    expect(panel.querySelector('[data-player="1"]')?.classList).not.toContain('current');
    expect(panel.querySelector('[data-player="1"] .badges')?.textContent).toBe('Admiral');
  });

  it('strips the right of a portrait with the colors the sheet draws, but a revealed Cylon\'s, a Cylon Leader\'s always', () => {
    const cylons = {
      ...game,
      players: [
        game.players![0],
        { ...game.players![1], revealedCylon: true },
        { ...game.players![1], number: 3, character: 'CAVIL', human: false },
        { ...game.players![1], number: 4, character: 'SHARON_ATHENA_AGATHON', infiltrating: true },
        { ...game.players![1], number: 5, character: 'LEOBEN_CONOY', human: false, revealedCylon: true },
      ],
    } as unknown as GameProjection;
    const panel = render(
      <Table.Provider value={tableContext(cylons, false, null)}>
        <PlayersPanel />
      </Table.Provider>,
    ).container;
    const strip = (playerNumber: number) => panel.querySelector(`[data-player="${playerNumber}"] .portrait .skill-strip`);
    const cells = (playerNumber: number) => [...(strip(playerNumber)?.querySelectorAll('.skill-cell') ?? [])].map((cell) => cell.getAttribute('data-colors'));

    // after the portrait, a cell per card in the order the sheet prints them
    expect(strip(1)?.previousElementSibling?.matches('button.avatar-button')).toBe(true);
    expect(strip(1)?.getAttribute('aria-label')).toBe('Skills: 3 Leadership, 2 Tactics');
    expect(cells(1)).toEqual(['LEADERSHIP', 'LEADERSHIP', 'LEADERSHIP', 'TACTICS', 'TACTICS']);
    expect(strip(2)).toBeNull();
    expect(cells(3)).toEqual(['TACTICS', 'TREACHERY ENGINEERING']);
    expect(strip(3)?.getAttribute('aria-label')).toBe('Skills: 1 Tactics, 1 Treachery or Engineering');
    expect(cells(4)).toEqual(['PILOTING', 'LEADERSHIP ENGINEERING']);
    expect(cells(5)).toEqual(['POLITICS', 'TREACHERY ENGINEERING']);
  });

  it('lays the nukes beside the Admiral, and nowhere once they are used', () => {
    const panel = render(
      <Table.Provider value={tableContext({ ...game, nukes: 2 } as GameProjection, false, null)}>
        <PlayersPanel />
      </Table.Provider>,
    ).container;

    const nukes = panel.querySelector('[data-player="1"] .badges .nukes');
    expect(nukes?.textContent).toBe('2 nukes');
    expect(nukes?.previousElementSibling?.textContent).toContain('Admiral');
    expect(nukes?.querySelector('img')).not.toBeNull();
    expect(panel.querySelector('[data-player="2"] .nukes')).toBeNull();

    const used = render(
      <Table.Provider value={tableContext({ ...game, nukes: 0 } as GameProjection, false, null)}>
        <PlayersPanel />
      </Table.Provider>,
    ).container;
    expect(used.querySelector('.nukes')).toBeNull();
  });

  it('shows only the backs of another player\'s cards: one for his Skill Cards, and the backs of his piles', () => {
    const panel = renderPanel();
    const other = panel.querySelector('[data-player="2"]');

    expect(other?.querySelectorAll('.tile:not(.back)')).toHaveLength(0);
    expect([...(other?.querySelectorAll('.tile.back') ?? [])].map((back) => back.getAttribute('title'))).toEqual([
      '3 Skill Cards',
      '1 face down',
      '2 face down',
    ]);
    // the President's Quorum hand lies with her, face down
    expect(other?.querySelector('.tile.back [data-art="DeckId/QUORUM"]')).not.toBeNull();
    // a back has no preview, which would cover the pile's popover
    fireEvent.mouseEnter(other!.querySelector('[data-art="DeckId/QUORUM"]')!);
    expect(usePreview.getState().art).toBeNull();
  });

  it('lights the cards that start a move and the players a move targets, and picks them on a click', () => {
    const move = { option: null, followup: null, event: { kind: 'NoOpEvent' }, submits: true, pick: null } as unknown as Move;
    const onTarget = vi.fn();
    const offer = {
      targets: new Map([
        ['card:SkillCard:EXECUTIVE_ORDER:2', [move, { ...move, event: { kind: 'NoOpEvent', playerNumber: 2 } }]],
        ['player:2', [move]],
      ]),
      acts: new Map(),
      picked: new Set<string>(),
    };
    const { container } = render(
      <Table.Provider value={tableContext(game, false, 1)}>
        <AnsweringContext.Provider value={{ offer, onTarget }}>
          <PlayersPanel />
          <RevealLayer />
          <ArtPreview />
        </AnsweringContext.Provider>
      </Table.Provider>,
    );

    const playable = container.querySelectorAll('[data-player="1"] button.playable');
    expect([...playable].map((button) => button.querySelector('img')?.getAttribute('alt'))).toEqual(['Executive Order 2']);
    // on hover, what a click does, over the hand's popover
    fireEvent.mouseEnter(container.querySelector('[data-reveal="hand-1"]')!, { clientX: 10, clientY: 10 });
    fireEvent.mouseEnter(playable[0], { clientX: 10, clientY: 10 });
    fireEvent.mouseEnter(playable[0].querySelector('img')!, { clientX: 10, clientY: 10 });
    const popovers = [...document.querySelectorAll('.hover-pop > *')];
    expect(popovers.map((popover) => popover.className)).toEqual(['target-hint']);
    expect(popovers[0].textContent).toBe('2 answers');
    expect(document.querySelector('.reveal-pop')).not.toBeNull();
    fireEvent.mouseLeave(playable[0].querySelector('img')!);
    fireEvent.mouseLeave(playable[0]);
    expect(document.querySelector('.hover-pop')).toBeNull();
    useReveal.getState().hide();
    fireEvent.click(playable[0]);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'card', deck: 'SkillCard', card: { type: 'EXECUTIVE_ORDER', value: 2 } }, expect.anything());

    const roslin = container.querySelector('[data-player="2"]')!;
    expect(roslin.classList).toContain('target');
    fireEvent.click(roslin);
    expect(onTarget).toHaveBeenLastCalledWith({ type: 'player', playerNumber: 2 }, expect.anything());
  });
});
