import { characterArt } from '../../art/images';
import { SvgGlyph } from '../../art/Glyph';
import { constantLabel } from '../../labels/describe';
import type { Offer } from '../../input/boardAnswers';
import type { Allegiance, Character, GameProjection, LocationProjection, MissionOutcome } from '../../wire/types';
import { assetUrl } from '../../art/assets';
import type { ShipBoard, ShipBox } from './layout';
import { cutBox, notchBox } from './shapes';
import { useShipView } from './shipView';

const NAMES: Record<ShipBoard, string> = { DEMETRIUS: 'Demetrius', REBEL_BASESTAR: 'Rebel Basestar' };

export interface ShipBoards {
  shown: ShipBoard;
  // the board the button stands for: none before the Rebel Basestar is in play
  hidden: ShipBoard | null;
}

/** Under Earth, the board the ship box shows: the viewer's choice once the Rebel Basestar is in play, Demetrius before. */
export function shipBoards(game: GameProjection, chosen: ShipBoard): ShipBoards | null {
  if (!game.demetrius) {
    return null;
  }
  if (!game.rebelBasestar) {
    return { shown: 'DEMETRIUS', hidden: null };
  }
  return { shown: chosen, hidden: chosen === 'DEMETRIUS' ? 'REBEL_BASESTAR' : 'DEMETRIUS' };
}

export function boardLocations(game: GameProjection, board: ShipBoard): LocationProjection[] {
  return (board === 'DEMETRIUS' ? game.demetrius : game.rebelBasestar?.locations) ?? [];
}

/** The outcome the Bridge carries from a mission's result until the jump removes the card: none while the check runs. */
export function missionPlate(game: GameProjection): MissionOutcome | null {
  return game.missions?.active ? (game.missions.outcome ?? null) : null;
}

// whether a pending answer names a location on the board: a move there, or its "Act" chip
export function boardHoldsTarget(offer: Offer, locations: string[]): boolean {
  return locations.some((location) => offer.targets.has(`location:${location}`) || offer.acts.has(location));
}

/** The shown board in full: the Rebel Basestar's name panels in the Cylons' red while it is on their side. */
export function ShipBoxImage({ shipBox, shown, allegiance }: { shipBox: ShipBox; shown: ShipBoard; allegiance: Allegiance | null }) {
  const side = shown === 'REBEL_BASESTAR' ? allegiance : null;
  const url = assetUrl(shown === 'DEMETRIUS' ? 'Board/demetrius' : side === 'CYLON' ? 'Board/rebel-basestar-cylon' : 'Board/rebel-basestar');
  return (
    <g className="ship-box" data-ship-board={shown} data-allegiance={side ?? undefined} data-motion={`ship-box:${shown}:${side ?? ''}`}>
      <image href={url} {...shipBox.images[shown]} className="board-piece" />
    </g>
  );
}

// cut on every corner, like the table's gear
const BUTTON_CUT = 13;
const BUTTON_PAD = 12;
const NAME_LINE = 19;
const FLIP_GLYPH = 34;
const PLATE_SIZE = 13;
const PORTRAIT = 40;
const PORTRAIT_GAP = 6;
const PORTRAITS_PER_ROW = 2;

/**
 * The board the box doesn't show, as a button over its top left corner: a click swaps the two. Its name, a glyph that
 * says it turns the box over, Demetrius' Bridge plate, and the round portraits of everyone aboard, two to a row. It
 * lights when a pending answer names a location on it, so a player finds the target and swaps.
 */
export function ShipButton({ shipBox, board, game, lit }: { shipBox: ShipBox; board: ShipBoard; game: GameProjection; lit: boolean }) {
  const { x, y, width } = shipBox.button;
  const name = NAMES[board];
  const aboard = boardLocations(game, board).flatMap((location) => (location.characters ?? []) as Character[]);
  const plate = board === 'DEMETRIUS' ? missionPlate(game) : null;
  const swap = () => useShipView.getState().swap();
  const middle = x + width / 2;
  const lines = board === 'REBEL_BASESTAR' ? ['Rebel', 'Basestar'] : [name];
  const glyphTop = y + BUTTON_PAD + lines.length * NAME_LINE + 8;
  const plateTop = glyphTop + FLIP_GLYPH + 8;
  const portraitsTop = (plate ? plateTop + PLATE_SIZE * 3.3 : glyphTop + FLIP_GLYPH) + 12;
  const rows = Math.ceil(aboard.length / PORTRAITS_PER_ROW);
  const bottom = (rows > 0 ? portraitsTop + rows * (PORTRAIT + PORTRAIT_GAP) - PORTRAIT_GAP : portraitsTop - 12) + BUTTON_PAD;
  return (
    <g
      className={['ship-button', lit ? 'lit' : ''].join(' ').trim()}
      role="button"
      tabIndex={0}
      aria-label={`Show ${name}`}
      data-ship-button={board}
      onClick={swap}
      onKeyDown={(event) => {
        if (event.key === 'Enter' || event.key === ' ') {
          event.preventDefault();
          swap();
        }
      }}
    >
      <title>{lit ? `${name}: an answer lies there` : `Show ${name}`}</title>
      <polygon points={cutBox(x, y, width, bottom - y, BUTTON_CUT)} data-motion={`ship-button:${board}:${Math.round(bottom)}`} />
      <text className="ship-name" x={middle} y={y + BUTTON_PAD + 14} textAnchor="middle">
        {lines.map((line, index) => (
          <tspan key={line} x={middle} dy={index === 0 ? 0 : NAME_LINE}>
            {line}
          </tspan>
        ))}
      </text>
      <SvgGlyph name="FLIP" x={middle - FLIP_GLYPH / 2} y={glyphTop} size={FLIP_GLYPH} />
      <MissionPlate outcome={plate} x={middle} y={plateTop} size={PLATE_SIZE} />
      <Portraits characters={aboard} middle={middle} top={portraitsTop} />
    </g>
  );
}

/**
 * The Bridge's plate, "mission" over the outcome, where the Engine Room shows "activated": in the table's amber once the
 * mission is completed, in the Cylons' red once it failed. Two lines, since one would be wider than the card. `x` is its
 * middle, `y` its top.
 */
export function MissionPlate({ outcome, x, y, size }: { outcome: MissionOutcome | null; x: number; y: number; size: number }) {
  if (!outcome) {
    return null;
  }
  const word = outcome === 'PASSED' ? 'completed' : 'failed';
  // the board's font is about 0.62 of its size a letter in capitals, the outcome a third larger than "mission"
  const width = size * (1.2 + word.length * 0.62 * 1.35);
  const height = size * 3.3;
  return (
    <g className={`mission-plate ${outcome === 'PASSED' ? 'completed' : 'failed'}`} data-motion={`mission:${outcome}`} aria-label={`mission ${word}`}>
      <polygon points={notchBox(x - width / 2, y, width, height, size * 0.5)} />
      <text x={x} y={y + size * 1.25} textAnchor="middle" fontSize={size} className="plate-head">
        mission
      </text>
      <text x={x} y={y + size * 2.75} textAnchor="middle" fontSize={size * 1.35} className="plate-outcome">
        {word}
      </text>
    </g>
  );
}

// Who is aboard, as round portraits like the mats', two to a row. Each portrait carries its character, so a standee
// that moves to or from the hidden board glides to or from it (motion.ts).
function Portraits({ characters, middle, top }: { characters: Character[]; middle: number; top: number }) {
  return (
    <g className="portraits">
      {characters.map((character, index) => {
        const art = characterArt(character);
        const row = Math.floor(index / PORTRAITS_PER_ROW);
        const inRow = Math.min(PORTRAITS_PER_ROW, characters.length - row * PORTRAITS_PER_ROW);
        const column = index % PORTRAITS_PER_ROW;
        const cx = middle + (column - (inRow - 1) / 2) * (PORTRAIT + PORTRAIT_GAP);
        const cy = top + row * (PORTRAIT + PORTRAIT_GAP) + PORTRAIT / 2;
        const id = `ship-portrait-${character}`;
        return (
          <g key={character} className="portrait" data-character={character} data-motion={`character:${character}`}>
            <title>{constantLabel('Character', character)}</title>
            <clipPath id={id}>
              <circle cx={cx} cy={cy} r={PORTRAIT / 2} />
            </clipPath>
            <circle className="portrait-ring" cx={cx} cy={cy} r={PORTRAIT / 2 + 1} />
            {art && (
              <image
                href={art.url}
                x={cx - PORTRAIT / 2}
                y={cy - PORTRAIT / 2}
                width={PORTRAIT}
                height={PORTRAIT}
                preserveAspectRatio="xMidYMin slice"
                clipPath={`url(#${id})`}
                data-art={art.key}
              />
            )}
          </g>
        );
      })}
    </g>
  );
}
