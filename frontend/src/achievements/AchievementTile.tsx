import { TIERS } from '../labels/achievements';
import { Cutting } from '../statistics/pictures';
import { achievementTiers } from '../wire/schema';
import type { Achievement } from '../wire/types';
import { achievementPicture } from './pictures';

interface Props {
  achievement: Achievement;
  // the last one earned, 0 while it is locked
  tier: number;
  wide?: boolean;
  lazy?: boolean;
}

export function AchievementTile({ achievement, tier, wide = false, lazy }: Props) {
  const tiers = achievement === 'CHAIN_OF_COMMAND' ? 1 : achievementTiers(achievement).length;
  const metal = tier === 0 ? 'locked' : tiers > 1 ? TIERS[tier - 1] : 'once';
  return (
    <span className={`achievement ${wide ? 'wide' : 'square'} ${metal}`}>
      <Cutting picture={achievementPicture(achievement, tier, wide ? 'wide' : 'square')} lazy={lazy} />
    </span>
  );
}
