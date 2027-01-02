import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { RECOMMENDED } from '../input/autoPass';
import { constantLabel } from '../labels/describe';
import { abilityCharacter } from '../wire/schema';
import { SettingsPage } from './SettingsPage';

const strategic = 'SkillCardType:STRATEGIC_PLANNING';

// the defaults the server keeps, and the PUTs it got; `linked`: the providers that log him in, of Google and Discord
function stubServer(defaults: Record<string, string>, linked: string[] = []) {
  const saved: unknown[] = [];
  let me = { id: 'helo', name: 'Helo', settings: {} };
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string, init?: { method?: string; body?: string }) => {
      if (path === '/api/me') {
        if (init?.method === 'PUT') {
          const { name } = JSON.parse(init.body ?? '{}');
          me = { ...me, name: name.trim() };
        }
        return new Response(JSON.stringify(me), { status: 200 });
      }
      if (path === '/api/me/auto-pass' && init?.method === 'PUT') {
        const body = JSON.parse(init.body ?? '{}');
        saved.push(body);
        return new Response(JSON.stringify(body), { status: 200 });
      }
      if (path === '/api/me/auto-pass') {
        return new Response(JSON.stringify(defaults), { status: 200 });
      }
      if (path === '/api/login/providers') {
        return new Response(JSON.stringify({ providers: ['google', 'discord'], devLogin: false, email: true }), { status: 200 });
      }
      if (path === '/api/me/logins') {
        return init?.method === 'POST' ? new Response(null, { status: 204 }) : new Response(JSON.stringify(linked), { status: 200 });
      }
      if (path === '/api/me/notifications') {
        return new Response(JSON.stringify({ sound: true, push: false, email: true, pushApps: 0 }), { status: 200 });
      }
      return new Response('{}', { status: 404 });
    }),
  );
  return saved;
}

afterEach(() => vi.unstubAllGlobals());

function renderPage(at = '/settings') {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter initialEntries={[at]}>
        <SettingsPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('the name in the settings', () => {
  it('is saved by a button that is there only while it differs from the saved one', async () => {
    document.cookie = 'XSRF-TOKEN=token';
    stubServer({});
    renderPage();
    const name = await screen.findByRole('textbox', { name: 'Name' });
    await waitFor(() => expect(name).toHaveValue('Helo'));
    const save = () => screen.queryByRole('button', { name: 'Save' });
    expect(save()).toBeNull();

    fireEvent.change(name, { target: { value: 'Karl' } });
    expect(save()).toBeEnabled();
    fireEvent.change(name, { target: { value: 'Helo' } });
    expect(save()).toBeNull();
    expect(screen.queryByText('Saved.')).toBeNull();

    fireEvent.change(name, { target: { value: ' ' } });
    expect(save()).toBeDisabled();

    fireEvent.change(name, { target: { value: 'Karl' } });
    fireEvent.click(save()!);
    expect(await screen.findByText('Saved.')).toBeInTheDocument();
    expect(save()).toBeNull();
    expect(name).toHaveValue('Karl');

    fireEvent.change(name, { target: { value: 'Karl Agathon' } });
    expect(save()).toBeEnabled();
    expect(screen.queryByText('Saved.')).toBeNull();
  });
});

describe('the logins in the settings', () => {
  const posts = () => vi.mocked(fetch).mock.calls.filter(([, init]) => init?.method === 'POST').map(([path]) => path);

  it("link a provider that doesn't log the user in yet, once the server knows that he asked", async () => {
    document.cookie = 'XSRF-TOKEN=token';
    stubServer({}, ['google']);
    const assign = vi.fn(() => expect(posts()).toEqual(['/api/me/logins']));
    vi.stubGlobal('location', { ...window.location, assign });
    renderPage();
    const logins = await screen.findByRole('region', { name: 'Logins' });

    expect(await within(logins).findByRole('group', { name: 'Google' })).toHaveTextContent('Linked');
    expect(within(logins).queryByRole('button', { name: 'Link Google' })).toBeNull();
    fireEvent.click(within(logins).getByRole('button', { name: 'Link Discord' }));

    await waitFor(() => expect(assign).toHaveBeenCalledExactlyOnceWith('/oauth2/authorization/discord'));
  });

  it("say why an account wasn't linked", async () => {
    stubServer({});
    renderPage('/settings?error=taken');

    expect(await screen.findByText(/logs in another user here/)).toBeInTheDocument();
  });
});

describe('the notifications in the settings', () => {
  it("are where a mail's link scrolls to", async () => {
    stubServer({});
    const scrolled: Element[] = [];
    Element.prototype.scrollIntoView = function scrollIntoView(this: Element) {
      scrolled.push(this);
    };
    renderPage('/settings#notifications');

    const panel = screen.getByRole('region', { name: 'Notifications' });
    expect(await within(panel).findByRole('checkbox', { name: 'Sound' })).toBeInTheDocument();
    // once the page is as long as it gets
    await waitFor(() => expect(scrolled).toEqual([panel]));
    expect(screen.getByRole('switch', { name: 'Strategic Planning' })).toBeInTheDocument();
  });
});

describe('the auto-pass defaults in the settings', () => {
  const starbuck = constantLabel('Character', abilityCharacter('SECRET_DESTINY'));

  it('tell apart the characters of one name', async () => {
    stubServer({});
    const errors = vi.spyOn(console, 'error').mockImplementation(() => {});
    renderPage();

    await screen.findByRole('switch', { name: 'Strategic Planning' });
    expect(screen.getAllByRole('region', { name: 'Tom Zarek', hidden: true })).toHaveLength(2);
    expect(errors).not.toHaveBeenCalled();
    errors.mockRestore();
  });

  it("list every card, and every character's abilities and Quorum Card closed until clicked, as the user set them", async () => {
    stubServer({ [strategic]: 'PASS' });
    renderPage();

    const defaults = await screen.findByRole('region', { name: 'Auto-pass defaults' });
    const planning = await within(defaults).findByRole('switch', { name: 'Strategic Planning' });
    const sections = () => within(defaults).getAllByRole('region').map((region) => region.getAttribute('aria-label'));
    expect(sections()).toEqual(['Interrupt cards', 'Before a skill check', 'Character abilities', 'Quorum Cards in play']);
    expect(planning).toBeChecked();
    expect(planning).toHaveTextContent('Pass');
    expect(within(defaults).queryByRole('switch', { name: 'Secret Destiny' })).toBeNull();
    expect(within(defaults).queryByRole('switch', { name: 'Assign Arbitrator' })).toBeNull();

    fireEvent.click(within(defaults).getByRole('button', { name: 'Character abilities', expanded: false }));

    expect(sections()).toContain(starbuck);
    expect(within(within(defaults).getByRole('region', { name: starbuck })).getByRole('switch', { name: 'Secret Destiny' })).toBeTruthy();
    expect(within(defaults).queryByRole('switch', { name: 'Assign Arbitrator' })).toBeNull();

    fireEvent.click(within(defaults).getByRole('button', { name: 'Quorum Cards in play', expanded: false }));

    expect(within(defaults).getByRole('switch', { name: 'Assign Arbitrator' })).toBeTruthy();
  });

  it('ask, or pass, or keep the first for the tiebreak policy, without the cards into a skill check', async () => {
    stubServer(RECOMMENDED as Record<string, string>);
    renderPage();
    const defaults = await screen.findByRole('region', { name: 'Auto-pass defaults' });
    const policy = await within(defaults).findByRole('switch', { name: 'Tiebreak policy' });

    expect(policy).toHaveTextContent('Keep first');
    const others = within(defaults).getAllByRole('switch').filter((one) => one !== policy);
    expect(new Set(others.map((one) => one.textContent))).toEqual(new Set(['Ask', 'Pass']));
    expect(within(defaults).queryByRole('switch', { name: 'Cards into a skill check' })).toBeNull();
    expect(within(within(defaults).getByRole('group', { name: 'Strategic Planning: pass only…' })).getAllByRole('switch').length).toBeGreaterThan(0);
  });

  it("set every character's abilities at once while they are closed", async () => {
    const saved = stubServer({});
    renderPage();
    const all = await screen.findByRole('checkbox', { name: 'Character abilities: all' });

    fireEvent.click(all);

    await waitFor(() => expect(saved).toHaveLength(1));
    const modes = saved[0] as Record<string, string>;
    expect(modes['CharacterAbility:SECRET_DESTINY']).toBe('PASS');
    expect(Object.keys(modes).every((toggle) => toggle.startsWith('CharacterAbility:'))).toBe(true);
    expect(Object.values(modes).every((mode) => mode === 'PASS')).toBe(true);
  });

  it("say what all of a character's abilities do, and leave the box for every character's blank while they differ", async () => {
    stubServer({ 'CharacterAbility:SECRET_DESTINY': 'PASS' });
    renderPage();
    const all = await screen.findByRole('checkbox', { name: 'Character abilities: all' });
    fireEvent.click(screen.getByRole('button', { name: 'Character abilities' }));

    expect(screen.getByRole('checkbox', { name: `${starbuck}: all` })).toHaveTextContent('Pass');
    expect(all.textContent?.trim()).toBe('');
    expect(all).toBePartiallyChecked();
    expect(screen.getByRole('checkbox', { name: 'Quorum Cards in play: all' })).toHaveTextContent('Ask');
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
    await waitFor(() => expect(screen.getByRole('switch', { name: 'Strategic Planning' })).toHaveTextContent('Ask'));
    const raider = within(screen.getByRole('group', { name: 'Strategic Planning: pass only…' })).getByRole('switch', { name: "Strategic Planning on a raider's attack" });
    expect(raider).toHaveTextContent('Pass');
  });

  it('save a change at once, the other toggles with it', async () => {
    const saved = stubServer({ [strategic]: 'PASS' });
    renderPage();
    const calculations = await screen.findByRole('switch', { name: 'Calculations' });

    fireEvent.click(calculations);

    await waitFor(() => expect(saved).toEqual([{ [strategic]: 'PASS', 'SkillCardType:CALCULATIONS': 'PASS' }]));
    await waitFor(() => expect(screen.getByRole('switch', { name: 'Calculations' })).toHaveTextContent('Pass'));
  });
});
