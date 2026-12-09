import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { constantLabel } from '../labels/describe';
import { abilityCharacter } from '../wire/schema';
import { ProfilePage } from './ProfilePage';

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
      return new Response('{}', { status: 404 });
    }),
  );
  return saved;
}

afterEach(() => vi.unstubAllGlobals());

function renderPage() {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <ProfilePage />
    </QueryClientProvider>,
  );
}

describe('the auto-pass defaults on the profile', () => {
  it("list every card and every character's abilities, as the user set them", async () => {
    stubServer({ [strategic]: 'PASS' });
    renderPage();

    const defaults = await screen.findByRole('region', { name: 'Auto-pass defaults' });
    await within(defaults).findByRole('radiogroup', { name: 'Strategic Planning' });
    const sections = within(defaults).getAllByRole('region').map((region) => region.getAttribute('aria-label'));
    expect(sections.slice(0, 2)).toEqual(['Interrupt cards', 'Before a skill check']);
    expect(sections).toContain(constantLabel('Character', abilityCharacter('SECRET_DESTINY')));
    expect(sections.at(-1)).toBe('Quorum Cards in play');
    const checked = within(within(defaults).getByRole('radiogroup', { name: 'Strategic Planning' })).getByRole('radio', { checked: true });
    expect(checked.closest('label')?.textContent).toBe('Pass');
  });

  it('save a change at once, the other toggles with it', async () => {
    const saved = stubServer({ [strategic]: 'PASS' });
    renderPage();
    const calculations = await screen.findByRole('radiogroup', { name: 'Calculations' });

    fireEvent.click(within(calculations).getByRole('radio', { name: 'Pass once' }));

    await waitFor(() => expect(saved).toEqual([{ [strategic]: 'PASS', 'SkillCardType:CALCULATIONS': 'PASS_ONCE' }]));
    await waitFor(() =>
      expect(within(screen.getByRole('radiogroup', { name: 'Calculations' })).getByRole('radio', { checked: true }).closest('label')?.textContent).toBe('Pass once'),
    );
  });
});
