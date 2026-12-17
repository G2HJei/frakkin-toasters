import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { traumaTokenParts } from '../labels/describe';
import { partIcon, Words } from './Words';

const CONTEXT = { playerName: String, iconOf: partIcon };

describe('Words', () => {
  it('names the pictures of trauma tokens, each kind as often as it comes, and counts the backs', () => {
    render(<Words parts={traumaTokenParts(['ANTAGONISTIC', null, 'BENEVOLENT', null, 'ANTAGONISTIC'], CONTEXT)} />);

    expect(screen.getAllByRole('img').map((img) => img.getAttribute('alt'))).toEqual(['Benevolent trauma token', 'Antagonistic trauma token', 'Antagonistic trauma token', 'Face-down trauma tokens']);
    expect(document.querySelector('.counted-icon')).toHaveTextContent('2×');
  });

  it('hides a picture its words name from a screen reader', () => {
    render(<Words parts={[{ text: 'a trauma token', icon: partIcon('Token', 'TRAUMA') }]} />);

    expect(screen.queryByRole('img')).toBeNull();
    expect(document.querySelector('img')).toHaveAttribute('data-icon', 'Back/TRAUMA');
  });
});
