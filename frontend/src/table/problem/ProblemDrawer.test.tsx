import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { ProblemDrawer, useProblem } from './ProblemDrawer';

afterEach(() => {
  useProblem.getState().hide();
});

describe('ProblemDrawer', () => {
  it('opens, sends the words over the game\'s socket, and thanks once the server stored them', () => {
    const send = vi.fn(() => true);
    render(<ProblemDrawer send={send} />);

    expect(screen.queryByLabelText('problem')).toBeNull();
    act(() => useProblem.getState().show());
    const field = screen.getByLabelText('problem');
    expect(field).toHaveAttribute('maxLength', '1000');
    fireEvent.change(field, { target: { value: 'The die rolled twice' } });
    fireEvent.click(screen.getByRole('button', { name: 'Send' }));

    expect(send).toHaveBeenCalledWith('The die rolled twice');
    expect(screen.getByRole('button', { name: 'Send' })).toBeDisabled();
    act(() => useProblem.getState().receive({ type: 'problemReported', id: 1 }));
    expect(screen.getByRole('status')).toHaveTextContent('Thank you');
  });

  it('says why the server refused the report', () => {
    render(<ProblemDrawer send={() => true} />);
    act(() => useProblem.getState().show());
    fireEvent.change(screen.getByLabelText('problem'), { target: { value: 'Again' } });
    fireEvent.click(screen.getByRole('button', { name: 'Send' }));

    act(() => useProblem.getState().receive({ type: 'problemRefused', message: 'You reported 20 problems in this game already' }));

    expect(screen.getByText('You reported 20 problems in this game already')).toBeVisible();
    expect(screen.getByRole('button', { name: 'Send' })).toBeEnabled();
  });
});
