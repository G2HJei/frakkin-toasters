import { useId, useState } from 'react';
import type { Room } from '../api/queries';
import { cardArt } from '../art/images';
import { playerTime } from '../labels/clock';
import { constantLabel } from '../labels/describe';
import { DEFAULT_OPTIONS, recommendedPracticeOptions, sameOptions, type GameOptions } from '../labels/gameOptions';
import { ObjectiveCard_VALUES, type ObjectiveCard, type Pace } from '../wire/types';
import { CycleButton } from './CycleButton';
import { GameOptionsPicker } from './GameOptionsPicker';

// the server's Lobby.MINUTES_PER_PLAYER
const MINUTES_PER_PLAYER = [30, 60, 120, 180];

const PACES: Pace[] = ['PBEM', 'LIVE'];
const PACE_NAME: Record<Pace, string> = { PBEM: 'Play by email', LIVE: 'Live' };
const PACE_TEXT: Record<Pace, string> = {
  PBEM: "No time limit. Players get notified when it's their turn.",
  LIVE: 'Each player has a limited amount of time.',
};

export type GameType = Pick<Room, 'pace' | 'minutesPerPlayer'>;

export interface GameSettingsProps {
  objective: ObjectiveCard;
  type: GameType;
  practice: boolean;
  options: GameOptions;
  isHost: boolean;
  // why the server refused the last type or options
  refusal: string | null;
  onObjective: (objective: ObjectiveCard) => void;
  onType: (type: GameType) => void;
  onOptions: (options: GameOptions) => void;
}

/**
 * What the host picks before the start: the game type, the objective and the options. Each pick goes to the room, which
 * everyone gets. The others see the same panel, disabled. A practice game is always by email, so it has no game type to
 * pick, but options to recommend.
 */
export function GameSettings({ objective, type, practice, options, isHost, refusal, onObjective, onType, onOptions }: GameSettingsProps) {
  const [clears, setClears] = useState(0);
  const recommended = recommendedPracticeOptions(objective);
  const isRecommended = sameOptions(options, recommended);
  return (
    <section className="panel game-settings" aria-label="game settings">
      <h2>Game settings</h2>
      <fieldset className="settings-top" disabled={!isHost}>
        {!practice && (
          <>
            <h3>Game type</h3>
            <GameTypePicker type={type} onPick={onType} />
          </>
        )}
        <h3>Objective</h3>
        <ObjectivePicker picked={objective} onPick={onObjective} />
      </fieldset>
      <div className="options-head">
        <h3>Options</h3>
        {practice && isHost && (
          <button type="button" className="link" disabled={isRecommended} onClick={() => onOptions(recommended)}>
            {isRecommended ? 'Applied recommended options' : 'Recommended practice settings'}
          </button>
        )}
        {isHost && (
          <button
            type="button"
            className="link"
            disabled={sameOptions(options, DEFAULT_OPTIONS)}
            onClick={() => {
              setClears(clears + 1);
              onOptions(DEFAULT_OPTIONS);
            }}
          >
            Clear all options
          </button>
        )}
      </div>
      {/* a new picker per clear, as the old one would keep its bans open */}
      <GameOptionsPicker key={clears} options={options} onChange={onOptions} disabled={!isHost} />
      {refusal && (
        <p className="error" role="alert">
          {refusal}
        </p>
      )}
    </section>
  );
}

function GameTypePicker({ type, onPick }: { type: GameType; onPick: (type: GameType) => void }) {
  const name = useId();
  const { pace, minutesPerPlayer } = type;
  const nextMinutes = MINUTES_PER_PLAYER[(MINUTES_PER_PLAYER.indexOf(minutesPerPlayer) + 1) % MINUTES_PER_PLAYER.length];
  const [count, unit] = playerTime(minutesPerPlayer).split(' ');
  return (
    <>
      <fieldset className="picks" role="radiogroup" aria-label="Game type">
        {PACES.map((each) => (
          <label key={each} className={each === pace ? 'pick picked' : 'pick'}>
            <input type="radio" name={name} value={each} checked={each === pace} onChange={() => onPick({ pace: each, minutesPerPlayer })} />
            {each === 'LIVE' && <span className="presence online" aria-hidden />}
            {PACE_NAME[each]}
          </label>
        ))}
      </fieldset>
      <div className="game-type-text">
        <p>{PACE_TEXT[pace]}</p>
        {pace === 'LIVE' && (
          <CycleButton
            label="Time per player"
            value={playerTime(minutesPerPlayer)}
            next={playerTime(nextMinutes)}
            onClick={() => onPick({ pace, minutesPerPlayer: nextMinutes })}
          >
            <b>{count}</b> {unit}
          </CycleButton>
        )}
      </div>
    </>
  );
}

function ObjectivePicker({ picked, onPick }: { picked: ObjectiveCard; onPick: (objective: ObjectiveCard) => void }) {
  const name = useId();
  return (
    <fieldset className="picks objectives" role="radiogroup" aria-label="Objective">
      {ObjectiveCard_VALUES.map((objective) => {
        const art = cardArt('ObjectiveCard', objective);
        return (
          <label key={objective} className={objective === picked ? 'pick picked' : 'pick'}>
            <input type="radio" name={name} value={objective} checked={objective === picked} onChange={() => onPick(objective)} />
            <span className="objective-picture" style={art ? { backgroundImage: `url(${art.url})` } : undefined} aria-hidden />
            {constantLabel('ObjectiveCard', objective)}
          </label>
        );
      })}
    </fieldset>
  );
}
