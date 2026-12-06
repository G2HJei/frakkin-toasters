import { describe, expect, it } from 'vitest';
import { timeAgo } from './clock';

const MINUTE = 60_000;

describe('how long ago', () => {
  it('counts in the largest whole unit', () => {
    expect(timeAgo(59_999)).toBe('just now');
    expect(timeAgo(MINUTE)).toBe('1 minute ago');
    expect(timeAgo(59 * MINUTE)).toBe('59 minutes ago');
    expect(timeAgo(150 * MINUTE)).toBe('2 hours ago');
    expect(timeAgo(24 * 60 * MINUTE)).toBe('1 day ago');
    expect(timeAgo(80 * 60 * MINUTE)).toBe('3 days ago');
  });

  it('says "just now" for a time ahead of the browser\'s clock', () => {
    expect(timeAgo(-5 * MINUTE)).toBe('just now');
  });
});
