import { describe, expect, it } from 'vitest';
import { practiceName } from './practiceName';

describe('practiceName', () => {
  it('names the user and a character of the series', () => {
    expect(practiceName('Boyan', () => 0)).toBe("Boyan's practice with Caprica Six");
    expect(practiceName('Boyan', () => 0.999)).toMatch(/^Boyan's practice with \S/);
  });

  it('keeps to the 60 characters of a game name', () => {
    expect(practiceName('x'.repeat(50), () => 0)).toHaveLength(60);
  });
});
