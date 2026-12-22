import { describe, expect, it } from 'vitest';
import { responseTime, timeAgo, timeOfDay } from './clock';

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

describe('how long someone takes to respond', () => {
  it('gives the two largest units, without an empty one', () => {
    expect(responseTime(59_999)).toBe('less than a minute');
    expect(responseTime(12 * MINUTE)).toBe('12 minutes');
    expect(responseTime(61 * MINUTE)).toBe('1 hour 1 minute');
    expect(responseTime(120 * MINUTE)).toBe('2 hours');
    expect(responseTime((28 * 60 + 40) * MINUTE)).toBe('1 day 4 hours');
    expect(responseTime(48 * 60 * MINUTE)).toBe('2 days');
  });
});

describe('the time of day', () => {
  it("gives hours and minutes in the viewer's own zone", () => {
    expect(timeOfDay(new Date(2026, 11, 7, 13, 45, 30).toISOString())).toBe('13:45');
    expect(timeOfDay(new Date(2026, 11, 7, 9, 5).toISOString())).toBe('09:05');
  });
});
