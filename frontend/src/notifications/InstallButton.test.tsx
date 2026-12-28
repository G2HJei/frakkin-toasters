import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { openOn, unstubPush } from '../test/phone';
import { useInstall } from './install';
import { InstallButton } from './InstallButton';

const button = () => screen.queryByRole('button', { name: 'Install the mobile app' });
// what the button opens by itself, without a browser's dialog
const opened = () => document.getElementById(button()?.getAttribute('popovertarget') ?? '');
const tap = () => act(async () => void fireEvent.click(button()!));

beforeEach(() => useInstall.setState({ prompt: null, failed: false, installed: false }));

afterEach(() => {
  unstubPush();
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe('the button that installs the mobile app', () => {
  it('points a computer to the phone, though its browser could install the site, or did', () => {
    openOn('computer');
    const prompt = vi.fn();
    useInstall.setState({ prompt: Object.assign(new Event('beforeinstallprompt'), { prompt }), installed: true });
    render(<InstallButton />);

    expect(opened()).toHaveTextContent(`Open ${window.location.host}/play on your phone or tablet`);
    fireEvent.click(button()!);
    expect(prompt).not.toHaveBeenCalled();
  });

  it("tells the way through the menus in a phone's browser without a dialog", () => {
    openOn('iphone');
    render(<InstallButton />);

    expect(opened()).toHaveTextContent('To install it: Share › Add to Home Screen. Then open it from your home screen');
  });

  it("opens the phone's own dialog, and is gone once the app is installed", async () => {
    openOn('android');
    const prompt = vi.fn(() => Promise.resolve({ outcome: 'accepted' as const }));
    useInstall.setState({ prompt: Object.assign(new Event('beforeinstallprompt'), { prompt }) });
    render(<InstallButton />);
    expect(opened()).toBeNull();

    await tap();

    expect(prompt).toHaveBeenCalledTimes(1);
    act(() => useInstall.setState({ installed: true }));
    expect(button()).toBeNull();
  });

  it('shows the way through the menus once the dialog fails, not when the user dismisses it', async () => {
    openOn('android');
    const show = vi.fn();
    Object.defineProperty(HTMLElement.prototype, 'showPopover', { configurable: true, value: show });
    const install = vi.fn((): Promise<unknown> => Promise.reject(new DOMException('dismissed', 'AbortError')));
    Object.defineProperty(navigator, 'install', { configurable: true, value: install });
    render(<InstallButton />);

    await tap();
    expect(show).not.toHaveBeenCalled();

    install.mockImplementationOnce(() => Promise.reject(new DOMException('no id', 'DataError')));
    let toggles = true;
    await act(async () => void (toggles = fireEvent.click(button()!)));
    expect(show).toHaveBeenCalledTimes(1);
    expect(toggles).toBe(false); // the same click doesn't close them again
    expect(opened()).toHaveTextContent('⋮ › Add to Home screen › Install');
    delete (HTMLElement.prototype as { showPopover?: unknown }).showPopover;
  });

  it('is not in the app, nor in a phone’s browser that finds the app there', async () => {
    openOn('iphoneApp', true);
    render(<InstallButton />);
    expect(button()).toBeNull();

    openOn('android');
    Object.defineProperty(navigator, 'getInstalledRelatedApps', { configurable: true, value: () => Promise.resolve([{ platform: 'webapp' }]) });
    await act(async () => void render(<InstallButton />));
    expect(button()).toBeNull();
  });
});
