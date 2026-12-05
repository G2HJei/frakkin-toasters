import { characterArt, tokenArt } from '../../art/images';
import { constantLabel } from '../../labels/describe';
import type { Offer } from '../../input/boardAnswers';
import type { Allegiance, Character, GameProjection, LocationProjection, MissionOutcome } from '../../wire/types';
import demetriusUrl from './demetrius.png';
import type { Box, ShipBoard, ShipBox } from './layout';
import rebelBasestarUrl from './rebel-basestar.png';
import { notchBox } from './shapes';
import { useShipView } from './shipView';

const IMAGES: Record<ShipBoard, string> = { DEMETRIUS: demetriusUrl, REBEL_BASESTAR: rebelBasestarUrl };
const NAMES: Record<ShipBoard, string> = { DEMETRIUS: 'Demetrius', REBEL_BASESTAR: 'Rebel Basestar' };

export const SIDE_NAMES: Record<Allegiance, string> = { HUMAN: 'human side', CYLON: 'Cylon side' };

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

/**
 * The shown board in full. The Rebel Basestar's allegiance marker lies in the image's free right part with its side
 * named under it, and the box's frame takes the side's colour.
 */
export function ShipBoxImage({ shipBox, shown, allegiance }: { shipBox: ShipBox; shown: ShipBoard; allegiance: Allegiance | null }) {
  const { box, marker } = shipBox;
  const side = shown === 'REBEL_BASESTAR' ? allegiance : null;
  const token = side ? tokenArt(side === 'HUMAN' ? 'REBEL_BASESTAR_HUMAN' : 'REBEL_BASESTAR_CYLON') : null;
  return (
    <g className={['ship-box', side ? `side-${side.toLowerCase()}` : ''].join(' ').trim()} data-ship-board={shown}>
      <image href={IMAGES[shown]} x={box.x} y={box.y} width={box.width} height={box.height} className="board-image" />
      {side && (
        <>
          <rect className="ship-box-frame" x={box.x + 1.5} y={box.y + 1.5} width={box.width - 3} height={box.height - 3} rx={14} />
          {token && <image href={token.url} x={marker.x} y={marker.y} width={marker.width} height={marker.height} data-art={token.key} className="allegiance-marker" />}
          <text className="side-name" x={marker.x + marker.width / 2} y={marker.y + marker.height + 30} textAnchor="middle">
            {SIDE_NAMES[side]}
          </text>
        </>
      )}
    </g>
  );
}

const BUTTON_CUT = 12;
const PORTRAIT = 26;
const PORTRAITS_MAX = 4;

/**
 * The board the box doesn't show, as a button over its top left corner: a click swaps the two. Its name, the Rebel
 * Basestar's marker and side or a thumbnail of Demetrius with the Bridge's plate, and a row of round portraits of
 * everyone aboard. It lights when a pending answer names a location on it, so a player finds the target and swaps.
 */
export function ShipButton({ shipBox, board, game, lit }: { shipBox: ShipBox; board: ShipBoard; game: GameProjection; lit: boolean }) {
  const { x, y, width, height } = shipBox.button;
  const name = NAMES[board];
  const side = board === 'REBEL_BASESTAR' ? (game.rebelBasestar?.allegiance ?? null) : null;
  const aboard = boardLocations(game, board).flatMap((location) => (location.characters ?? []) as Character[]);
  const swap = () => useShipView.getState().swap();
  const middle = x + width / 2;
  return (
    <g
      className={['ship-button', board === 'DEMETRIUS' ? 'demetrius' : 'rebel', side ? `side-${side.toLowerCase()}` : '', lit ? 'lit' : ''].join(' ').trim()}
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
      <polygon points={notchBox(x, y, width, height, BUTTON_CUT)} />
      {board === 'REBEL_BASESTAR' ? (
        <>
          <text className="ship-name" x={middle} y={y + 26} textAnchor="middle">
            <tspan x={middle}>Rebel</tspan>
            <tspan x={middle} dy={19}>
              Basestar
            </tspan>
          </text>
          {side && <SideMarker side={side} at={{ x: middle - 26, y: y + 58, width: 52, height: 85 }} />}
          {side && (
            <text className="side-name" x={middle} y={y + 160} textAnchor="middle">
              {SIDE_NAMES[side]}
            </text>
          )}
        </>
      ) : (
        <>
          <text className="ship-name" x={middle} y={y + 30} textAnchor="middle">
            Demetrius
          </text>
          <image href={demetriusUrl} x={x + 8} y={y + 48} width={width - 16} height={((width - 16) * 350) / 957} className="ship-thumbnail" />
          <MissionPlate outcome={missionPlate(game)} x={middle} y={y + 100} size={13} />
        </>
      )}
      <Portraits characters={aboard} middle={middle} y={y + height - 24} />
    </g>
  );
}

function SideMarker({ side, at }: { side: Allegiance; at: Box }) {
  const token = tokenArt(side === 'HUMAN' ? 'REBEL_BASESTAR_HUMAN' : 'REBEL_BASESTAR_CYLON');
  return token ? <image href={token.url} x={at.x} y={at.y} width={at.width} height={at.height} data-art={token.key} className="allegiance-marker" /> : null;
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
    <g className={`mission-plate ${outcome === 'PASSED' ? 'completed' : 'failed'}`} aria-label={`mission ${word}`}>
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

// Who is aboard, as round portraits like the mats': up to four, else three and "+n". Each portrait carries its
// character, so a standee that moves to or from the hidden board glides to or from it (motion.ts).
function Portraits({ characters, middle, y }: { characters: Character[]; middle: number; y: number }) {
  if (characters.length === 0) {
    return null;
  }
  const shown = characters.length > PORTRAITS_MAX ? characters.slice(0, PORTRAITS_MAX - 1) : characters;
  const more = characters.length - shown.length;
  const slots = shown.length + (more > 0 ? 1 : 0);
  const step = PORTRAIT - 4;
  const left = middle - (PORTRAIT + step * (slots - 1)) / 2;
  return (
    <g className="portraits">
      {shown.map((character, index) => {
        const art = characterArt(character);
        const cx = left + index * step + PORTRAIT / 2;
        const id = `ship-portrait-${character}`;
        return (
          <g key={character} className="portrait" data-character={character}>
            <title>{constantLabel('Character', character)}</title>
            <clipPath id={id}>
              <circle cx={cx} cy={y} r={PORTRAIT / 2} />
            </clipPath>
            <circle className="portrait-ring" cx={cx} cy={y} r={PORTRAIT / 2 + 1} />
            {art && (
              <image
                href={art.url}
                x={cx - PORTRAIT / 2}
                y={y - PORTRAIT / 2}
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
      {more > 0 && (
        <g className="portrait more">
          <circle className="portrait-ring" cx={left + shown.length * step + PORTRAIT / 2} cy={y} r={PORTRAIT / 2 + 1} />
          <text x={left + shown.length * step + PORTRAIT / 2} y={y + 5} textAnchor="middle">
            +{more}
          </text>
        </g>
      )}
    </g>
  );
}
