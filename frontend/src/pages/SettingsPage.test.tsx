import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { usePreview } from '../art/Art';
import { RECOMMENDED } from '../input/autoPass';
import { constantLabel } from '../labels/describe';
import { abilityCharacter } from '../wire/schema';
import { SettingsPage } from './SettingsPage';

const strategic = 'SkillCardType:STRATEGIC_PLANNING';

// the defaults the server keeps, and the PUTs it got
function stubServer(defaults: Record<string, string>) {
  const saved: unknown[] = [];
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string, init?: { method?: string; body?: string }) => {
      if (path === '/api/me') {
        return new Response(JSON.stringify({ id: 'helo', name: 'Helo', settings: {} }), { status: 200 });
      }
      if (path === '/api/me/auto-pass' && init?.method === 'PUT') {
        const body = JSON.parse(init.body ?? '{}');
        saved.push(body);
        return new Response(JSON.stringify(body), { status: 200 });
      }
      if (path === '/api/me/auto-pass') {
        return new Response(JSON.stringify(defaults), { status: 200 });
      }
      if (path === '/api/me/notifications') {
        return new Response(JSON.stringify({ sound: true, push: false, email: true, pushApps: 0 }), { status: 200 });
      }
      return new Response('{}', { status: 404 });
    }),
  );
  return saved;
}

afterEach(() => {
  vi.unstubAllGlobals();
  usePreview.setState({ art: null, extra: null });
});

function renderPage(at = '/settings') {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter initialEntries={[at]}>
        <SettingsPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('the notifications in the settings', () => {
  it("stand under the name, before the auto-pass defaults, where a mail's link scrolls to", async () => {
    stubServer({});
    const scrolled: Element[] = [];
    Element.prototype.scrollIntoView = function scrollIntoView(this: Element) {
      scrolled.push(this);
    };
    renderPage('/settings#notifications');

    const panel = screen.getByRole('region', { name: 'Notifications' });
    expect(await within(panel).findByRole('radiogroup', { name: 'Sound' })).toBeInTheDocument();
    // once the page is as long as it gets
    await waitFor(() => expect(scrolled).toEqual([panel]));
    expect(screen.getByRole('radiogroup', { name: 'Strategic Planning' })).toBeInTheDocument();
    const name = screen.getByRole('textbox', { name: 'name' });
    const defaults = screen.getByRole('region', { name: 'Auto-pass defaults' });
    expect(name.compareDocumentPosition(panel)).toBe(Node.DOCUMENT_POSITION_FOLLOWING);
    expect(panel.compareDocumentPosition(defaults)).toBe(Node.DOCUMENT_POSITION_FOLLOWING);
  });
});

describe('the auto-pass defaults in the settings', () => {
  const starbuck = constantLabel('Character', abilityCharacter('SECRET_DESTINY'));

  it("list every card, and every character's abilities and Quorum Card closed until clicked, as the user set them", async () => {
    stubServer({ [strategic]: 'PASS' });
    renderPage();

    const defaults = await screen.findByRole('region', { name: 'Auto-pass defaults' });
    await within(defaults).findByRole('radiogroup', { name: 'Strategic Planning' });
    const sections = () => within(defaults).getAllByRole('region').map((region) => region.getAttribute('aria-label'));
    expect(sections()).toEqual(['Interrupt cards', 'Before a skill check', 'Character abilities', 'Quorum Cards in play']);
    const checked = within(within(defaults).getByRole('radiogroup', { name: 'Strategic Planning' })).getByRole('radio', { checked: true });
    expect(checked.closest('label')?.textContent).toBe('Pass');
    expect(within(defaults).queryByRole('radiogroup', { name: 'Secret Destiny' })).toBeNull();
    expect(within(defaults).queryByRole('radiogroup', { name: 'Assign Arbitrator' })).toBeNull();

    fireEvent.click(within(defaults).getByRole('button', { name: 'Character abilities', expanded: false }));

    expect(sections()).toContain(starbuck);
    expect(within(within(defaults).getByRole('region', { name: starbuck })).getByRole('radiogroup', { name: 'Secret Destiny' })).toBeTruthy();
    expect(within(defaults).queryByRole('radiogroup', { name: 'Assign Arbitrator' })).toBeNull();

    fireEvent.click(within(defaults).getByRole('button', { name: 'Quorum Cards in play', expanded: false }));

    expect(within(defaults).getByRole('radiogroup', { name: 'Assign Arbitrator' })).toBeTruthy();
  });

  it('offer no "Pass once", which is for a game, and "Keep first" for the tiebreak policy only', async () => {
    stubServer({});
    renderPage();
    const defaults = await screen.findByRole('region', { name: 'Auto-pass defaults' });
    await within(defaults).findByRole('radiogroup', { name: 'Strategic Planning' });
    fireEvent.click(within(defaults).getByRole('button', { name: 'Character abilities' }));
    fireEvent.click(within(defaults).getByRole('button', { name: 'Quorum Cards in play' }));

    const switches = within(defaults).getAllByRole('radiogroup');
    const policy = within(defaults).getByRole('radiogroup', { name: 'Tiebreak policy' });
    expect(within(policy).getAllByRole('radio').map((radio) => radio.closest('label')?.textContent)).toEqual(['Ask', 'Keep first']);
    const options = new Set(switches.filter((modes) => modes !== policy).flatMap((modes) => within(modes).getAllByRole('radio').map((radio) => radio.closest('label')?.textContent)));
    expect(options).toEqual(new Set(['Ask', 'Pass']));
    expect(within(defaults).queryByRole('radiogroup', { name: 'Cards into a skill check' })).toBeNull();
    expect(within(within(defaults).getByRole('group', { name: 'Strategic Planning: pass only…' })).getAllByRole('radiogroup').length).toBeGreaterThan(0);
  });

  it("set every character's abilities at once while they are closed", async () => {
    const saved = stubServer({});
    renderPage();
    const all = await screen.findByRole('radiogroup', { name: 'Character abilities: all' });

    fireEvent.click(within(all).getByRole('radio', { name: 'Pass' }));

    await waitFor(() => expect(saved).toHaveLength(1));
    const modes = saved[0] as Record<string, string>;
    expect(modes['CharacterAbility:SECRET_DESTINY']).toBe('PASS');
    expect(Object.keys(modes).every((toggle) => toggle.startsWith('CharacterAbility:'))).toBe(true);
    expect(Object.values(modes).every((mode) => mode === 'PASS')).toBe(true);
  });

  it("show a name's card on hover: the Skill Card, the character's sheet, the Quorum Card", async () => {
    stubServer({});
    renderPage();
    const defaults = await screen.findByRole('region', { name: 'Auto-pass defaults' });
    await within(defaults).findByRole('radiogroup', { name: 'Strategic Planning' });
    const hover = (name: string) => {
      fireEvent.pointerEnter(within(defaults).getByText(name, { selector: '.named' }));
      return usePreview.getState().art?.key;
    };

    expect(hover('Strategic Planning')).toMatch(/^SkillCardType\/STRATEGIC_PLANNING_\d+$/);
    fireEvent.click(within(defaults).getByRole('button', { name: 'Character abilities' }));
    expect(hover('Secret Destiny')).toBe(`Character/card/${abilityCharacter('SECRET_DESTINY')}`);
    expect(hover(starbuck)).toBe(`Character/card/${abilityCharacter('SECRET_DESTINY')}`);
    expect(hover('Assign Arbitrator')).toBe('QuorumCard/ASSIGN_ARBITRATOR');
  });

  it('replace every toggle with the recommended ones once the user confirms', async () => {
    const saved = stubServer({ [strategic]: 'PASS', 'SkillCardType:CALCULATIONS': 'PASS' });
    const confirm = vi.fn(() => false);
    vi.stubGlobal('confirm', confirm);
    renderPage();
    const recommended = await screen.findByRole('button', { name: 'Recommended defaults' });

    fireEvent.click(recommended);

    expect(confirm).toHaveBeenCalledTimes(1);
    expect(saved).toEqual([]);

    confirm.mockReturnValue(true);
    fireEvent.click(recommended);

    await waitFor(() => expect(saved).toEqual([RECOMMENDED]));
    expect(RECOMMENDED['SkillCardType:CALCULATIONS|RollKind:RAIDER_ATTACK']).toBe('PASS');
    expect(RECOMMENDED['SkillCardType:EVASIVE_MANOEUVRES|MISSED']).toBe('PASS');
    expect(RECOMMENDED['SkillCardType:STRATEGIC_PLANNING|Location:BASESTAR_BRIDGE']).toBe('PASS');
    expect(RECOMMENDED.TiebreakPolicy).toBe('KEEP_FIRST');
    expect(Object.keys(RECOMMENDED)).toHaveLength(30);
    await waitFor(() =>
      expect(within(screen.getByRole('radiogroup', { name: 'Strategic Planning' })).getByRole('radio', { checked: true }).closest('label')?.textContent).toBe('Ask'),
    );
    const raider = within(screen.getByRole('group', { name: 'Strategic Planning: pass only…' })).getByRole('radiogroup', { name: "Strategic Planning on a raider's attack" });
    expect(within(raider).getByRole('radio', { checked: true }).closest('label')?.textContent).toBe('Pass');
  });

  it('save a change at once, the other toggles with it', async () => {
    const saved = stubServer({ [strategic]: 'PASS' });
    renderPage();
    const calculations = await screen.findByRole('radiogroup', { name: 'Calculations' });

    fireEvent.click(within(calculations).getByRole('radio', { name: 'Pass' }));

    await waitFor(() => expect(saved).toEqual([{ [strategic]: 'PASS', 'SkillCardType:CALCULATIONS': 'PASS' }]));
    await waitFor(() =>
      expect(within(screen.getByRole('radiogroup', { name: 'Calculations' })).getByRole('radio', { checked: true }).closest('label')?.textContent).toBe('Pass'),
    );
  });
});
