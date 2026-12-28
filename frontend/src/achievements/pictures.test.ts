import { describe, expect, it } from 'vitest';
import { ACHIEVEMENT_GROUPS, achievementHow, achievementName, tierLabel } from '../labels/achievements';
import { achievementTiers } from '../wire/schema';
import { Achievement_VALUES } from '../wire/types';
import { achievementPicture } from './pictures';

describe('the achievements', () => {
  it('each have a picture, a name and how to earn every tier', () => {
    for (const achievement of Achievement_VALUES) {
      expect(achievementName(achievement), achievement).toBeTruthy();
      expect(achievementHow(achievement), achievement).toBeTruthy();
      achievementTiers(achievement).forEach((_, index) => {
        expect(achievementPicture(achievement, index + 1, 'wide').url, achievement).toBeTruthy();
        expect(tierLabel(achievement, index + 1) ?? '', achievement).not.toContain('undefined');
      });
    }
  });

  it('are each in one group, but for the ranks', () => {
    const grouped = ACHIEVEMENT_GROUPS.flatMap((group) => group.achievements);
    expect([...grouped, 'CHAIN_OF_COMMAND'].sort()).toEqual([...Achievement_VALUES].sort());
  });

  it('name the tier only where there is more than one', () => {
    expect(tierLabel('TALLIES_ON_THE_FUSELAGE', 1)).toBe('Copper: 1 raider');
    expect(tierLabel('JUST_ANOTHER_TUESDAY', 3)).toBe('Gold: 250 cards');
    expect(tierLabel('CHAIN_OF_COMMAND', 8)).toBe('Rear Admiral: 200 games');
    expect(tierLabel('ROLL_CALL', 1)).toBeNull();
  });
});
