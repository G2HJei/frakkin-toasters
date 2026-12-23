import { useId, useRef, useState } from 'react';
import { previewHandlers } from '../art/Art';
import { isTap } from '../art/closeOnClick';
import { Glyph } from '../art/Glyph';
import { cardArt, characterArt, resourceIconArt, type ArtRef } from '../art/images';
import { constantLabel, signed } from '../labels/describe';
import {
  bansSummary,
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
import { Resource_VALUES, type Character, type Resource } from '../wire/types';
import { CharacterSheetDialog } from './CharacterSheetDialog';
import { CycleButton } from './CycleButton';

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
      <div className="option-rows" role="group" aria-label="Options">
        {GAME_OPTIONS.map(({ option, name }) => (
          <OptionRow key={option} option={option} name={name} options={options} onChange={onChange} />
        ))}
      </div>
      <h3>Starting resources</h3>
      <div className="resource-tiles" role="group" aria-label="Starting resources">
        {Resource_VALUES.map((resource) => (
          <ResourceTile key={resource} resource={resource} options={options} onChange={onChange} />
        ))}
      </div>
      <button type="button" className="bans-open" aria-expanded={bansOpen} onClick={() => setOpened(true)}>
        Character bans <span className="bans-summary">{bansSummary(options.bannedCharacters)}</span>
        {!bansOpen && <Glyph name="EXPAND" />}
      </button>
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

function OptionRow({ option, name, options, onChange }: GameOptionsPickerProps & { option: GameOption; name: string }) {
  const text = useId();
  const on = isOn(options, option);
  const { bansPerPlayer } = options;
  return (
    <div className={on ? 'option-row on' : 'option-row'}>
      <input type="checkbox" checked={on} aria-label={name} aria-describedby={text} onChange={() => onChange(toggled(options, option))} />
      <span className={`option-picture ${option}`} aria-hidden>
        {OPTION_PICTURES[option]().map((art) => art && <span key={art.key} style={{ backgroundImage: `url(${art.url})` }} />)}
      </span>
      <div>
        <div className="option-name">
          {name}
          {option === 'bansPerPlayer' && on && (
            <CycleButton
              label="Bans per player"
              value={bansPerPlayer}
              next={nextBans(bansPerPlayer)}
              onClick={() => onChange({ ...options, bansPerPlayer: nextBans(bansPerPlayer) })}
            >
              <b>{bansPerPlayer}</b> each
            </CycleButton>
          )}
        </div>
        <p id={text}>{optionText(option, options)}</p>
      </div>
      <span className="option-switch" aria-hidden />
    </div>
  );
}

const OPTION_PICTURES: Record<GameOption, () => (ArtRef | null)[]> = {
  personalGoals: () => [cardArt('LoyaltyCard', 'NOT_CYLON_SELFISH')],
  finalFive: () => [cardArt('LoyaltyCard', 'FINAL_FIVE_YOU_ARE_EXECUTED')],
  balancedMotives: () => [cardArt('MotiveCard', 'SAVOR_THEIR_DEMISE'), cardArt('MotiveCard', 'IMPROVE_EFFICIENCY')],
  cylonHandicap: () => [cardArt('LoyaltyCard', 'CYLON_DRAW_TREACHERY_CARDS')],
  trulyBlindJump: () => [characterArt('HELENA_CAIN')],
  bansPerPlayer: () => [characterArt('KARA_STARBUCK_THRACE'), characterArt('GAIUS_BALTAR'), characterArt('WILLIAM_ADAMA')],
};

function ResourceTile({ resource, options, onChange }: GameOptionsPickerProps & { resource: Resource }) {
  const modifier = modifierOf(options, resource);
  const name = constantLabel('Resource', resource);
  const starts = `${name} starts at ${startingResources(resource).level}`;
  return (
    <button
      type="button"
      className="resource-tile"
      aria-label={modifier === 0 ? starts : `${starts}, ${signed(modifier)}`}
      onClick={() => onChange(withNextModifier(options, resource))}
    >
      <img src={resourceIconArt(resource)?.url} alt="" />
      <span className="resource-name">
        {name}
        <ModifierScale resource={resource} modifier={modifier} />
      </span>
      <ResourceLevel resource={resource} options={options} />
    </button>
  );
}

// a mark per modifier the clicks go through, from the least to the most, the current one lit
function ModifierScale({ resource, modifier }: { resource: Resource; modifier: number }) {
  const { lowest, highest } = startingResources(resource);
  const marks = Array.from({ length: highest - lowest + 1 }, (_, index) => lowest + index);
  const lit = modifier > 0 ? 'more' : modifier < 0 ? 'less' : 'lit';
  return (
    <span className="modifier-scale" aria-hidden>
      {marks.map((mark) => (
        <span key={mark} className={mark === modifier ? lit : mark === 0 ? 'zero' : undefined} />
      ))}
    </span>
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

// their faces alone: the sheet that a hover or a tap opens names them
function CharacterBans({ options, onChange, onClear, disabled }: GameOptionsPickerProps & { onClear: () => void; disabled: boolean }) {
  const [tapped, setTapped] = useState<Character | null>(null);
  const banned = options.bannedCharacters;
  const leaders = charactersOf('CYLON_LEADER');
  const allLeaders = leaders.every((leader) => banned.includes(leader));
  const ban = (characters: Character[], on: boolean) => onChange(withBans(options, characters, on));
  return (
    <section className="character-bans" aria-label="Character bans">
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
                  onChange={(event) => ban([character], event.target.checked)}
                />
                <SheetPortrait character={character} onTap={() => setTapped(character)} />
              </label>
            ))}
          </div>
        </div>
      ))}
      {!disabled && (
        <div className="ban-tools">
          <button type="button" onClick={() => ban(leaders, !allLeaders)}>
            {allLeaders ? 'Unban all Cylon Leaders' : 'Ban all Cylon Leaders'}
          </button>
          <button type="button" onClick={onClear}>
            Clear the bans
          </button>
        </div>
      )}
      {tapped && (
        <CharacterSheetDialog
          character={tapped}
          banned={banned.includes(tapped)}
          onBan={disabled ? undefined : () => ban([tapped], !banned.includes(tapped))}
          onClose={() => setTapped(null)}
        />
      )}
    </section>
  );
}

// Over his checkbox: a mouse hovers it for his sheet and clicks it to ban him. A tap, which can't do both, opens the
// sheet with the ban's button.
function SheetPortrait({ character, onTap }: { character: Character; onTap: () => void }) {
  const byTap = useRef(false);
  const art = characterArt(character);
  return (
    <span
      className="ban-portrait"
      {...(art ? previewHandlers(art) : {})}
      onPointerUp={undefined}
      onPointerDown={(event) => (byTap.current = isTap(event))}
      onClick={(event) => {
        if (byTap.current) {
          event.preventDefault();
          onTap();
        }
      }}
    >
      {art && <img src={art.url} alt="" loading="lazy" draggable={false} />}
    </span>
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
