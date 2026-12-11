import type { Participant, Room } from '../../api/queries';
import { constantLabel } from '../../labels/describe';
import { BotPreset_VALUES, type BotPreset } from '../../wire/types';

/**
 * The bot presets as one menu that acts on a pick: its first line says what it does, and "Steady", the default, comes
 * first. In a frame, which cuts it as the buttons beside it in the settings: a select has no ::before to draw the edge.
 */
export function BotMenu({ label, prompt, onPick }: { label: string; prompt: string; onPick: (preset: BotPreset) => void }) {
  return (
    <span className="bot-menu-frame">
      <select
        className="bot-menu"
        aria-label={label}
        value=""
        onChange={(event) => {
          if (event.target.value) {
            onPick(event.target.value as BotPreset);
          }
        }}
      >
        <option value="">{prompt}</option>
        {BotPreset_VALUES.map((preset) => (
          <option key={preset} value={preset}>
            {constantLabel('BotPreset', preset)}
          </option>
        ))}
      </select>
    </span>
  );
}

/** A bot's seat, on the mats and in the lobby: a Centurion's visor, its red light sweeping the slot. */
export function BotVisor() {
  return <span className="bot-visor" role="img" aria-label="bot" title="Bot" />;
}

export function isBot(participant: Participant | undefined): boolean {
  return !!participant?.bot;
}

/**
 * Whether the user is the only person holding a seat of the running game: once his seat goes, the game is abandoned for
 * everyone, as the bots don't play on alone.
 */
export function lastPerson(room: Room, userId: string | undefined): boolean {
  const people = room.players.filter((player) => !player.bot);
  return room.status === 'RUNNING' && people.length === 1 && people[0].userId === userId;
}

export const LAST_PERSON_WARNING = 'No other person holds a seat: the game is abandoned for everyone, the bots don\'t play on alone.';
