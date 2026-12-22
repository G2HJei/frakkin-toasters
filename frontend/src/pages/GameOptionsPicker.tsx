import { useState } from 'react';
import { characterArt, resourceIconArt } from '../art/images';
import { constantLabel, signed } from '../labels/describe';
import {
  BANS_TEXT,
  CHARACTER_TYPES,
  charactersOf,
  modifierOf,
  NO_OPTIONS_TEXT,
  OPTION_SWITCHES,
  sameOptions,
  startingLevel,
  DEFAULT_OPTIONS,
  withBans,
  withModifier,
  versionLabel,
  type GameOptions,
} from '../labels/gameOptions';
import { startingResources } from '../wire/schema';
import { Resource_VALUES, type Character, type Resource } from '../wire/types';

export interface GameOptionsPickerProps {
  options: GameOptions;
  onChange: (options: GameOptions) => void;
}

/** The form of the options, in the host's lobby and for a new sandbox. The server judges them. */
export function GameOptionsPicker({ options, onChange }: GameOptionsPickerProps) {
  return (
    <div className="game-options">
      <div className="picks" role="group" aria-label="Rules">
        {OPTION_SWITCHES.map(({ option, name, text }) => (
          <label key={option} className="pick game-option">
            <input type="checkbox" checked={options[option]} aria-label={name} onChange={(event) => onChange({ ...options, [option]: event.target.checked })} />
            <span className="game-type-name">{name}</span>
            <span className="game-type-text">{text}</span>
          </label>
        ))}
      </div>
      <h3>Starting resources</h3>
      <div className="resource-steps">
        {Resource_VALUES.map((resource) => (
          <ResourceStep key={resource} resource={resource} options={options} onChange={onChange} />
        ))}
      </div>
      <CharacterBans options={options} onChange={onChange} />
    </div>
  );
}

function ResourceStep({ resource, options, onChange }: GameOptionsPickerProps & { resource: Resource }) {
  const name = constantLabel('Resource', resource);
  const { lowest, highest } = startingResources(resource);
  const modifier = modifierOf(options, resource);
  const step = (by: number) => onChange(withModifier(options, resource, modifier + by));
  return (
    <div className="resource-step" role="group" aria-label={name}>
      <span className="resource-title">
        <img src={resourceIconArt(resource)?.url} alt="" />
        <span className="resource-name">{name}</span>
      </span>
      <button type="button" aria-label={`Less ${name.toLowerCase()}`} disabled={modifier <= lowest} onClick={() => step(-1)}>
        −
      </button>
      <ResourceLevel resource={resource} options={options} />
      <button type="button" aria-label={`More ${name.toLowerCase()}`} disabled={modifier >= highest} onClick={() => step(1)}>
        +
      </button>
    </div>
  );
}

function ResourceLevel({ resource, options }: { resource: Resource; options: GameOptions }) {
  const modifier = modifierOf(options, resource);
  return (
    <span className="resource-level">
      <b>{startingLevel(options, resource)}</b>
      {modifier !== 0 && <span className={modifier > 0 ? 'more' : 'less'}>{signed(modifier)}</span>}
    </span>
  );
}

// Folded away until somebody is banned: 33 portraits are more than the rest of the lobby.
function CharacterBans({ options, onChange }: GameOptionsPickerProps) {
  const [open, setOpen] = useState(options.bannedCharacters.length > 0);
  const banned = options.bannedCharacters;
  const leaders = charactersOf('CYLON_LEADER');
  const allLeaders = leaders.every((leader) => banned.includes(leader));
  return (
    <details className="character-bans" open={open} onToggle={(event) => setOpen(event.currentTarget.open)}>
      <summary>
        Character bans <span className="badge">{banned.length === 0 ? 'none' : banned.length}</span>
      </summary>
      <p className="muted">{BANS_TEXT}</p>
      <div className="ban-tools">
        <button type="button" onClick={() => onChange(withBans(options, leaders, !allLeaders))}>
          {allLeaders ? 'Unban all Cylon Leaders' : 'Ban all Cylon Leaders'}
        </button>
        <button type="button" disabled={banned.length === 0} onClick={() => onChange({ ...options, bannedCharacters: [] })}>
          Clear the bans
        </button>
      </div>
      {CHARACTER_TYPES.map((type) => (
        <div key={type} className="ban-pool" role="group" aria-label={constantLabel('CharacterType', type)}>
          <h4>{constantLabel('CharacterType', type)}</h4>
          <div className="ban-faces">
            {charactersOf(type).map((character) => (
              <label key={character} className={banned.includes(character) ? 'ban-face banned' : 'ban-face'}>
                <input
                  type="checkbox"
                  checked={banned.includes(character)}
                  aria-label={`Ban ${constantLabel('Character', character)}`}
                  onChange={(event) => onChange(withBans(options, [character], event.target.checked))}
                />
                <CharacterFace character={character} />
              </label>
            ))}
          </div>
        </div>
      ))}
    </details>
  );
}

function CharacterFace({ character, version }: { character: Character; version?: string | null }) {
  const art = characterArt(character);
  return (
    <>
      <span className="ban-portrait">{art && <img src={art.url} alt="" loading="lazy" />}</span>
      <span className="ban-name">
        {constantLabel('Character', character)}
        {version && <small>{version}</small>}
      </span>
    </>
  );
}

/**
 * What the options change, for everyone who doesn't pick them: the others in the lobby, and the table.
 *
 * @param playerBans the characters the players banned before they chose, at the table
 */
export function GameOptionsList({ options, playerBans = [] }: { options: GameOptions; playerBans?: Character[] }) {
  if (sameOptions(options, DEFAULT_OPTIONS)) {
    return <p className="muted">{NO_OPTIONS_TEXT}</p>;
  }
  const changed = Resource_VALUES.filter((resource) => modifierOf(options, resource) !== 0);
  return (
    <ul className="option-list">
      {OPTION_SWITCHES.filter(({ option }) => options[option]).map(({ option, name, text }) => (
        <li key={option}>
          <strong>{name}</strong> <span>{text}</span>
        </li>
      ))}
      {changed.length > 0 && (
        <li>
          <strong>Starting resources</strong>{' '}
          <span className="changed-resources">
            {changed.map((resource) => (
              <span key={resource} className="changed-resource">
                {constantLabel('Resource', resource)} <ResourceLevel resource={resource} options={options} />
              </span>
            ))}
          </span>
        </li>
      )}
      {options.bannedCharacters.length > 0 && <BannedFaces title="Banned characters" characters={options.bannedCharacters} />}
      {playerBans.length > 0 && <BannedFaces title="Banned by the players" characters={playerBans} />}
    </ul>
  );
}

function BannedFaces({ title, characters }: { title: string; characters: Character[] }) {
  return (
    <li>
      <strong>{title}</strong>
      <ul className="ban-faces" aria-label={title}>
        {characters.map((character) => (
          <li key={character} className="ban-face banned">
            <CharacterFace character={character} version={versionLabel(character)} />
          </li>
        ))}
      </ul>
    </li>
  );
}
