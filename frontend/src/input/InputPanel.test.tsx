import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { usePreview } from '../art/Art';
import { useResults } from '../table/results/ResultsDialog';
import { InputPanel } from './InputPanel';
import { CARDS_INTO_CHECK, cardToggle, contextToggle, NO_TIES_TIP, OTHER_ROLL_TIP, RECOMMENDED, TIEBREAK_POLICY, TIEBREAK_TIP, useAutoPass } from './autoPass';
import { DEFAULT_OPTIONS } from '../labels/gameOptions';
import { useGameStore } from '../live/gameStore';
import { AutoPassDialog } from './AutoPassDialog';
import { Table, tableContext } from '../table/tableContext';
import type { ClientMessage, GameProjection } from '../wire/types';

describe('the auto-pass toggles', () => {
  const interrupt = (card: { type: string; value: number } | null) => ({ kind: 'PlayInterruptCardEvent', playerNumber: 1, cards: card ? [card] : [], calculationsModifier: null });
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

  it("list the tiebreak policy, every interrupt card and every card before a skill check, and the player's ability", () => {
    renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
    openToggles();

    const pop = screen.getByRole('dialog', { name: 'Auto-pass' });
    const names = (section: string) =>
      within(within(pop).getByRole('region', { name: section }))
        .getAllByRole('radiogroup')
        .filter((group) => !group.closest('.auto-pass-contexts'))
        .map((group) => group.getAttribute('aria-label'))
        .filter((name) => name !== `${section}: all`);
    expect(names('Interrupt cards')[0]).toBe('Tiebreak policy');
    expect(names('Interrupt cards').slice(1).sort()).toEqual(['Best of the Best', 'Calculations', 'Change of Plans', 'Declare Emergency', 'Evasive Maneuvers', 'Major Victory', 'Political Prowess', 'Run Interference', 'Strategic Planning']);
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
  // 6.1.2.2): only the card they may put into a skill check is left to pass on, and the ties of their turn to settle.
  it('show a revealed Cylon only the tiebreak policy and the cards into a skill check', () => {
    renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }, { human: false, revealedCylon: true, miracleTokens: 0 }));
    openToggles();

    const pop = screen.getByRole('dialog', { name: 'Auto-pass' });
    expect(within(pop).getAllByRole('region').map((region) => region.getAttribute('aria-label'))).toEqual(['Interrupt cards', 'Into a skill check']);
    expect(within(within(pop).getByRole('region', { name: 'Interrupt cards' })).getAllByRole('radiogroup').map((group) => group.getAttribute('aria-label'))).toEqual(['Tiebreak policy']);
  });

  // it passes none of the cards, so the switch for all of them leaves it alone
  it('ask about the ties of interrupt cards or keep the first, apart from the switch for all the cards', () => {
    renderInput({ ...asked({ kind: 'PlayerViewer', playerNumber: 1 }), options: { ...DEFAULT_OPTIONS, waitForInterrupts: true } });
    openToggles();
    const policy = within(screen.getByRole('radiogroup', { name: 'Tiebreak policy' }));
    expect(policy.getAllByRole('radio').map((radio) => radio.closest('label')?.textContent)).toEqual(['Ask', 'Keep first']);
    expect(screen.getByText('Tiebreak policy')).toHaveAccessibleDescription(TIEBREAK_TIP);

    fireEvent.click(policy.getByRole('radio', { name: 'Keep first' }));
    expect(sent).toEqual([{ type: 'autoPass', modes: { [TIEBREAK_POLICY]: 'KEEP_FIRST' } }]);

    const all = within(screen.getByRole('radiogroup', { name: 'Interrupt cards: all' }));
    expect(all.getAllByRole('radio').map((radio) => radio.closest('label')?.textContent)).toEqual(['Ask', 'Pass once', 'Pass']);
    fireEvent.click(all.getByRole('radio', { name: 'Pass' }));
    fireEvent.click(all.getByRole('radio', { name: 'Ask' }));
    expect(useAutoPass.getState().modes).toEqual({ [TIEBREAK_POLICY]: 'KEEP_FIRST' });
  });

  it("leave no tie to settle in a game that doesn't wait for interrupt cards", () => {
    useAutoPass.getState().received({ [TIEBREAK_POLICY]: 'KEEP_FIRST' });
    renderInput({ ...asked({ kind: 'PlayerViewer', playerNumber: 1 }), options: { ...DEFAULT_OPTIONS } });
    openToggles();

    const policy = within(screen.getByRole('radiogroup', { name: 'Tiebreak policy' }));
    expect(policy.getAllByRole('radio').map((radio) => (radio as HTMLInputElement).disabled)).toEqual([true, true]);
    expect(policy.getByRole('radio', { name: 'Keep first' })).toBeChecked();
    expect(screen.getByText('Tiebreak policy')).toHaveAccessibleDescription(NO_TIES_TIP);
    expect(within(screen.getByRole('radiogroup', { name: 'Strategic Planning' })).getByRole('radio', { name: 'Pass' })).toBeEnabled();
  });

  // a check at a time: the settings' or the table's "Pass once" passes the next one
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
    expect(sections()).toEqual(['Interrupt cards', 'Into a skill check', 'Character ability']);
    expect(screen.queryByRole('radiogroup', { name: 'Strategic Planning' })).toBeNull();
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
    const profile = { [cardToggle('CALCULATIONS')]: 'PASS', [contextToggle(cardToggle('EVASIVE_MANOEUVRES'), 'MISSED')]: 'PASS' };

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

    it("by the settings' defaults", async () => {
      renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
      openToggles();
      const defaults = within(screen.getByRole('dialog', { name: 'Auto-pass' })).getByRole('button', { name: 'Your defaults' });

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
      expect(under.getAllByRole('radiogroup')).toHaveLength(11);

      fireEvent.click(within(under.getByRole('radiogroup', { name: onRaiders })).getByRole('radio', { name: 'Pass' }));

      expect(useAutoPass.getState().modes).toEqual({ [raiders]: 'PASS' });
      expect(screen.getByRole('radiogroup', { name: onRaiders }).closest('.auto-pass-context')?.classList.contains('covered')).toBe(false);

      fireEvent.click(within(screen.getByRole('radiogroup', { name: 'Strategic Planning' })).getByRole('radio', { name: 'Pass' }));
      expect(screen.getByRole('radiogroup', { name: onRaiders }).closest('.auto-pass-context')?.classList.contains('covered')).toBe(true);
    });

    it('name the rolls with toggles of their own, and any other roll on hover', () => {
      renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
      openToggles();
      const under = within(screen.getByRole('group', { name: 'Strategic Planning: pass only…' }));

      expect(under.getByText('on any other roll')).toHaveAccessibleDescription(OTHER_ROLL_TIP);
      expect(under.getByText('on Launch Scout')).not.toHaveAccessibleDescription();
      expect(under.getByText('on Basestar Bridge')).toBeTruthy();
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

  describe('"Auto-pass in the future" inside the Pass', () => {
    const box = () => screen.queryByRole('checkbox', { name: 'Auto-pass in the future' });
    // what goes out, in order: the answers sent (TablePage submits them over the socket) and the toggles' changes
    const out: string[] = [];
    const renderPanel = (projection: GameProjection) =>
      render(
        <Table.Provider value={tableContext(projection, false, 1)}>
          <InputPanel onMove={(move) => out.push(`move:${((move.event?.cards ?? []) as { type: string }[]).map((card) => card.type).join('+') || 'pass'}`)} />
        </Table.Provider>,
      );
    const pass = () => fireEvent.click(screen.getByRole('button', { name: 'Pass' }));

    beforeEach(() => {
      out.length = 0;
      useAutoPass.getState().setSender((message) => out.push(JSON.stringify(message)) > 0);
    });

    it('shows on an input the toggles can pass, in the Pass, and not on one without a pass', () => {
      const { unmount } = renderPanel(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
      expect(box()).not.toBeChecked();
      expect(box()!.closest('.pass-row')?.querySelector('button.pass')).toBeTruthy();
      expect(screen.queryByRole('button', { name: 'Can be auto-passed' })).toBeNull();
      unmount();

      // no answer without a card: nothing to pass with
      renderPanel(offering(['STRATEGIC_PLANNING', 'CALCULATIONS'], []));
      expect(box()).toBeNull();
    });

    it('is not there once the toggles pass it anyway, nor for a toggle that passes only once', () => {
      useAutoPass.getState().received({ [cardToggle('STRATEGIC_PLANNING')]: 'PASS_ONCE' });
      const { unmount } = renderPanel(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
      expect(box()).toBeNull();
      unmount();
      useAutoPass.getState().received({});

      renderPanel(offering([null, 'STRATEGIC_PLANNING'], [[CARDS_INTO_CHECK]]));
      expect(box()).toBeNull();
    });

    it('is not there on any other roll, an attack or the Cylon Fleet placement keeping it', () => {
      const { unmount } = renderPanel(rolling('OTHER'));
      expect(box()).toBeNull();
      expect(screen.getByRole('button', { name: 'Pass' })).toBeTruthy();
      unmount();

      renderPanel(rolling('CYLON_FLEET_PLACEMENT'));
      expect(box()).toBeTruthy();
    });

    it('is checked from its label too, and neither passes nor changes a toggle', () => {
      renderPanel(asked({ kind: 'PlayerViewer', playerNumber: 1 }));

      fireEvent.click(screen.getByText(/in the future/));

      expect(box()).toBeChecked();
      expect(out).toEqual([]);
      expect(useAutoPass.getState().modes).toEqual({});
    });

    it("sets the toggle to Pass once the user passes, after the pass, which the server's own pass would beat", () => {
      renderPanel(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
      fireEvent.click(box()!);

      pass();

      expect(out).toEqual(['move:pass', JSON.stringify({ type: 'autoPass', modes: { [cardToggle('STRATEGIC_PLANNING')]: 'PASS' } })]);
      expect(useAutoPass.getState().modes).toEqual({ [cardToggle('STRATEGIC_PLANNING')]: 'PASS' });
    });

    it('sets nothing unchecked, nor when another answer goes', () => {
      const { unmount } = renderPanel(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
      pass();
      expect(out).toEqual(['move:pass']);
      unmount();

      out.length = 0;
      renderPanel(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
      fireEvent.click(box()!);
      fireEvent.click(screen.getByRole('button', { name: /Strategic Planning/ }));
      expect(out).toEqual(['move:STRATEGIC_PLANNING']);
      expect(useAutoPass.getState().modes).toEqual({});
    });

    it("sets a roll's narrower toggle, and one for each card that still asks", () => {
      const { unmount } = renderPanel(rolling('RAIDER_ATTACK'));
      expect(box()!.closest('label')?.title).toContain(onRaiders);
      fireEvent.click(box()!);
      pass();
      expect(useAutoPass.getState().modes).toEqual({ [raiders]: 'PASS' });
      unmount();

      useAutoPass.getState().received({ [cardToggle('BEST_OF_THE_BEST')]: 'PASS_ONCE' });
      renderPanel(offering([null, 'STRATEGIC_PLANNING', 'BEST_OF_THE_BEST', 'CALCULATIONS'], [[cardToggle('STRATEGIC_PLANNING')], [cardToggle('BEST_OF_THE_BEST')], [cardToggle('CALCULATIONS')]]));
      fireEvent.click(box()!);
      pass();
      expect(useAutoPass.getState().modes).toEqual({
        [cardToggle('STRATEGIC_PLANNING')]: 'PASS',
        [cardToggle('BEST_OF_THE_BEST')]: 'PASS_ONCE',
        [cardToggle('CALCULATIONS')]: 'PASS',
      });
    });

    it('starts unchecked on the next input', () => {
      const { rerender } = renderPanel(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
      fireEvent.click(box()!);
      useGameStore.setState({ asked: useGameStore.getState().asked + 1 });
      rerender(
        <Table.Provider value={tableContext(asked({ kind: 'PlayerViewer', playerNumber: 1 }), false, 1)}>
          <InputPanel onMove={vi.fn()} />
        </Table.Provider>,
      );
      expect(box()).not.toBeChecked();
    });
  });

  it('lay the interrupt cards in a column of their own, beside the rest', () => {
    renderInput(asked({ kind: 'PlayerViewer', playerNumber: 1 }));
    openToggles();

    const columns = [...screen.getByRole('dialog', { name: 'Auto-pass' }).querySelectorAll('.auto-pass-column')].map((column) =>
      within(column as HTMLElement).getAllByRole('region').map((region) => region.getAttribute('aria-label')),
    );
    expect(columns).toEqual([['Interrupt cards'], ['Before a skill check', 'Into a skill check', 'Character ability']]);
    expect(screen.getByRole('dialog', { name: 'Auto-pass' }).classList.contains('two-columns')).toBe(true);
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

    sandbox({ ...asked({ kind: 'SandboxObserver' }), input: { kind: 'WaitingFor', players: [1], action: 'PlayInterruptCardEvent', topic: null } } as unknown as GameProjection);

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

  it('is gone while he is asked, for his cards or anything else', () => {
    const decide = (action: string, event: unknown) => ({ kind: 'Decide', player: 1, action, constraints: [], answers: { events: [event], shapes: [] }, passToggles: [] });

    const cards = renderCheck({ ...inCheck(), input: decide('PlayCardsIntoSkillCheckEvent', { kind: 'PlayCardsIntoSkillCheckEvent', playerNumber: 1, skillCards: [] }) } as unknown as GameProjection);
    expect(box()).toBeNull();
    cards.unmount();

    renderCheck({ ...inCheck(), input: decide('PlayInterruptCardEvent', { kind: 'PlayInterruptCardEvent', playerNumber: 1, cards: [], calculationsModifier: null }) } as unknown as GameProjection);
    expect(box()).toBeNull();
  });

  it('is a button whose whole label checks the box, "into" in bold', () => {
    renderCheck(inCheck());

    const label = box()!.closest('label')!;
    expect(label).toHaveClass('cf');
    expect(label.querySelector('strong')).toHaveTextContent(/^into$/);
    fireEvent.click(label.querySelector('strong')!);
    expect(box()).toBeChecked();
  });
});

describe('Auto-play cards into the skill check', () => {
  const scout = { type: 'LAUNCH_SCOUT', value: 3 };
  const order = { type: 'EXECUTIVE_ORDER', value: 2 };
  const into = (cards: unknown[]) => ({ kind: 'PlayCardsIntoSkillCheckEvent', playerNumber: 3, skillCards: cards });
  // player 2 is asked for his cards into the check, and player 3, who holds two, waits for him
  const waiting = (held: unknown[] = []) =>
    ({
      viewer: { kind: 'PlayerViewer', playerNumber: 3 },
      players: [{ number: 3, character: 'KARA_STARBUCK_THRACE', miracleTokens: 1, human: true, revealedCylon: false, infiltrating: false }],
      skillCheck: { type: 'ADMIRALS_QUARTERS' },
      input: { kind: 'WaitingFor', players: [2], action: 'PlayCardsIntoSkillCheckEvent', topic: null },
      cardsAhead: {
        player: 3,
        answers: {
          events: [into([])],
          shapes: [{ example: into([scout]), pick: { kind: 'SkillCardPick', component: 'skillCards', cards: [scout, order], min: 1, max: 2, ordered: false, minStrength: 0 } }],
        },
        cards: held,
      },
    }) as unknown as GameProjection;
  const onCardsAhead = vi.fn();
  const renderWaiting = (projection: GameProjection) =>
    render(
      <Table.Provider value={tableContext(projection, false, null)}>
        <InputPanel onMove={vi.fn()} onCardsAhead={onCardsAhead} />
      </Table.Provider>,
    );
  const open = () => screen.queryByRole('button', { name: 'Auto-play cards into the skill check' });

  beforeEach(() => {
    onCardsAhead.mockReset();
    useAutoPass.getState().reset();
    useGameStore.setState({ log: [] as never });
  });

  it("opens his turn's picker with a note, and sends his picks as his answer", () => {
    renderWaiting(waiting());

    fireEvent.click(open()!);

    expect(screen.getByText('You can pre-select the cards to play into the skill check')).toBeInTheDocument();
    // the pause line names it already
    expect(document.querySelector('.pause-line')).toHaveTextContent(/^Play cards into the skill check/);
    expect(document.querySelector('.group-title')).toBeNull();
    expect(screen.getByText('0 of 2 selected')).toHaveClass('count-off');
    fireEvent.click(screen.getByRole('button', { name: 'Launch Scout 3' }));
    expect(screen.getByText('1 of 2 selected')).toHaveClass('count-ok');
    fireEvent.click(screen.getByRole('button', { name: 'Confirm' }));
    expect(onCardsAhead).toHaveBeenCalledWith(into([scout]));
  });

  it('closes without sending', () => {
    renderWaiting(waiting());
    fireEvent.click(open()!);

    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));

    expect(open()).toBeInTheDocument();
    expect(onCardsAhead).not.toHaveBeenCalled();
  });

  it('stays while the server holds them, marked, to change or take back', () => {
    renderWaiting(waiting([scout]));

    expect(open()).toBeNull();
    expect(screen.getByRole('status')).toHaveTextContent('This card goes into the skill check for you when your turn comes.');
    expect(screen.getByRole('button', { name: 'Launch Scout 3: Will be played' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByRole('button', { name: 'Change' })).toBeDisabled();

    fireEvent.click(screen.getByRole('button', { name: 'Executive Order 2' }));
    fireEvent.click(screen.getByRole('button', { name: 'Change' }));
    expect(onCardsAhead).toHaveBeenLastCalledWith(into([scout, order]));

    fireEvent.click(screen.getByRole('button', { name: "Don't auto-play" }));
    expect(onCardsAhead).toHaveBeenLastCalledWith(null);
  });

  it('is there only while the server offers it', () => {
    renderWaiting({ ...waiting(), cardsAhead: null });

    expect(open()).toBeNull();
  });
});

describe('The pause line', () => {
  const moving = (topic: string) =>
    ({
      viewer: { kind: 'PlayerViewer', playerNumber: 1 },
      players: [
        { number: 1, character: 'KARA_STARBUCK_THRACE', location: 'HANGAR_DECK', miracleTokens: 1, human: true, revealedCylon: false, infiltrating: false },
        { number: 2, character: 'LAURA_ROSLIN', location: 'PRESIDENTS_OFFICE', miracleTokens: 1, human: true, revealedCylon: false, infiltrating: false },
      ],
      input: { kind: 'WaitingFor', players: [2], action: null, topic: { event: topic, details: { kind: topic } } },
    }) as unknown as GameProjection;
  const renderPause = (projection: GameProjection) =>
    render(
      <Table.Provider value={tableContext(projection, false, 1)}>
        <InputPanel onMove={vi.fn()} />
      </Table.Provider>,
    );
  const line = () => document.querySelector('.pause-line');

  it("names where the player stands in his Movement step, at a pin, and nowhere else", () => {
    const movement = renderPause(moving('MovementStepEvent'));

    expect(line()).toHaveTextContent(/^Move or pass · President's Office/);
    expect(line()!.querySelector('.pause-location .glyph')).toBeInTheDocument();
    movement.unmount();

    renderPause(moving('ActionStepEvent'));
    expect(line()!.querySelector('.pause-location')).toBeNull();
  });

  // styles.css lights the first span of the line: what is asked, apart from what about
  it('says what is asked in its first span, whole where a word in it is marked', () => {
    const asked = (action: string) => {
      const { unmount } = renderPause({ ...moving('ResolveCardsBeforeSkillCheckEvent'), input: { kind: 'WaitingFor', players: [2], action, topic: { event: 'ResolveCardsBeforeSkillCheckEvent', details: null } } } as unknown as GameProjection);
      const first = line()!.querySelector(':scope > span:first-child')?.textContent;
      unmount();
      return first;
    };

    expect(asked('PlayCardsIntoSkillCheckEvent')).toBe('Play cards into the skill check');
    expect(asked('DiscardSkillCardsEvent')).toBe('Discard Skill Cards');
  });

  it('names the ability the player it waits for may use, its sheet on hover', () => {
    const crisis = moving('CrisisStepEvent');
    renderPause({ ...crisis, input: { ...crisis.input, offers: [{ event: 'SecretDestinyEvent', optional: true }] } } as unknown as GameProjection);

    expect(line()).toHaveTextContent(/^May use Secret Destiny · Crisis step/);
    fireEvent.pointerEnter(within(line() as HTMLElement).getByText('Secret Destiny', { selector: '.named' }));
    expect(usePreview.getState().art?.key).toBe('Character/card/KARA_STARBUCK_THRACE');
  });
});

describe("The choice's subject", () => {
  const target = (player: number) => ({ kind: 'Single', event: { kind: 'AllyTargetEvent', playerNumber: 1, card: 'SAUL_TIGH', targetPlayerNumber: player } });
  const choosing = (turn: Record<string, unknown>, extra: Record<string, unknown> = {}) =>
    ({
      viewer: { kind: 'PlayerViewer', playerNumber: 1 },
      players: [
        { number: 1, character: 'WILLIAM_ADAMA', miracleTokens: 1, human: true, revealedCylon: false, infiltrating: false },
        { number: 2, character: 'LAURA_ROSLIN', miracleTokens: 1, human: true, revealedCylon: false, infiltrating: false },
      ],
      turn: { number: 3, currentPlayer: 1, actingPlayer: 1, crisisCards: [], ...turn },
      skillCheck: null,
      input: { kind: 'Choose', player: 1, options: [target(1), target(2)], answers: [] },
      ...extra,
    }) as unknown as GameProjection;
  const subject = (projection: GameProjection) => {
    const { container, unmount } = render(
      <Table.Provider value={tableContext(projection, false, 1)}>
        <InputPanel onMove={vi.fn()} />
      </Table.Provider>,
    );
    const shown = [...container.querySelectorAll('.choice-subject .art')].map((art) => art.getAttribute('data-art'));
    unmount();
    return shown;
  };
  const encounter = { step: 'MOVEMENT', allyEncounter: { card: 'SAUL_TIGH', token: 'ANTAGONISTIC' } };

  it('leaves out the ally the turn panel shows as the card being resolved', () => {
    expect(subject(choosing(encounter))).toEqual([]);
  });

  it('shows the ally where the turn panel does not, or shows it under another card being resolved', () => {
    expect(subject(choosing({ step: 'ACTION', allyEncounter: null }))).toEqual(['AllyCard/SAUL_TIGH']);
    // a skill check about a location lies on top of the ally
    const check = { type: 'ADMIRALS_QUARTERS' };
    expect(subject(choosing(encounter, { skillCheck: check }))).toEqual(['AllyCard/SAUL_TIGH']);
  });
});

describe("The heading's user", () => {
  const players = [
    { number: 1, character: 'KARA_STARBUCK_THRACE', miracleTokens: 1, human: true, revealedCylon: false, infiltrating: false },
    { number: 2, character: 'LAURA_ROSLIN', miracleTokens: 1, human: true, revealedCylon: false, infiltrating: false },
  ];
  const waitingFor2 = {
    viewer: { kind: 'PlayerViewer', playerNumber: 1 },
    players,
    input: { kind: 'WaitingFor', players: [2], action: 'DrawSkillCardsEvent', topic: null },
  } as unknown as GameProjection;
  const renderHeading = (projection: GameProjection, seat: 'online' | 'away' | 'bot') =>
    render(
      <Table.Provider value={tableContext(projection, false, null, { 1: 'boyan', 2: seat === 'bot' ? 'Steady Bot 1' : 'dana' }, { 1: 'online', 2: seat })}>
        <InputPanel onMove={vi.fn()} />
      </Table.Provider>,
    );
  const user = () => document.querySelector('.input-who .user');
  const note = () => screen.queryByRole('status');

  it('names who holds the seat the game waits for, after the heading', () => {
    renderHeading(waitingFor2, 'online');

    expect(screen.getByRole('heading')).toHaveTextContent('Waiting for Laura Roslin');
    expect(user()).toHaveTextContent('dana');
    expect(note()).toBeNull();
  });

  it('and in the note while he is disconnected', () => {
    renderHeading(waitingFor2, 'away');

    expect(user()).toHaveTextContent('dana');
    expect(note()).toHaveTextContent('dana (Laura Roslin) is disconnected: the game waits for them.');
  });

  it("leaves a bot's seat to its note", () => {
    renderHeading(waitingFor2, 'bot');

    expect(user()).toBeNull();
    expect(note()).toHaveTextContent('Steady Bot 1 decides for Laura Roslin.');
  });

  it('counts the players who pick at once, and notes each who is not there', () => {
    renderHeading({ ...waitingFor2, input: { ...waitingFor2.input, players: [1, 2], action: 'PickDrawEvent' } } as unknown as GameProjection, 'away');

    expect(screen.getByRole('heading')).toHaveTextContent('Waiting for 2 players');
    expect(user()).toBeNull();
    expect(note()).toHaveTextContent('dana (Laura Roslin) is disconnected: the game waits for them.');
  });

  it('is not there while the viewer is asked', () => {
    const asked = {
      ...waitingFor2,
      input: { kind: 'Decide', player: 1, action: 'DrawSkillCardsEvent', constraints: [], answers: null, topic: null, passToggles: [], pass: null },
    } as unknown as GameProjection;
    renderHeading(asked, 'online');

    expect(screen.getByRole('heading')).toHaveTextContent('Kara "Starbuck" Thrace decides');
    expect(user()).toBeNull();
  });
});

describe('the input panel of a game over', () => {
  const over = {
    viewer: { kind: 'PlayerViewer', playerNumber: 1 },
    players: [
      { number: 1, character: 'WILLIAM_ADAMA' },
      { number: 2, character: 'SHARON_BOOMER_VALERII' },
    ],
    outcome: { winner: 'CYLONS', winners: [2] },
    input: { kind: 'Over' },
  } as unknown as GameProjection;

  afterEach(() => {
    useGameStore.setState({ report: null });
    useResults.getState().hide();
  });

  it('lists the winners, then "Results" as a row of its own that opens them', () => {
    useGameStore.setState({ report: {} as never });
    render(
      <Table.Provider value={tableContext(over, false, null, { 1: 'boyan', 2: 'Bold Bot 1' })}>
        <InputPanel onMove={vi.fn()} />
      </Table.Provider>,
    );

    expect(screen.getByRole('heading')).toHaveTextContent('The game is over');
    expect([...document.querySelectorAll('.game-over .won')].map((seat) => seat.textContent)).toEqual(['Bold Bot 1Sharon "Boomer" Valerii']);
    const results = screen.getByRole('button', { name: 'Results' });
    expect(results).toHaveClass('answer-row');
    fireEvent.click(results);
    expect(useResults.getState().open).toBe(true);
  });
});
