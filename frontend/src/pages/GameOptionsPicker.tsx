import { useState, type CSSProperties } from 'react';
import { cardArt, characterArt, resourceIconArt, type ArtRef } from '../art/images';
import { constantLabel, signed } from '../labels/describe';
import {
  CHARACTER_TYPES,
  charactersOf,
  DEFAULT_OPTIONS,
  GAME_OPTIONS,
  isOn,
  modifierOf,
  nextBans,
  NO_OPTIONS_TEXT,
  optionText,
  sameOptions,
  toggled,
  versionLabel,
  withBans,
  withNextModifier,
  type GameOption,
  type GameOptions,
} from '../labels/gameOptions';
import { startingResources } from '../wire/schema';
import { LoyaltyCard_VALUES, Resource_VALUES, type Character, type Resource } from '../wire/types';
import { useInfoTip } from './InfoTip';

export interface GameOptionsPickerProps {
  options: GameOptions;
  onChange: (options: GameOptions) => void;
}

/**
 * The form of the options, in the lobby and for a new sandbox. The server judges them.
 *
 * @param disabled for whoever only reads them: nothing can be changed, and the bans show while there are any
 */
export function GameOptionsPicker({ options, onChange, disabled = false }: GameOptionsPickerProps & { disabled?: boolean }) {
  const anyBanned = options.bannedCharacters.length > 0;
  const [opened, setOpened] = useState(anyBanned);
  const bansOpen = disabled ? anyBanned : opened;
  return (
    <fieldset className="game-options" disabled={disabled}>
      <div className="option-tiles" role="group" aria-label="Options">
        {GAME_OPTIONS.map(({ option, name }) => (
          <OptionTile key={option} option={option} name={name} options={options} onChange={onChange} />
        ))}
      </div>
      <h3>Starting resources</h3>
      <div className="start-row">
        <div className="resource-tiles" role="group" aria-label="Starting resources">
          {Resource_VALUES.map((resource) => (
            <ResourceTile key={resource} resource={resource} options={options} onChange={onChange} />
          ))}
        </div>
        <button type="button" className="bans-open" aria-expanded={bansOpen} onClick={() => setOpened(true)}>
          Character bans <span className="badge">{options.bannedCharacters.length}</span>
        </button>
      </div>
      {bansOpen && (
        <CharacterBans
          options={options}
          onChange={onChange}
          disabled={disabled}
          onClear={() => {
            setOpened(false);
            onChange({ ...options, bannedCharacters: [] });
          }}
        />
      )}
    </fieldset>
  );
}

function OptionTile({ option, name, options, onChange }: GameOptionsPickerProps & { option: GameOption; name: string }) {
  const { anchor, tip } = useInfoTip<HTMLDivElement>(optionText(option, options));
  const { 'aria-describedby': described, ...hovered } = anchor;
  const on = isOn(options, option);
  const { bansPerPlayer } = options;
  return (
    <div className="option-slot" {...hovered}>
      <label className={on ? 'pick cf option-tile picked' : 'pick cf option-tile'}>
        <input type="checkbox" checked={on} aria-label={name} aria-describedby={described} onChange={() => onChange(toggled(options, option))} />
        <span className="option-name">{name}</span>
        <OptionArt option={option} bans={Math.max(1, bansPerPlayer)} />
      </label>
      {option === 'bansPerPlayer' && on && (
        <button
          type="button"
          className="primary bans-each"
          aria-label={`Bans per player: ${bansPerPlayer}. Click for ${nextBans(bansPerPlayer)}`}
          onClick={() => onChange({ ...options, bansPerPlayer: nextBans(bansPerPlayer) })}
        >
          <b>{bansPerPlayer}</b> each
        </button>
      )}
      {tip}
    </div>
  );
}

const loyaltyCards = (kind: string) => LoyaltyCard_VALUES.filter((card) => card.startsWith(kind)).map((card) => cardArt('LoyaltyCard', card));

const OPTION_CARDS: Record<Exclude<GameOption, 'bansPerPlayer'>, () => (ArtRef | null)[]> = {
  personalGoals: () => loyaltyCards('NOT_CYLON_'),
  finalFive: () => loyaltyCards('FINAL_FIVE_'),
  balancedMotives: () => [cardArt('MotiveCard', 'SAVOR_THEIR_DEMISE'), cardArt('MotiveCard', 'IMPROVE_EFFICIENCY')],
  cylonHandicap: () => [cardArt('LoyaltyCard', 'CYLON_DRAW_TREACHERY_CARDS')],
  trulyBlindJump: () => [characterArt('HELENA_CAIN')],
};

const TO_BAN: Character[] = ['KARA_STARBUCK_THRACE', 'GAIUS_BALTAR', 'WILLIAM_ADAMA', 'LAURA_ROSLIN', 'SAUL_TIGH'];

// the cards fanned out, --k their place from the middle one; as many standees struck out as each player bans
function OptionArt({ option, bans }: { option: GameOption; bans: number }) {
  if (option === 'bansPerPlayer') {
    return (
      <span className="option-art bansPerPlayer" aria-hidden>
        {TO_BAN.map((character, index) => (
          <span key={character} className={index < bans ? 'ban-face banned' : 'ban-face'}>
            <span className="ban-portrait">
              <img src={characterArt(character)?.url} alt="" />
            </span>
          </span>
        ))}
      </span>
    );
  }
  const cards = OPTION_CARDS[option]().flatMap((card) => card ?? []);
  return (
    <span className={`option-art fanned ${option}`} aria-hidden>
      {cards.map((card, index) => (
        <img key={card.key} src={card.url} alt="" style={{ '--k': index - (cards.length - 1) / 2 } as CSSProperties} />
      ))}
    </span>
  );
}

function ResourceTile({ resource, options, onChange }: GameOptionsPickerProps & { resource: Resource }) {
  const modifier = modifierOf(options, resource);
  const starts = `${constantLabel('Resource', resource)} starts at ${startingResources(resource).level}`;
  return (
    <button
      type="button"
      className="resource-tile"
      aria-label={modifier === 0 ? starts : `${starts}, ${signed(modifier)}`}
      title={constantLabel('Resource', resource)}
      onClick={() => onChange(withNextModifier(options, resource))}
    >
      <img src={resourceIconArt(resource)?.url} alt="" />
      <ResourceLevel resource={resource} options={options} />
    </button>
  );
}

function ResourceLevel({ resource, options }: { resource: Resource; options: GameOptions }) {
  const modifier = modifierOf(options, resource);
  return (
    <span className="resource-level">
      <b>{startingResources(resource).level}</b>
      {modifier !== 0 && <span className={modifier > 0 ? 'more' : 'less'}>{signed(modifier)}</span>}
    </span>
  );
}

function CharacterBans({ options, onChange, onClear, disabled }: GameOptionsPickerProps & { onClear: () => void; disabled: boolean }) {
  const banned = options.bannedCharacters;
  const leaders = charactersOf('CYLON_LEADER');
  const allLeaders = leaders.every((leader) => banned.includes(leader));
  return (
    <section className="character-bans" aria-label="Character bans">
      {!disabled && (
        <div className="ban-tools">
          <button type="button" onClick={() => onChange(withBans(options, leaders, !allLeaders))}>
            {allLeaders ? 'Unban all Cylon Leaders' : 'Ban all Cylon Leaders'}
          </button>
          <button type="button" onClick={onClear}>
            Clear the bans
          </button>
        </div>
      )}
      <div className="ban-pools">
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
      </div>
    </section>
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
 * What the options of the game at the table change.
 *
 * @param playerBans the characters the players banned before they chose
 */
export function GameOptionsList({ options, playerBans = [] }: { options: GameOptions; playerBans?: Character[] }) {
  if (sameOptions(options, DEFAULT_OPTIONS)) {
    return <p className="muted">{NO_OPTIONS_TEXT}</p>;
  }
  const changed = Resource_VALUES.filter((resource) => modifierOf(options, resource) !== 0);
  return (
    <ul className="option-list">
      {GAME_OPTIONS.filter(({ option }) => isOn(options, option)).map(({ option, name }) => (
        <li key={option}>
          <strong>{name}</strong> <span>{optionText(option, options)}</span>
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
