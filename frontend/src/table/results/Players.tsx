import { AchievementTile } from '../../achievements/AchievementTile';
import type { Room, Unlocked } from '../../api/queries';
import { WinnerMark } from '../../art/Glyph';
import { cardArt } from '../../art/images';
import { Words } from '../../art/Words';
import { achievementHow, achievementName, dateLabel, tierLabel } from '../../labels/achievements';
import { constantLabel, joinParts } from '../../labels/describe';
import { namedPart, teamLabel } from '../../labels/results';
import { achievementTiers } from '../../wire/schema';
import type { GameReport, PlayerReport } from '../../wire/types';
import { Revealing, RevealingTiles } from '../reveal';
import { Portrait } from './Portrait';
import { characterOf, playersOf } from './seats';
import { useWords } from './useWords';

export function Players({ report, room }: { report: GameReport; room: Room | null }) {
  return (
    <section aria-label="players" className="results-players">
      <ul>
        {playersOf(report).map((player) => (
          <Player key={player.number} player={player} room={room} won={(report.winners ?? []).includes(player.number)} />
        ))}
      </ul>
    </section>
  );
}

function holdersOf(room: Room | null, seat: number): string {
  const names: string[] = [];
  for (const holder of room?.seatHistory ?? []) {
    if (holder.playerNumber === seat && !names.includes(holder.name)) {
      names.push(holder.name);
    }
  }
  return names.join(', then ');
}

function Player({ player, room, won }: { player: PlayerReport; room: Room | null; won: boolean }) {
  const words = useWords();
  const character = characterOf(player);
  const name = constantLabel('Character', character);
  const users = holdersOf(room, player.number);
  const before = (player.formerCharacters ?? []).filter((former) => former !== character);
  const motives = player.motiveCards ?? [];
  return (
    <li className={won ? 'won' : undefined}>
      <Portrait character={character} cylon={player.cylon} eliminated={player.eliminated} />
      <div className="results-player">
        <p className="results-name">
          <strong>{name}</strong>
          {won && <WinnerMark />}
        </p>
        {before.length > 0 && (
          <p className="muted">
            {'before: '}
            <Words parts={joinParts(before.map((former) => [namedPart('Character', former, words)]))} />
          </p>
        )}
        <p className="results-side">
          {users && <span className="muted">{users}</span>}
          <span className={player.cylon ? 'team cylon' : 'team human'}>{teamLabel(player)}</span>
          {/* the Trial put him out of the game, which loses whatever his side (rule 16.4) */}
          {player.eliminated && <span className="eliminated">eliminated</span>}
        </p>
        <Achievements
          name={name}
          unlocked={highest((room?.achievements ?? []).filter(({ playerNumber }) => playerNumber === player.number))}
          endedAt={room?.endedAt ?? null}
        />
        {motives.length > 0 && (
          <RevealingTiles
            id={`results-motives-${player.number}`}
            title={`${name}: Motive Cards`}
            cards={motives.map((card) => ({ art: cardArt('MotiveCard', card), label: constantLabel('MotiveCard', card) }))}
            className="cards"
          />
        )}
      </div>
    </li>
  );
}

const SHOWN = 4;

function Achievements({ name, unlocked, endedAt }: { name: string; unlocked: Unlocked[]; endedAt: string | null }) {
  if (unlocked.length === 0) {
    return null;
  }
  // the game's end earned them all
  const date = endedAt && dateLabel(endedAt);
  const cards = unlocked.map(({ achievement, tier }) => ({
    art: null,
    icon: <AchievementTile achievement={achievement} tier={tier} lazy={false} />,
    label: achievementName(achievement),
    lines: [achievementHow(achievement), [tierLabel(achievement, tier), date].filter(Boolean).join(' · ')].filter(Boolean),
  }));
  return (
    <Revealing
      id={`results-achievements-${unlocked[0].playerNumber}`}
      title={`${name}: achievements`}
      sections={[{ title: '', cards }]}
      className="results-achievements"
      label={unlocked.map(({ achievement }) => achievementName(achievement)).join(', ')}
    >
      {unlocked.slice(0, SHOWN).map(({ achievement, tier }) => (
        <AchievementTile key={achievement} achievement={achievement} tier={tier} />
      ))}
      {unlocked.length > SHOWN && <span className="muted">+{unlocked.length - SHOWN} more</span>}
    </Revealing>
  );
}

/** Each achievement at the last tier the game earned, the ones earned only once before the ladders, whose first tiers come easily. */
function highest(unlocked: Unlocked[]): Unlocked[] {
  const last = new Map(unlocked.map((one) => [one.achievement, one]));
  const once = ({ achievement }: Unlocked) => achievementTiers(achievement).length === 1;
  return [...last.values()].sort((a, b) => Number(once(b)) - Number(once(a)) || b.tier - a.tier);
}
