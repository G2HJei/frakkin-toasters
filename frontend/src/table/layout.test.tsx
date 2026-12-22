import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it } from 'vitest';
import { fits, LayoutSwitch, layoutOf, spaceOf, useLayoutChoice, type LayoutChoice } from './layout';

beforeEach(() => {
  window.localStorage.clear();
  useLayoutChoice.setState({ choice: 'AUTO' });
});

describe('spaceOf', () => {
  // a board as high as each screen leaves 1276px, 1066px, 822px and 658px of its width
  it('measures the width a board as high as the screen leaves', () => {
    expect(spaceOf(2400, 1300)).toBe(3);
    expect(spaceOf(1887, 950)).toBe(2);
    expect(spaceOf(1600, 900)).toBe(1);
    expect(spaceOf(1280, 720)).toBe(0);
  });
});

describe('layoutOf', () => {
  it('gives the log a column of its own where it has room to grow, then the sides, then one panel at a time', () => {
    expect(layoutOf('AUTO', 3)).toBe('wide');
    expect(layoutOf('AUTO', 2)).toBe('sides');
    expect(layoutOf('AUTO', 1)).toBe('sides');
    expect(layoutOf('AUTO', 0)).toBe('mobile');
  });

  it('takes the chosen layout where the screen has room for it', () => {
    expect(layoutOf('WIDE', 2)).toBe('wide');
    expect(layoutOf('SIDES', 3)).toBe('sides');
    expect(layoutOf('ZOOM_BOARD', 1)).toBe('zoom-board');
    expect(layoutOf('MOBILE', 3)).toBe('mobile');
    expect(layoutOf('STACKED', 3)).toBe('stacked');
    expect(layoutOf('STACKED', 0)).toBe('stacked');
  });

  it('lays out as Auto where the chosen layout would make the board narrower', () => {
    expect(layoutOf('WIDE', 1)).toBe('sides');
    expect(layoutOf('SIDES', 0)).toBe('mobile');
    expect(layoutOf('ZOOM_BOARD', 0)).toBe('mobile');
  });

  it('always has room for Auto, the mobile and the stacked layout', () => {
    const always: LayoutChoice[] = ['AUTO', 'MOBILE', 'STACKED'];
    expect(always.every((choice) => fits(choice, 0))).toBe(true);
  });
});

describe('LayoutSwitch', () => {
  // jsdom's screen is 1024 by 768: no room beside a board as high as it
  it('offers only the layouts the screen has room for, and keeps the one picked in this browser', () => {
    render(<LayoutSwitch />);
    const layout = within(screen.getByRole('radiogroup', { name: 'Layout' }));

    expect(layout.getByRole('radio', { name: 'Auto' })).toBeChecked();
    for (const name of ['Wide', 'Sides', 'Zoom board']) {
      expect(layout.getByRole('radio', { name })).toBeDisabled();
    }
    fireEvent.click(layout.getByRole('radio', { name: 'Mobile' }));

    expect(layout.getByRole('radio', { name: 'Mobile' })).toBeChecked();
    expect(useLayoutChoice.getState().choice).toBe('MOBILE');
    expect(window.localStorage.getItem('frakkin:layout')).toBe('MOBILE');

    fireEvent.click(layout.getByRole('radio', { name: 'Stacked' }));

    expect(layout.getByRole('radio', { name: 'Stacked' })).toBeChecked();
    expect(useLayoutChoice.getState().choice).toBe('STACKED');
    expect(window.localStorage.getItem('frakkin:layout')).toBe('STACKED');
  });

  it('says what the chosen layout does, or that the screen has no room for it', () => {
    render(<LayoutSwitch />);
    const layout = screen.getByRole('radiogroup', { name: 'Layout' });

    expect(layout).toHaveAccessibleDescription('Picks the layout that fits your screen');
    fireEvent.click(within(layout).getByRole('radio', { name: 'Stacked' }));
    expect(layout).toHaveAccessibleDescription('The board across the screen, the panels under it');
    // picked on a wider screen
    act(() => useLayoutChoice.setState({ choice: 'WIDE' }));
    expect(layout).toHaveAccessibleDescription(/^No room for it on this screen/);
  });
});
