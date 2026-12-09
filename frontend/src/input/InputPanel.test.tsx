import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { InputPanel } from './InputPanel';
import { CARDS_INTO_CHECK, cardToggle, contextToggle, RECOMMENDED, useAutoPass } from './autoPass';
import { useGameStore } from '../live/gameStore';
import { AutoPassDialog } from './AutoPassDialog';
import { Table, tableContext } from '../table/tableContext';
import type { ClientMessage, GameProjection } from '../wire/types';

describe('the auto-pass toggles', () => {
  const interrupt = (card: { type: string; value: number } | null) => ({ kind: 'PlayInterruptCardEvent', playerNumber: 1, card, calculationsModifier: null });
  const asked = (viewer: unknown, player: Record<string, unknown> = {}) =>
    ({
      viewer,
      players: [{ number: 1, character: 'KARA_STARBUCK_THRACE', miracleTokens: 1, human: true, revealedCylon: false, infiltrating: false, ...player }],
      input: {
        kind: 'Decide',
        player: 1,
        action: 'PlayInterruptCardEvent',
        constraints: [],
        answers: { events: [interrupt(null), interrupt({ type: 'STRATEGIC_PLANNING', value: 3 })], shapes: [] },
        // as the engine judges the window: his toggles can pass it
        passToggles: [[cardToggle('STRATEGIC_PLANNING')]],
      },
    }) as unknown as GameProjection;
  // the dialog beside the panel, as TablePage has them
  const renderInput = (projection: GameProjection, askedPlayer: number | null = 1) =>
    render(
      <Table.Provider value={tableContext(projection, false, askedPlayer)}>
        <InputPanel onMove={vi.fn()} />
        <AutoPassDialog />
      </Table.Provider>,
    );
  const openToggles = () => fireEvent.click(screen.getByRole('button', { name: 'Auto-pass' }));

  const sent: ClientMessage[] = [];

  beforeEach(() => {
    sent.length = 0;
    useAutoPass.getState().reset();
    useAutoPass.getState().setSender((message) => sent.push(message) > 0);
  });

  it("list every interrupt card and every card before a skill check, and the player's ability", () => {
    renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
    openToggles();

    const pop = screen.getByRole('dialog', { name: 'Auto-pass' });
    const names = (section: string) =>
      within(within(pop).getByRole('region', { name: section }))
        .getAllByRole('radiogroup')
        .filter((group) => !group.closest('.auto-pass-contexts'))
        .map((group) => group.getAttribute('aria-label'))
        .filter((name) => name !== `${section}: all`);
    expect(names('Interrupt cards').sort()).toEqual(['Best of the Best', 'Calculations', 'Change of Plans', 'Declare Emergency', 'Evasive Manoeuvres', 'Major Victory', 'Political Prowess', 'Run Interference', 'Strategic Planning']);
    expect(names('Before a skill check').sort()).toEqual([
      'A Second Chance',
      'At Any Cost',
      'Guts and Initiative',
      'Investigative Committee',
      'Jury Rigged',
      'Restore Order',
      'Scientific Research',
      'Support the People',
    ]);
    expect(within(within(pop).getByRole('region', { name: 'Character ability' })).getByRole('radiogroup', { name: 'Secret Destiny' })).toBeTruthy();
  });

  // Revealed Cylons can't use the abilities of Skill Cards (rule 6.1.2.3), and their character's are ignored (rule
  // 6.1.2.2): only the card they may put into a skill check is left to pass on.
  it('show a revealed Cylon only the cards into a skill check', () => {
    renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }, { human: false, revealedCylon: true, miracleTokens: 0 }));
    openToggles();

    const pop = screen.getByRole('dialog', { name: 'Auto-pass' });
    expect(within(pop).getAllByRole('region').map((region) => region.getAttribute('aria-label'))).toEqual(['Into a skill check']);
  });

  // a check at a time: the profile's or the table's "Pass once" passes the next one
  it('pass on the cards into a skill check only once, never for good', () => {
    renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
    openToggles();
    const modes = (name: string) => within(screen.getByRole('radiogroup', { name })).getAllByRole('radio').map((radio) => radio.closest('label')?.textContent);

    expect(modes('Cards into a skill check')).toEqual(['Ask', 'Pass once']);
    expect(modes('Into a skill check: all')).toEqual(['Ask', 'Pass once']);
    expect(modes('Strategic Planning')).toEqual(['Ask', 'Pass once', 'Pass']);
  });

  // A Cylon Leader's character abilities always apply (rule 6.2.1.2), the abilities of Skill Cards only while he is
  // Infiltrating (rules 6.2.1, 6.2.3.2).
  it("list a Cylon Leader's ability, and the cards only while he is Infiltrating", () => {
    const leader = { character: 'CAPRICA_SIX', human: false };
    const sections = () => within(screen.getByRole('dialog', { name: 'Auto-pass' })).getAllByRole('region').map((region) => region.getAttribute('aria-label'));

    const outside = renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }, leader));
    openToggles();
    expect(sections()).toEqual(['Into a skill check', 'Character ability']);
    expect(screen.getByRole('radiogroup', { name: 'Human Delusion' })).toBeTruthy();
    outside.unmount();

    renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }, { ...leader, human: true, infiltrating: true }));
    openToggles();
    expect(sections()).toEqual(['Interrupt cards', 'Before a skill check', 'Into a skill check', 'Character ability']);
  });

  // The server passes for them, and sends the game it went on to: the answers stay until then.
  it('send a change to the server, which passes for the viewer', () => {
    renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
    openToggles();

    fireEvent.click(within(screen.getByRole('radiogroup', { name: 'Strategic Planning' })).getByRole('radio', { name: 'Pass once' }));

    expect(useAutoPass.getState().modes).toEqual({ [cardToggle('STRATEGIC_PLANNING')]: 'PASS_ONCE' });
    expect(sent).toEqual([{ type: 'autoPass', modes: { [cardToggle('STRATEGIC_PLANNING')]: 'PASS_ONCE' } }]);
    expect(screen.getByRole('button', { name: 'Pass' })).toBeTruthy();
  });

  describe('replaced at once, once the user confirms', () => {
    const confirm = vi.fn(() => false);
    const profile = { [cardToggle('CALCULATIONS')]: 'PASS', [CARDS_INTO_CHECK]: 'PASS_ONCE' };

    beforeEach(() => {
      confirm.mockReset().mockReturnValue(false);
      vi.stubGlobal('confirm', confirm);
      vi.stubGlobal(
        'fetch',
        vi.fn(async (path: string) => new Response(JSON.stringify(path === '/api/me/auto-pass' ? profile : {}), { status: path === '/api/me/auto-pass' ? 200 : 404 })),
      );
      useAutoPass.getState().received({ [cardToggle('STRATEGIC_PLANNING')]: 'PASS' });
    });

    afterEach(() => vi.unstubAllGlobals());

    it('by the recommended ones', () => {
      renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
      openToggles();
      const recommended = within(screen.getByRole('dialog', { name: 'Auto-pass' })).getByRole('button', { name: 'Recommended defaults' });

      fireEvent.click(recommended);

      expect(confirm).toHaveBeenCalledTimes(1);
      expect(sent).toEqual([]);

      confirm.mockReturnValue(true);
      fireEvent.click(recommended);

      expect(sent).toEqual([{ type: 'autoPass', modes: RECOMMENDED }]);
      expect(useAutoPass.getState().modes).toEqual(RECOMMENDED);
    });

    it("by the profile's defaults", async () => {
      renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
      openToggles();
      const defaults = within(screen.getByRole('dialog', { name: 'Auto-pass' })).getByRole('button', { name: 'Profile defaults' });

      fireEvent.click(defaults);

      expect(confirm).toHaveBeenCalledTimes(1);
      expect(fetch).not.toHaveBeenCalled();

      confirm.mockReturnValue(true);
      fireEvent.click(defaults);

      await waitFor(() => expect(sent).toEqual([{ type: 'autoPass', modes: profile }]));
      expect(useAutoPass.getState().modes).toEqual(profile);
    });
  });

  it("show the server's", () => {
    useAutoPass.getState().received({ [cardToggle('STRATEGIC_PLANNING')]: 'PASS' });
    renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
    openToggles();
    const checked = within(screen.getByRole('radiogroup', { name: 'Strategic Planning' })).queryByRole('radio', { checked: true });

    expect(checked?.closest('label')?.textContent).toBe('Pass');
    expect(screen.getByRole('button', { name: 'Auto-pass' }).classList.contains('on')).toBe(true);
  });

  it("set every option of a section at once, which shows a mode only while all its options have it", () => {
    renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
    openToggles();
    const all = screen.getByRole('radiogroup', { name: 'Interrupt cards: all' });
    const checked = (group: HTMLElement) => within(group).queryByRole('radio', { checked: true })?.closest('label')?.textContent ?? null;
    expect(checked(all)).toBe('Ask');

    fireEvent.click(within(all).getByRole('radio', { name: 'Pass' }));

    expect(checked(screen.getByRole('radiogroup', { name: 'Calculations' }))).toBe('Pass');
    expect(checked(screen.getByRole('radiogroup', { name: 'Investigative Committee' }))).toBe('Ask');
    expect(checked(all)).toBe('Pass');

    fireEvent.click(within(screen.getByRole('radiogroup', { name: 'Calculations' })).getByRole('radio', { name: 'Ask' }));
    expect(checked(all)).toBeNull();
  });

  const raiders = contextToggle(cardToggle('STRATEGIC_PLANNING'), 'RollKind:RAIDER_ATTACK');
  const onRaiders = "Strategic Planning on a raider's attack";
  // the window before a raider's attack, whose narrower toggle the engine names first
  const rolling = (kind: string) => {
    const projection = asked({ kind: 'PlayerViewer', playerNumber: 1 });
    return {
      ...projection,
      input: { ...projection.input, passToggles: [[contextToggle(cardToggle('STRATEGIC_PLANNING'), `RollKind:${kind}`), cardToggle('STRATEGIC_PLANNING')]] },
      turn: { dieRoll: { value: null, cards: [], modifier: 0, result: null, abilities: [], fixed: false, kind, steps: [8], outcome: null, changedByOne: null } },
    } as unknown as GameProjection;
  };
  const offering = (cards: (string | null)[], passToggles: string[][]) =>
    ({
      ...asked({ kind: 'PlayerViewer', playerNumber: 1 }),
      input: {
        kind: 'Decide',
        player: 1,
        action: 'PlayInterruptCardEvent',
        constraints: [],
        answers: { events: cards.map((type) => interrupt(type ? { type, value: 3 } : null)), shapes: [] },
        passToggles,
      },
    }) as unknown as GameProjection;

  describe('for some rolls only', () => {
    const checked = (group: HTMLElement) => within(group).queryByRole('radio', { checked: true })?.closest('label')?.textContent ?? null;

    it("show under their card, each its own toggle, dimmed while the card's passes anyway", () => {
      renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
      openToggles();
      const under = within(screen.getByRole('group', { name: 'Strategic Planning: pass only…' }));
      expect(under.getAllByRole('radiogroup')).toHaveLength(7);

      fireEvent.click(within(under.getByRole('radiogroup', { name: onRaiders })).getByRole('radio', { name: 'Pass' }));

      expect(useAutoPass.getState().modes).toEqual({ [raiders]: 'PASS' });
      expect(screen.getByRole('radiogroup', { name: onRaiders }).closest('.auto-pass-context')?.classList.contains('covered')).toBe(false);

      fireEvent.click(within(screen.getByRole('radiogroup', { name: 'Strategic Planning' })).getByRole('radio', { name: 'Pass' }));
      expect(screen.getByRole('radiogroup', { name: onRaiders }).closest('.auto-pass-context')?.classList.contains('covered')).toBe(true);
    });

    it("keep the section's switch off \"Ask\" while one passes, and go with its \"Ask\"", () => {
      useAutoPass.getState().set(raiders, 'PASS');
      renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
      openToggles();
      const all = screen.getByRole('radiogroup', { name: 'Interrupt cards: all' });
      expect(checked(all)).toBeNull();

      fireEvent.click(within(all).getByRole('radio', { name: 'Ask' }));

      expect(useAutoPass.getState().modes).toEqual({});
      expect(checked(all)).toBe('Ask');
    });
  });

  describe('open from the hint under a Pass', () => {
    const hint = () => screen.queryByRole('button', { name: 'Can be auto-passed' });
    // the cards and abilities marked, by name: each with its narrower toggles
    const highlighted = () =>
      [...document.querySelectorAll('.auto-pass-card.highlight')].map((card) => card.querySelector(':scope > .auto-pass-row [role="radiogroup"]')?.getAttribute('aria-label'));

    it("which shows under an input the toggles can pass, and not under one without a pass", () => {
      const { unmount } = renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
      expect(hint()).toBeTruthy();
      unmount();

      // no answer without a card: nothing to pass with
      renderInput(offering(['STRATEGIC_PLANNING', 'CALCULATIONS'], []));
      expect(hint()).toBeNull();
    });

    it('on the card that would pass it, marked as a whole', () => {
      renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
      expect(highlighted()).toEqual([]);

      fireEvent.click(hint()!);

      expect(screen.getByRole('dialog', { name: 'Auto-pass' })).toBeTruthy();
      expect(highlighted()).toEqual(['Strategic Planning']);
      expect(document.querySelectorAll('.pass-modes .hint')).toHaveLength(0);
    });

    it("on the card of a roll's narrower toggle, the narrower ones in its mark", () => {
      renderInput(rolling('RAIDER_ATTACK'));

      fireEvent.click(hint()!);

      expect(highlighted()).toEqual(['Strategic Planning']);
      expect(screen.getByRole('radiogroup', { name: onRaiders }).closest('.auto-pass-card')?.classList.contains('highlight')).toBe(true);
    });

    it('on a toggle for each card that still asks', () => {
      renderInput(offering([null, 'STRATEGIC_PLANNING', 'BEST_OF_THE_BEST'], [[cardToggle('STRATEGIC_PLANNING')], [cardToggle('BEST_OF_THE_BEST')]]));
      fireEvent.click(hint()!);
      expect(highlighted().sort()).toEqual(['Best of the Best', 'Strategic Planning']);

      fireEvent.click(within(screen.getByRole('radiogroup', { name: 'Strategic Planning' })).getByRole('radio', { name: 'Pass' }));
      fireEvent.click(hint()!);
      expect(highlighted()).toEqual(['Best of the Best']);
    });

    it('and lose the marks once they close', () => {
      renderInput(rolling('RAIDER_ATTACK'));
      fireEvent.click(hint()!);

      fireEvent.click(within(screen.getByRole('dialog', { name: 'Auto-pass' })).getByRole('button', { name: 'Close' }));

      expect(useAutoPass.getState().highlight).toBeNull();
      expect(highlighted()).toEqual([]);
    });
  });

  it('list the Quorum Cards in play that ask the player', () => {
    renderInput({
      ...asked({ kind: 'PlayerViewer', playerNumber: 1 }),
      titles: { president: 'KARA_STARBUCK_THRACE', admiral: null, cag: null },
      quorumCardsInPlay: [
        { card: 'ASSIGN_ARBITRATOR', holderPlayerNumber: 1 },
        { card: 'PROBATION', holderPlayerNumber: 2 },
      ],
    } as unknown as GameProjection);
    openToggles();

    const region = within(screen.getByRole('dialog', { name: 'Auto-pass' })).getByRole('region', { name: 'Quorum Cards in play' });
    expect(within(region).getAllByRole('radiogroup').map((group) => group.getAttribute('aria-label'))).toEqual([
      'Quorum Cards in play: all',
      'Assign Arbitrator',
      'Probation',
    ]);
  });

  it('are not there for an observer, who is never asked', () => {
    renderInput({ ...asked({ kind: 'Observer' }), input: { kind: 'Waiting', topic: null } } as unknown as GameProjection, null);

    expect(screen.queryByRole('button', { name: 'Auto-pass' })).toBeNull();
  });

  it("are the sandbox's user's, not its observer's, who sees every card and the seat the user answers for", () => {
    const sandbox = (projection: GameProjection) =>
      render(
        <Table.Provider value={tableContext(projection, true, 1)}>
          <InputPanel onMove={vi.fn()} />
        </Table.Provider>,
      );
    const user = sandbox(asked({ kind: 'Sandbox' }));
    expect(screen.getByRole('button', { name: 'Auto-pass' })).toBeInTheDocument();
    user.unmount();

    sandbox({ ...asked({ kind: 'SandboxObserver' }), input: { kind: 'WaitingFor', player: 1, action: 'PlayInterruptCardEvent', topic: null } } as unknown as GameProjection);

    expect(screen.queryByRole('button', { name: 'Auto-pass' })).toBeNull();
    expect(screen.queryByRole('button', { name: /pass/i })).toBeNull();
  });
});

describe("Don't play cards into this skill check", () => {
  const sent: ClientMessage[] = [];
  const checkStarted = { kind: 'ScopeLog', scopeId: 1, parentId: 0, actor: 1, event: 'AdmiralsQuartersEvent', details: null, facts: [{ kind: 'Shown', fact: { kind: 'SkillCheckFact.SkillCheckStarted', type: 'ADMIRALS_QUARTERS' } }], automatic: false, at: null };
  const cardsInto = (actor: number, scopeId: number) => ({ kind: 'ScopeLog', scopeId, parentId: 0, actor, event: 'PlayCardsIntoSkillCheckEvent', details: null, facts: [], automatic: false, at: null });
  // player 2 is asked for the cards before the check, player 1 waits
  const inCheck = (skillCheck: unknown = { type: 'ADMIRALS_QUARTERS' }) =>
    ({
      viewer: { kind: 'PlayerViewer', playerNumber: 1 },
      players: [{ number: 1, character: 'KARA_STARBUCK_THRACE', miracleTokens: 1, human: true, revealedCylon: false, infiltrating: false }],
      skillCheck,
      input: { kind: 'Waiting', topic: null },
    }) as unknown as GameProjection;
  const renderCheck = (projection: GameProjection) =>
    render(
      <Table.Provider value={tableContext(projection, false, 1)}>
        <InputPanel onMove={vi.fn()} />
      </Table.Provider>,
    );
  const box = () => screen.queryByRole('checkbox', { name: "Don't play cards into this skill check" });

  beforeEach(() => {
    sent.length = 0;
    useAutoPass.getState().reset();
    useAutoPass.getState().setSender((message) => sent.push(message) > 0);
    useGameStore.setState({ log: [checkStarted] as never });
  });

  it('shows from the start of the check, while the others are asked, and passes once', () => {
    renderCheck(inCheck());

    expect(box()).not.toBeChecked();
    fireEvent.click(box()!);

    expect(sent).toEqual([{ type: 'autoPass', modes: { [CARDS_INTO_CHECK]: 'PASS_ONCE' } }]);
    expect(box()).toBeChecked();
    fireEvent.click(box()!);
    expect(sent.at(-1)).toEqual({ type: 'autoPass', modes: {} });
  });

  it('is gone once his cards went in, and without a check', () => {
    useGameStore.setState({ log: [checkStarted, cardsInto(2, 2)] as never });
    const before = renderCheck(inCheck());
    expect(box()).toBeInTheDocument();
    before.unmount();

    useGameStore.setState({ log: [cardsInto(1, 1), checkStarted, cardsInto(2, 2), cardsInto(1, 3)] as never });
    const after = renderCheck(inCheck());
    expect(box()).toBeNull();
    after.unmount();

    renderCheck(inCheck(null));
    expect(box()).toBeNull();
  });
});
