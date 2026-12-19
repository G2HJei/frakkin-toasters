import { describe, expect, it } from 'vitest';
import { NO_CHANGES, type Changes } from './changes';
import type { FlyingCard } from './flights';
import { lengthOf } from './lengths';
import type { LogLine } from './log/story';
import type { Beat } from './playback';

const tells = (letters: number, fields: Partial<LogLine> = {}) => ({ words: [{ text: 'x'.repeat(letters) }], ...fields }) as LogLine;
const beat = (line: LogLine | null, cards: FlyingCard[] = [], besides: string[] = []) => ({ line, cards, besides }) as unknown as Beat;
const card = (key: string | null, at: string) => ({ face: key && { key }, to: { at } }) as unknown as FlyingCard;
const changes = (fields: Partial<Changes>): Changes => ({ ...NO_CHANGES, ...fields });

describe('lengthOf', () => {
  it('gives a line time for its words, up to a longest', () => {
    expect(lengthOf(beat(tells(0)))).toBe(700);
    expect(lengthOf(beat(tells(40)))).toBe(1180);
    expect(lengthOf(beat(tells(300)))).toBe(1600);
  });

  it('waits until the pieces have arrived, and then for what floats up or pulses', () => {
    expect(lengthOf(beat(tells(10)), 1600)).toBe(1800);
    expect(lengthOf(beat(tells(10)), 0, changes({ resources: [{ resource: 'fuel', delta: -1 }] }))).toBe(1600);
    expect(lengthOf(beat(tells(10)), 1600, changes({ damaged: ['ARMORY'] }))).toBe(3200);
  });

  it('gives a second more to read a die, a card the turn resolves and the cards of a skill check', () => {
    expect(lengthOf(beat(tells(0)), 0, changes({ rolled: true }))).toBe(1700);
    expect(lengthOf(beat(tells(0), [card('CrisisCard/WATER_SABOTAGED', 'crisis')]), 1800)).toBe(3000);
    expect(lengthOf(beat(tells(0), [card('DestinationCard/TYLIUM_PLANET', 'distance')]), 1800)).toBe(3000);
    expect(lengthOf(beat(tells(0, { piles: [] })))).toBe(1700);
    // the next Crisis Card face down, or a discard
    expect(lengthOf(beat(tells(0), [card(null, 'crisis'), card('CrisisCard/WATER_SABOTAGED', 'discard')]), 1800)).toBe(2000);
  });

  it('gives what no line tells only the time it moves', () => {
    expect(lengthOf(beat(null))).toBe(0);
    expect(lengthOf(beat(null), 1600)).toBe(1800);
    expect(lengthOf(beat(null, [], ['missed']))).toBeGreaterThan(0);
    expect(lengthOf(beat(null, [card(null, 'check')]))).toBeGreaterThan(0);
  });
});
