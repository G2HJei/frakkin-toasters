import { QueryClient, QueryClientProvider, useMutation } from '@tanstack/react-query';
import { act, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { GameNameDialog } from '../pages/GameNameDialog';
import { LoginPage } from '../pages/LoginPage';
import { CHECK_EVERY, useHoldReload, useReloadOnNewBuild } from './newBuild';

const page = (build: string) => `<!doctype html><html><head><meta name="frakkin-build" content="${build}"></head><body></body></html>`;

// the index.html the server serves, null while it restarts behind its proxy
let served: string | null;
let asked: number;
const reload = vi.fn();

function runs(build: string | null) {
  document.querySelector('meta[name="frakkin-build"]')?.remove();
  if (build) {
    document.head.insertAdjacentHTML('beforeend', `<meta name="frakkin-build" content="${build}">`);
  }
}

function setVisible(visible: boolean) {
  Object.defineProperty(document, 'visibilityState', { configurable: true, value: visible ? 'visible' : 'hidden' });
  document.dispatchEvent(new Event('visibilitychange'));
}

const settle = (time = 0) => act(() => vi.advanceTimersByTimeAsync(time));

function Watch({ watches, unsaved = false }: { watches?: boolean; unsaved?: boolean }) {
  useReloadOnNewBuild(watches, reload);
  useHoldReload(unsaved);
  return null;
}

const inApp = (children: React.ReactNode) => (
  <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
    <MemoryRouter>{children}</MemoryRouter>
  </QueryClientProvider>
);

beforeEach(() => {
  vi.useFakeTimers();
  window.sessionStorage.clear();
  runs('b1');
  served = page('b1');
  asked = 0;
  reload.mockClear();
  vi.stubGlobal(
    'fetch',
    vi.fn(async (path: string) => {
      if (path === '/index.html') {
        asked += 1;
        return served === null ? new Response('<html>Bad Gateway</html>', { status: 502 }) : new Response(served, { status: 200 });
      }
      if (path === '/api/login/providers') {
        return new Response(JSON.stringify({ providers: [], devLogin: false, email: true }), { status: 200 });
      }
      return new Response(path === '/api/me' ? '{"error":"Unauthorized"}' : '', { status: path === '/api/me' ? 401 : 200 });
    }),
  );
});

afterEach(() => {
  runs(null);
  delete (document as { visibilityState?: unknown }).visibilityState;
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('a page while the server gets a new build', () => {
  it('reloads by itself once the server serves it, not while it restarts', async () => {
    render(inApp(<Watch />));
    await settle(CHECK_EVERY);
    expect(reload).not.toHaveBeenCalled();

    served = null;
    await settle(CHECK_EVERY);
    expect(reload).not.toHaveBeenCalled();

    served = page('b2');
    await settle(CHECK_EVERY);
    expect(reload).toHaveBeenCalledTimes(1);
  });

  it('reloads as it opens when the browser restored an earlier build from its cache', async () => {
    served = page('b2');
    render(inApp(<Watch />));
    await settle();
    expect(reload).toHaveBeenCalledTimes(1);
  });

  it('asks nothing in a hidden tab, and at once when the user comes back to it', async () => {
    render(inApp(<Watch />));
    await settle();
    setVisible(false);
    served = page('b2');
    const before = asked;
    await settle(10 * CHECK_EVERY);
    expect(asked).toBe(before);
    expect(reload).not.toHaveBeenCalled();

    setVisible(true);
    await settle();
    expect(reload).toHaveBeenCalledTimes(1);
  });

  it('reloads once when the reload brings the same build again', async () => {
    served = page('b2');
    const first = render(inApp(<Watch />));
    await settle();
    first.unmount();

    render(inApp(<Watch />));
    await settle(3 * CHECK_EVERY);
    expect(reload).toHaveBeenCalledTimes(1);
  });

  it('never asks from the dev server, which stamps no build, nor while the game socket watches', async () => {
    render(inApp(<Watch watches={false} />));
    runs(null);
    render(inApp(<Watch />));
    await settle(CHECK_EVERY);
    expect(asked).toBe(0);
  });

  it('waits for what is unsaved, and asks anew after', async () => {
    const { rerender } = render(inApp(<Watch unsaved />));
    served = page('b2');
    await settle(CHECK_EVERY);
    expect(reload).not.toHaveBeenCalled();

    // it restarts again just then: a reload would find no server
    served = null;
    rerender(inApp(<Watch />));
    await settle();
    expect(reload).not.toHaveBeenCalled();

    served = page('b2');
    await settle(CHECK_EVERY);
    expect(reload).toHaveBeenCalledTimes(1);
  });

  it('keeps what the user starts to write while the answer is on its way', async () => {
    let answer: (response: Response) => void = () => {};
    vi.stubGlobal('fetch', vi.fn(() => new Promise<Response>((resolve) => (answer = resolve))));
    const { rerender } = render(inApp(<Watch />));
    rerender(inApp(<Watch unsaved />));
    answer(new Response(page('b2'), { status: 200 }));
    await settle();
    expect(reload).not.toHaveBeenCalled();
  });

  it('waits for a change on its way to the server', async () => {
    let done: () => void = () => {};
    function Save() {
      const save = useMutation({ mutationFn: () => new Promise<void>((resolve) => (done = resolve)) });
      return <button onClick={() => save.mutate()}>Save</button>;
    }
    render(
      inApp(
        <>
          <Watch />
          <Save />
        </>,
      ),
    );
    await settle();
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));
    served = page('b2');
    await settle(CHECK_EVERY);
    expect(reload).not.toHaveBeenCalled();

    done();
    await settle();
    expect(reload).toHaveBeenCalledTimes(1);
  });

  it('waits while a game is being named', async () => {
    const dialog = <GameNameDialog title="Host a game" action="Host" pending={false} error={null} onSubmit={() => {}} onClose={() => {}} />;
    const { rerender } = render(inApp([<Watch key="watch" />, <div key="dialog">{dialog}</div>]));
    served = page('b2');
    await settle(CHECK_EVERY);
    expect(reload).not.toHaveBeenCalled();

    rerender(inApp([<Watch key="watch" />]));
    await settle();
    expect(reload).toHaveBeenCalledTimes(1);
  });

  it('keeps the login waiting for its code when the user comes back from the mail', async () => {
    render(
      inApp(
        <>
          <Watch />
          <LoginPage />
        </>,
      ),
    );
    await settle();
    fireEvent.change(screen.getByLabelText('email'), { target: { value: 'kara@example.com' } });
    fireEvent.click(screen.getByRole('button', { name: 'Email me a code' }));
    await settle();
    expect(screen.getByLabelText('code')).toBeInTheDocument();

    setVisible(false);
    served = page('b2');
    setVisible(true);
    await settle(CHECK_EVERY);
    expect(reload).not.toHaveBeenCalled();
    expect(screen.getByLabelText('code')).toBeInTheDocument();
  });
});
