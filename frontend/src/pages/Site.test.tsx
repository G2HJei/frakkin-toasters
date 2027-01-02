import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { Link, MemoryRouter, Route, Routes, useNavigate } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { stubPush, unstubPush } from '../test/phone';
import { Site, SiteFrame } from './Site';

// the server's answers by path: who is logged in (null: nobody) and whether the dev login is on
function stubServer(me: { id: string; name: string } | null, devLogin: boolean) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string) => {
      if (path === '/api/me') {
        return me ? new Response(JSON.stringify({ ...me, settings: {} }), { status: 200 }) : new Response('{"error":"Unauthorized"}', { status: 401 });
      }
      return new Response(JSON.stringify({ providers: [], devLogin }), { status: 200 });
    }),
  );
}

function renderSite() {
  return render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter>
        <SiteFrame>
          <p>the page</p>
        </SiteFrame>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

afterEach(() => {
  unstubPush();
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe('SiteFrame', () => {
  it('links the brand home and the pages, and offers the login to nobody logged in', async () => {
    stubServer(null, false);
    renderSite();

    expect(await screen.findByRole('link', { name: 'Log in' })).toHaveAttribute('href', '/login');
    expect(screen.getByRole('link', { name: 'Frakkin Toasters' })).toHaveAttribute('href', '/');
    for (const [name, href] of [
      ['Play', '/play'],
      ['Users', '/users'],
      ['Statistics', '/statistics'],
      ['Roadmap', '/roadmap'],
    ]) {
      expect(screen.getByRole('link', { name })).toHaveAttribute('href', href);
    }
    expect(screen.getByRole('link', { name: 'Contact' })).toHaveAttribute('href', 'https://discord.gg/Uen76Q3rN');
    // the site's own pages open in this tab, the external links in a new one
    for (const name of ['GitHub', 'Contact']) {
      expect(screen.getByRole('link', { name })).toHaveAttribute('target', '_blank');
    }
    expect(screen.getByRole('link', { name: 'Roadmap' })).not.toHaveAttribute('target');
    expect(screen.getByText('the page')).toBeInTheDocument();
  });

  it('opens the pages under the menu button, and closes them on a page, a press or the focus elsewhere and Escape', async () => {
    stubServer(null, false);
    renderSite();
    const button = screen.getByRole('button', { name: 'Menu' });
    const pages = document.getElementById(button.getAttribute('aria-controls')!)!;
    const open = () => {
      fireEvent.click(button);
      expect(button).toHaveAttribute('aria-expanded', 'true');
      expect(pages).toBeVisible();
      return within(pages);
    };
    expect(pages).not.toBeVisible();

    const links = open().getAllByRole('link');
    expect(links.map((link) => link.getAttribute('href'))).toEqual(['/play', '/users', '/statistics', '/roadmap', '/about']);
    fireEvent.click(links[3]);
    expect(pages).not.toBeVisible();
    expect(open().getByRole('link', { name: 'Roadmap' })).toHaveAttribute('aria-current', 'page');

    fireEvent.pointerDown(screen.getByText('the page'));
    expect(pages).not.toBeVisible();
    const about = open().getByRole('link', { name: 'About' });
    act(() => about.focus());
    expect(pages).toBeVisible();
    act(() => screen.getByRole('link', { name: 'GitHub' }).focus());
    expect(pages).not.toBeVisible();
    open();
    fireEvent.keyDown(document, { key: 'Escape' });
    expect(pages).not.toBeVisible();
    expect(button).toHaveAttribute('aria-expanded', 'false');
  });

  it("opens the user's menu: his own page, the settings, another user in this tab and the logout", async () => {
    stubServer({ id: 'u1', name: 'Starbuck' }, true);
    renderSite();

    const button = await screen.findByRole('button', { name: /Starbuck/ });
    expect(screen.queryByRole('link', { name: 'Log in' })).not.toBeInTheDocument();
    fireEvent.click(button);
    expect(button).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByRole('link', { name: 'Profile' })).toHaveAttribute('href', '/users/u1');
    expect(screen.getByRole('link', { name: 'Settings' })).toHaveAttribute('href', '/settings');
    expect(await screen.findByRole('button', { name: 'Another user in this tab' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Log out' })).toBeInTheDocument();

    fireEvent.keyDown(document, { key: 'Escape' });
    expect(screen.queryByRole('link', { name: 'Profile' })).not.toBeInTheDocument();
  });

  // the server removes a subscription only for its user
  it('stops the pushes to this app before it logs out', async () => {
    document.cookie = 'XSRF-TOKEN=token';
    stubServer({ id: 'u1', name: 'Starbuck' }, false);
    const push = stubPush('granted', 'BCVxsr7N');
    renderSite();
    fireEvent.click(await screen.findByRole('button', { name: /Starbuck/ }));

    fireEvent.click(screen.getByRole('button', { name: 'Log out' }));

    const changes = () =>
      vi.mocked(fetch).mock.calls.filter(([, init]) => init?.method && init.method !== 'GET').map(([path, init]) => `${init!.method} ${String(path)}`);
    await waitFor(() => expect(changes()).toEqual(['DELETE /api/me/push-subscriptions', 'POST /api/logout']));
    expect(push.subscribed).toBeNull();
  });
});

describe('Site', () => {
  it('opens a page from a link at its top, and leaves going back to the browser', async () => {
    stubServer(null, false);
    const scrollTo = vi.spyOn(window, 'scrollTo').mockImplementation(() => {});
    render(
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={['/']}>
          <Routes>
            <Route element={<Site />}>
              <Route path="/" element={<p>home</p>} />
              <Route path="/roadmap" element={<BackButton />} />
            </Route>
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>,
    );
    expect(scrollTo).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('link', { name: 'Roadmap' }));
    expect(await screen.findByRole('button', { name: 'Back' })).toBeInTheDocument();
    expect(scrollTo).toHaveBeenCalledExactlyOnceWith(0, 0);

    fireEvent.click(screen.getByRole('button', { name: 'Back' }));
    expect(await screen.findByText('home')).toBeInTheDocument();
    expect(scrollTo).toHaveBeenCalledTimes(1);
  });

  it("opens a list's next page at its top, and stays where it is as the rest of the address changes", async () => {
    stubServer(null, false);
    const scrollTo = vi.spyOn(window, 'scrollTo').mockImplementation(() => {});
    render(
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={['/']}>
          <Routes>
            <Route element={<Site />}>
              <Route
                path="/"
                element={
                  <>
                    <Link to="?page=2">Next</Link>
                    <Link to="?page=2&tab=statistics">Tab</Link>
                  </>
                }
              />
            </Route>
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>,
    );

    fireEvent.click(screen.getByRole('link', { name: 'Next' }));
    await waitFor(() => expect(scrollTo).toHaveBeenCalledExactlyOnceWith(0, 0));
    fireEvent.click(screen.getByRole('link', { name: 'Tab' }));
    expect(scrollTo).toHaveBeenCalledTimes(1);
  });
});

function BackButton() {
  const navigate = useNavigate();
  return (
    <button type="button" onClick={() => navigate(-1)}>
      Back
    </button>
  );
}
