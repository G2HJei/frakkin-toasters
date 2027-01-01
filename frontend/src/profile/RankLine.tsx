import { rankPinArt } from '../art/images';
import { RANKS } from '../labels/achievements';

/** @param rank the tier of CHAIN_OF_COMMAND, 0 before the first game */
export function RankLine({ rank }: { rank: number }) {
  return (
    <p className="user-rank">
      {rank > 0 && <img src={rankPinArt(RANKS[rank - 1]).url} alt="" />}
      {RANKS[rank - 1] ?? 'No rank yet'}
    </p>
  );
}
