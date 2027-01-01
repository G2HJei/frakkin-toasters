import { AchievementTile } from '../achievements/AchievementTile';
import type { ShownAchievement } from '../api/queries';
import { achievementName } from '../labels/achievements';
import { achievementTip } from '../labels/profile';

/** The achievements a user shows, which explain themselves inside `Tips`. */
export function Medals({ name, achievements }: { name: string; achievements: ShownAchievement[] }) {
  if (achievements.length === 0) {
    return null;
  }
  return (
    <ul className="user-medals" aria-label={`${name}'s achievements`}>
      {achievements.map(({ achievement, tier }) => (
        <li key={achievement} data-tip={achievementTip(achievement, tier)} aria-label={achievementName(achievement)}>
          <AchievementTile achievement={achievement} tier={tier} />
        </li>
      ))}
    </ul>
  );
}
