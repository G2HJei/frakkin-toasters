import { useId } from 'react';
import type { Room } from '../api/queries';
import { cardArt } from '../art/images';
import { playerTime } from '../labels/clock';
import { constantLabel } from '../labels/describe';
import type { GameOptions } from '../labels/gameOptions';
import { ObjectiveCard_VALUES, type ObjectiveCard, type Pace } from '../wire/types';
import { GameOptionsPicker } from './GameOptionsPicker';

// the server's Lobby.MINUTES_PER_PLAYER
const MINUTES_PER_PLAYER = [30, 60, 120, 180];

const PACES: Pace[] = ['PBEM', 'LIVE'];
const PACE_NAME: Record<Pace, string> = { PBEM: 'Play by email', LIVE: 'Live' };
const PACE_TEXT: Record<Pace, string> = {
  PBEM: "No time limit. Players get notified when it's their turn.",
  LIVE: 'Each player has a limited amount of time.',
};

export interface GameSettingsProps {
  room: Room;
  isHost: boolean;
  options: GameOptions;
  // why the server refused the last options
  refusal: string | null;
  onObjective: (objective: ObjectiveCard) => void;
  onPace: (pace: Pace, minutesPerPlayer: number) => void;
  onOptions: (options: GameOptions) => void;
}

/**
 * What the host picks before the start: the objective, the game type and the options. Each pick goes to the room, which
 * everyone gets. The others see the same panel, disabled.
 */
export function GameSettings({ room, isHost, options, refusal, onObjective, onPace, onOptions }: GameSettingsProps) {
  return (
    <section className="panel cf game-settings" aria-label="game settings">
      <h2>Game settings</h2>
      <fieldset className="settings-top" disabled={!isHost}>
        <div>
          <h3>Objective</h3>
          <div className="objective-pick">
            <ObjectiveRows picked={room.objective} onPick={onObjective} />
            <img className="objective-card" src={cardArt('ObjectiveCard', room.objective)?.url} alt={`${constantLabel('ObjectiveCard', room.objective)} Objective Card`} />
          </div>
        </div>
        <div>
          <h3>Game type</h3>
          <GameType room={room} onPick={onPace} />
        </div>
      </fieldset>
      <h3>Options</h3>
      <GameOptionsPicker options={options} onChange={onOptions} disabled={!isHost} />
      {refusal && (
        <p className="error" role="alert">
          {refusal}
        </p>
      )}
    </section>
  );
}

function ObjectiveRows({ picked, onPick }: { picked: ObjectiveCard; onPick: (objective: ObjectiveCard) => void }) {
  const name = useId();
  return (
    <fieldset className="picks" role="radiogroup" aria-label="Objective">
      {ObjectiveCard_VALUES.map((objective) => (
        <label key={objective} className={objective === picked ? 'pick cf picked' : 'pick cf'}>
          <input type="radio" name={name} value={objective} checked={objective === picked} onChange={() => onPick(objective)} />
          <ObjectiveName objective={objective} />
        </label>
      ))}
    </fieldset>
  );
}

function ObjectiveName({ objective }: { objective: ObjectiveCard }) {
  const art = cardArt('ObjectiveCard', objective);
  return (
    <>
      {art && <span className="objective-strip" style={{ backgroundImage: `url(${art.url})` }} aria-hidden />}
      {constantLabel('ObjectiveCard', objective)}
    </>
  );
}

// a practice game is always by email
function GameType({ room, onPick }: { room: Room; onPick: (pace: Pace, minutesPerPlayer: number) => void }) {
  const type = useId();
  const time = useId();
  const live = room.pace === 'LIVE';
  return (
    <>
      <fieldset className="picks" role="radiogroup" aria-label="Game type" disabled={room.practice}>
        {(room.practice ? [room.pace] : PACES).map((pace) => (
          <label key={pace} className={pace === room.pace ? 'pick cf picked' : 'pick cf'}>
            <input type="radio" name={type} value={pace} checked={pace === room.pace} onChange={() => onPick(pace, room.minutesPerPlayer)} />
            <PaceName pace={pace} />
          </label>
        ))}
      </fieldset>
      <p className="game-type-text">{PACE_TEXT[room.pace]}</p>
      {room.practice && <p className="muted">A practice game is always played by email.</p>}
      {live && (
        <fieldset className="player-time" role="radiogroup" aria-label="Time per player">
          <span className="player-time-title">Time per player</span>
          {MINUTES_PER_PLAYER.map((minutes) => (
            <label key={minutes} className={minutes === room.minutesPerPlayer ? 'pick cf picked' : 'pick cf'}>
              <input type="radio" name={time} value={minutes} checked={minutes === room.minutesPerPlayer} onChange={() => onPick('LIVE', minutes)} />
              {playerTime(minutes)}
            </label>
          ))}
        </fieldset>
      )}
    </>
  );
}

function PaceName({ pace }: { pace: Pace }) {
  return (
    <>
      {pace === 'LIVE' && <span className="presence online" aria-hidden />}
      {PACE_NAME[pace]}
    </>
  );
}
