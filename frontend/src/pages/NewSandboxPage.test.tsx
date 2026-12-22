import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { DEFAULT_OPTIONS } from '../labels/gameOptions';
import { NewSandboxPage } from './NewSandboxPage';

const imports = () => vi.mocked(fetch).mock.calls.filter(([path]) => String(path).startsWith('/api/sandbox/import'));

function importFile(text: () => Promise<string>) {
  vi.stubGlobal('fetch', vi.fn((path: string) =>
    Promise.resolve(new Response(path.startsWith('/api/sandbox/import') ? '{"id":"g1"}' : 'null', { status: 200 }))));
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter initialEntries={['/sandbox/new']}>
        <Routes>
          <Route path="/sandbox/new" element={<NewSandboxPage />} />
          <Route path="/games/g1" element="the imported sandbox" />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
  // jsdom's File has no text()
  const file = Object.assign(new File([], 'journal.json'), { text });
  fireEvent.change(screen.getByLabelText('journal file'), { target: { files: [file] } });
}

afterEach(() => vi.unstubAllGlobals());

describe('a new sandbox', () => {
  it('starts with the options picked', async () => {
    vi.stubGlobal('fetch', vi.fn((path: string) => Promise.resolve(new Response(path === '/api/sandbox' ? '{"id":"g1"}' : 'null', { status: 200 }))));
    render(
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={['/sandbox/new']}>
          <Routes>
            <Route path="/sandbox/new" element={<NewSandboxPage />} />
            <Route path="/games/g1" element="the new sandbox" />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>,
    );

    fireEvent.click(screen.getByLabelText('Balanced Motives'));
    fireEvent.click(screen.getByRole('button', { name: 'Start the sandbox' }));

    expect(await screen.findByText('the new sandbox')).toBeInTheDocument();
    const [, init] = vi.mocked(fetch).mock.calls.find(([path]) => path === '/api/sandbox') ?? [];
    expect(JSON.parse(String(init?.body)).options).toEqual({ ...DEFAULT_OPTIONS, balancedMotives: true });
  });
});

describe('the import of a journal', () => {
  it('sends the file as it is and opens its sandbox', async () => {
    importFile(() => Promise.resolve('{"facts":[]}'));

    expect(await screen.findByText('the imported sandbox')).toBeInTheDocument();
    expect(imports().map(([, init]) => init?.body)).toEqual(['{"facts":[]}']);
  });

  it("says why when the browser can't read the file", async () => {
    importFile(() => Promise.reject(new Error('The file could not be read')));

    expect(await screen.findByText('The file could not be read')).toBeInTheDocument();
    expect(imports()).toHaveLength(0);
  });
});
