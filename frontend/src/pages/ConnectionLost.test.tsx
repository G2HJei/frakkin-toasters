import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router';
import { describe, expect, it, vi } from 'vitest';
import { ConnectionLost, ServerLost } from './ConnectionLost';

describe('the dialog over a page whose connection is down', () => {
  it('says why, and connects again or leads back to the games', () => {
    const onReconnect = vi.fn();
    render(
      <MemoryRouter>
        <ConnectionLost connection="disconnected" onReconnect={onReconnect} />
      </MemoryRouter>,
    );

    const dialog = screen.getByRole('dialog', { name: 'Disconnected' });
    expect(dialog).toHaveTextContent("trying again didn't bring it back");
    expect(screen.getByRole('link', { name: 'Back to the games' })).toHaveAttribute('href', '/play');

    screen.getByRole('button', { name: 'Reconnect' }).click();
    expect(onReconnect).toHaveBeenCalledOnce();
  });

  it('leads home from a page that needs the server to open', () => {
    render(
      <MemoryRouter>
        <ServerLost onReconnect={() => {}} />
      </MemoryRouter>,
    );

    expect(screen.getByRole('dialog', { name: 'Disconnected' })).toHaveTextContent("The server doesn't answer");
    expect(screen.getByRole('link', { name: 'Back to the home page' })).toHaveAttribute('href', '/');
  });

  it("doesn't close on Escape", () => {
    render(
      <MemoryRouter>
        <ConnectionLost connection="idle" onReconnect={() => {}} />
      </MemoryRouter>,
    );
    const dialog = screen.getByRole('dialog', { name: 'Disconnected while away' });

    expect(fireEvent(dialog, new Event('cancel', { cancelable: true }))).toBe(false);
  });

  it('connects here when the game is open in another tab', () => {
    render(
      <MemoryRouter>
        <ConnectionLost connection="replaced" onReconnect={() => {}} />
      </MemoryRouter>,
    );

    expect(screen.getByRole('button', { name: 'Connect here' })).toBeInTheDocument();
  });
});
