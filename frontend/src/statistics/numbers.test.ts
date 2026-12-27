import { describe, expect, it } from 'vitest';
import { average, numbers, percent } from './numbers';

describe('numbers', () => {
  it('adds a count up, or divides it by the games it is of', () => {
    expect(numbers(false, 4).count(1230)).toBe('1,230');
    expect(numbers(true, 4).count(10)).toBe('2.5');
    expect(numbers(true, 4).count(10, 10)).toBe('1.0');
  });

  it('tells how many games of the whole, or their percentage', () => {
    expect(numbers(false, 4).share(1, 8)).toBe('1');
    expect(numbers(true, 4).share(1, 8)).toBe('13%');
  });

  it('never rounds what there is to nothing', () => {
    expect(average(1, 1000)).toBe('<0.01');
    expect(percent(1, 1000)).toBe('<1%');
    expect(average(0, 0)).toBe('0');
    expect(percent(0, 0)).toBe('0%');
  });
});
