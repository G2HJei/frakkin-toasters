import { useContext, useLayoutEffect, useRef, type ReactNode } from 'react';
import { isCriticallyDamaged, lossReduction, signed, trackPosition, TRACKS, useChanges, type Changes, type Track } from '../changes';
import { useGameStore } from '../../live/gameStore';
import {
  cardArt,
  characterArt,
  damageArt,
  deckBackArt,
  deckCardArt,
  deckCards,
  locationArt,
  pilotArt,
  shipArt,
  skillBackArt,
  skillCheckArt,
  tokenArt,
  type ArtRef,
} from '../../art/images';
import { InTarget, previewHandlers, SvgArt, TargetHint } from '../../art/Art';
import { BOARD_LABELS, CRITICAL_DAMAGE_EXPLAINED, CRITICAL_DAMAGE_LABEL, LOSS_REDUCTION_CARD, lossReductionExplained, type BoardLabel } from '../../labels/board';
import { cardLabel, constantLabel, shortName } from '../../labels/describe';
import type { CivilianShip, Character, DeckProjection, GameProjection, Location, ShipProjection } from '../../wire/types';
import { PlayerMatOf } from '../players/PlayersPanel';
import { anchorOf, hintOf, useAnswering, type Offer } from '../../input/boardAnswers';
import { useFlash } from '../flash';
import type { Target } from '../../input/answers';
import { shipsApart, shipsOf } from '../../input/shipsApart';
import { useRevealHandlers, type RevealCard, type RevealSection } from '../reveal';
import { knowingPlayer, shipMarks, useTable, type TableContext } from '../tableContext';
import boardUrl from './board.jpg';
import boardingPartyUrl from './boarding-party.png';
import {
  BOARD_HEIGHT,
  BOARD_WIDTH,
  BOARDING_TRACK,
  DECK_SLOTS,
  DISTANCE,
  JUMP_TRACK,
  LABELS,
  LAUNCH_TUBES,
  LAYOUT,
  PURSUIT_TRACK,
  RESOURCES,
  SHIP_OUTLINES,
  SLOTS,
  SPACE_SECTORS,
  TITLES,
  type Box,
  type Place,
  type Point,
  type ShipModel,
} from './layout';
import { CargoIcons, cargoText, inRedZone, RESOURCE_NAMES, resourceIconUrl, resourceLabel, type ResourceName } from './resources';


// the decks whose discard pile lies face down (Disclosure.FACEDOWN_DISCARDS in the core)
const FACEDOWN_DISCARDS = new Set(['CIVILIAN_SHIPS', 'GALACTICA_DAMAGE', 'PEGASUS_DAMAGE', 'BASESTAR_DAMAGE', 'DESTINATION', 'DESTINY', 'LOYALTY', 'LOYALTY_NOT_CYLON', 'MOTIVE']);

/**
 * board.jpg, with every component on its printed slot. The card being resolved, its skill check and the die are the turn
 * panel's, and the nukes the Admiral's mat's.
 */
export function BoardSvg() {
  const table = useTable();
  const { offer, onTarget } = useAnswering();
  const flashed = useFlash((state) => state.keys);
  const { changes, version } = useChanges();
  const svg = useRef<SVGSVGElement>(null);
  useGlidingShips(svg, version);
  const game = table.game;
  if (!game) {
    return null;
  }
  const galactica = game.galactica;
  const locations = [...(galactica?.locations ?? []), ...(game.pegasus?.locations ?? []), ...(game.cylonFleet?.locations ?? [])];
  const ships = [...(galactica?.ships ?? []), ...(game.cylonFleet?.ships ?? [])];
  const actingCharacter = game.players?.find((player) => player.number === game.turn?.actingPlayer)?.character ?? null;

  return (
    <svg ref={svg} className="board-svg" viewBox={`0 0 ${BOARD_WIDTH} ${BOARD_HEIGHT}`} role="img" aria-label="the board">
      <image href={boardUrl} x={0} y={0} width={BOARD_WIDTH} height={BOARD_HEIGHT} className="board-image" />
      <SpaceSectorDefs />
      <SectionLabels />
      <Resources game={game} changes={changes} version={version} />
      <Tracks game={game} changes={changes} version={version} />
      <Reserves game={game} />
      <DeckRack game={game} />
      <Objective game={game} />
      <FreeSpace game={game} />
      <CriticalDamage game={game} changes={changes} />

      {locations.map((location) => {
        const name = location.location as Location;
        const place = LAYOUT[name];
        if (!place) {
          return null;
        }
        const targetKey = `location:${name}`;
        const lit = offer.targets.get(targetKey);
        const isTarget = lit !== undefined;
        const picked = offer.picked.has(targetKey);
        const flash = flashed.has(targetKey);
        const act = offer.acts.get(name);
        const space = place.area === 'galacticaSpace' || place.area === 'cylonFleetSpace';
        const destroyed = (place.area === 'colonialOne' && (galactica?.colonialOneDestroyed ?? false))
          || (place.area === 'pegasus' && (game.pegasus?.destroyed ?? false));
        // the location's card, large enough to read, on hover; the space areas have none
        const card = locationArt(name);
        return (
          <g
            key={name}
            className={[
              'location',
              place.area,
              location.damaged ? 'damaged' : '',
              destroyed ? 'destroyed' : '',
              isTarget ? 'target' : '',
              picked ? 'picked' : '',
              flash ? 'flash' : '',
              changes.damaged.includes(name) ? 'just-damaged' : '',
            ].join(' ')}
            data-location={name}
            onClick={isTarget ? (event) => onTarget({ type: 'location', location: name }, anchorOf(event)) : undefined}
            role={isTarget ? 'button' : undefined}
            aria-label={isTarget ? constantLabel('Location', name) : undefined}
          >
            {lit && <TargetHint text={hintOf(lit, table)} />}
            <InTarget value={isTarget}>
              {/* a space area has no frame: it lights as a whole while it is a target, picked or flashed */}
              {!space && <polygon className="frame" points={cutBox(place.x - 6, place.y - 6, place.width + 12, place.height + 12, outsideCut(LOCATION_CUT, 6))} />}
              {space && (isTarget || picked || flash) && <SpaceSector name={name} model={place.area === 'cylonFleetSpace' ? 'basestar' : 'galactica'} />}
              {space ? (
                <Ships place={place} ships={ships.filter((ship) => ship.location === name)} toMiss={game.turn?.raidersToMiss?.[name] ?? 0} avoid={LAUNCH_TUBES[name]} />
              ) : (
                <LocationMarks place={place} destroyed={destroyed} engineRoom={name === 'ENGINE_ROOM' && (game.pegasus?.engineRoomActivated ?? false)} />
              )}
              {/* under the standees, which show their own cards */}
              {card && <rect className="location-hotspot" x={place.x} y={place.y} width={place.width} height={place.height} {...previewHandlers(card)} />}
              <Standees place={place} title={TITLES[name]} characters={(location.characters ?? []) as Character[]} acting={actingCharacter} nameOf={table.playerName} game={game} />
              {!space && location.damaged && <DamagedLabel place={place} title={TITLES[name]} />}
              {act && (
                <g
                  className="act"
                  role="button"
                  aria-label="Act"
                  onClick={(event) => {
                    event.stopPropagation();
                    onTarget({ type: 'kind', kind: act.kind }, anchorOf(event));
                  }}
                >
                  <TargetHint text={hintOf(act.moves, table)} />
                  <polygon points={notchBox(place.x + place.width + ACT_OUT - ACT_WIDTH, place.y - ACT_HEIGHT / 2, ACT_WIDTH, ACT_HEIGHT, ACT_CUT)} />
                  <text x={place.x + place.width + ACT_OUT - ACT_WIDTH / 2} y={place.y + ACT_FONT * 0.36} textAnchor="middle" fontSize={ACT_FONT}>
                    Act
                  </text>
                </g>
              )}
            </InTarget>
          </g>
        );
      })}
      <Deltas changes={changes} version={version} />
    </svg>
  );
}

// What changed with the last game message floats up where it shows: the resources and the distance. Keyed by the
// version, so each change plays once.
function Deltas({ changes, version }: { changes: Changes; version: number }) {
  return (
    <g className="deltas" aria-hidden="true">
      {changes.resources.map(({ resource, delta }) => (
        <text
          key={`${resource}-${version}`}
          className={`delta ${delta < 0 ? 'loss' : 'gain'}`}
          x={RESOURCES[resource].x + RESOURCES[resource].width / 2}
          y={RESOURCES[resource].y - 14}
          textAnchor="middle"
        >
          {signed(delta)} {resourceLabel(resource)}
        </text>
      ))}
      {changes.distance > 0 && (
        <text key={`distance-${version}`} className="delta gain" x={DISTANCE.x + DISTANCE.width / 2} y={DISTANCE.y - 16} textAnchor="middle">
          {signed(changes.distance)} distance
        </text>
      )}
    </g>
  );
}

// A ship that moved glides from where it was: its last place is kept by id, and the new one starts there (FLIP). A
// snapshot (no previous game) only notes the places.
function useGlidingShips(svg: React.RefObject<SVGSVGElement | null>, version: number) {
  const places = useRef(new Map<string, { x: number; y: number }>());
  useLayoutEffect(() => {
    const root = svg.current;
    if (!root) {
      return;
    }
    const animate = useGameStore.getState().previous !== null;
    const next = new Map<string, { x: number; y: number }>();
    root.querySelectorAll<SVGGraphicsElement>('[data-ship]').forEach((element) => {
      const id = element.dataset.ship ?? '';
      let box: { x: number; y: number };
      try {
        box = element.getBBox();
      } catch {
        return;
      }
      next.set(id, { x: box.x, y: box.y });
      const before = places.current.get(id);
      const dx = before ? before.x - box.x : 0;
      const dy = before ? before.y - box.y : 0;
      if (animate && (dx !== 0 || dy !== 0) && typeof element.animate === 'function') {
        element.animate([{ transform: `translate(${dx}px, ${dy}px)` }, { transform: 'translate(0, 0)' }], { duration: 650, easing: 'ease-in-out' });
      }
    });
    places.current = next;
  }, [svg, version]);
}

// A lit piece takes the click before the location under it.
function targetHandlers(target: Target, onTarget: (target: Target, anchor: { x: number; y: number }) => void) {
  return {
    role: 'button',
    onClick: (event: React.MouseEvent) => {
      event.stopPropagation();
      onTarget(target, anchorOf(event));
    },
  };
}

// like the badges on the players' mats: a chip with its top left and bottom right corners cut, in greys here so it stays
// out of the way; the board's font is about 0.62 of its size a letter, its letters 0.08 of it apart
const LABEL_HEIGHT = 30;
const LABEL_FONT = 15;
const LABEL_LETTER = 0.7;
const LABEL_PAD = 12;
const LABEL_CUT = 7;

function SectionLabels() {
  return (
    <g className="section-labels">
      {(Object.keys(BOARD_LABELS) as BoardLabel[]).map((key) => {
        const name = BOARD_LABELS[key];
        const at = LABELS[key];
        const width = name.length * LABEL_FONT * LABEL_LETTER + 2 * LABEL_PAD;
        return (
          <g key={key} className="section-label" data-label={key}>
            <polygon points={notchBox(at.x - width / 2, at.y - LABEL_HEIGHT / 2, width, LABEL_HEIGHT, LABEL_CUT)} />
            <text x={at.x} y={at.y + LABEL_FONT * 0.36} textAnchor="middle" fontSize={LABEL_FONT}>
              {name.toUpperCase()}
            </text>
          </g>
        );
      })}
    </g>
  );
}

// a section label's chip in red, its corners cut deeper, and at each end a band of the hazard stripes that the printed
// frames of the Sickbay and the Brig have, in red and black
const CRITICAL_FONT = 22;
const CRITICAL_CUT = 9;
const CRITICAL_BAND = 18;
const CRITICAL_PAD = 10;
const HAZARD_STRIPES = 14;

/**
 * A warning plate on the hull plating above the Armory, between the Research Lab and the Brig, from 4 damaged
 * Galactica locations on. Its words are fitted between the bands whatever the font, and it flickers on with the
 * message that made the damage critical. Hovering it explains that 6 destroy Galactica, in the table's popover.
 */
function CriticalDamage({ game, changes }: { game: GameProjection; changes: Changes }) {
  if (!isCriticallyDamaged(game)) {
    return null;
  }
  return (
    <RevealGroup id="critical-damage" title={CRITICAL_DAMAGE_LABEL} sections={[{ title: '', cards: [{ art: null, label: CRITICAL_DAMAGE_EXPLAINED }] }]}>
      <CriticalDamagePlate critical={changes.critical} />
    </RevealGroup>
  );
}

function CriticalDamagePlate({ critical }: { critical: boolean }) {
  const { x, y, width, height } = SLOTS.criticalDamage;
  const [left, top, right, bottom] = [x, y, x + width, y + height];
  const plate = [
    [left + CRITICAL_CUT, top],
    [right, top],
    [right, bottom - CRITICAL_CUT],
    [right - CRITICAL_CUT, bottom],
    [left, bottom],
    [left, top + CRITICAL_CUT],
  ];
  const leftBand = [plate[0], [left + CRITICAL_BAND, top], [left + CRITICAL_BAND, bottom], plate[4], plate[5]];
  const rightBand = [[right - CRITICAL_BAND, top], plate[1], plate[2], plate[3], [right - CRITICAL_BAND, bottom]];
  return (
    <g className={critical ? 'critical-damage just-critical' : 'critical-damage'} data-label="criticalDamage" role="img" aria-label={CRITICAL_DAMAGE_EXPLAINED}>
      <defs>
        <pattern id="critical-damage-hazard" width={HAZARD_STRIPES} height={HAZARD_STRIPES} patternUnits="userSpaceOnUse" patternTransform="rotate(45)">
          <rect className="hazard-dark" width={HAZARD_STRIPES} height={HAZARD_STRIPES} />
          <rect className="hazard-red" width={HAZARD_STRIPES / 2} height={HAZARD_STRIPES} />
        </pattern>
      </defs>
      <polygon className="plate" points={svgPoints(plate)} />
      <polygon className="hazard" points={svgPoints(leftBand)} fill="url(#critical-damage-hazard)" />
      <polygon className="hazard" points={svgPoints(rightBand)} fill="url(#critical-damage-hazard)" />
      {/* the outline over the bands, so it runs unbroken */}
      <polygon className="rim" points={svgPoints(plate)} />
      <text
        x={x + width / 2}
        y={y + height / 2 + CRITICAL_FONT * 0.36}
        textAnchor="middle"
        fontSize={CRITICAL_FONT}
        textLength={width - 2 * (CRITICAL_BAND + CRITICAL_PAD)}
        lengthAdjust="spacing"
      >
        {CRITICAL_DAMAGE_LABEL.toUpperCase()}
      </text>
    </g>
  );
}

const svgPoints = (points: number[][]) => points.map(([x, y]) => `${x},${y}`).join(' ');

function Resources({ game, changes, version }: { game: GameProjection; changes: Changes; version: number }) {
  return (
    <g className="resources">
      <ShieldDefs />
      {RESOURCE_NAMES.map((resource) => (
        <ResourceSlot key={resource} game={game} resource={resource} changes={changes} version={version} />
      ))}
    </g>
  );
}

/**
 * A resource's gauge, and while "Preventive Policy" makes its next loss this turn smaller a shield around it, which
 * explains that in the table's popover. The shield fades in with the message that played the card, and out with the one
 * whose loss it took, as a track's marker does.
 */
function ResourceSlot({ game, resource, changes, version }: { game: GameProjection; resource: ResourceName; changes: Changes; version: number }) {
  const box = RESOURCES[resource];
  const reduction = lossReduction(game, resource);
  const explained = lossReductionExplained(resource, reduction);
  const handlers = useRevealHandlers(
    `loss-reduction-${resource}`,
    constantLabel('SkillCardType', LOSS_REDUCTION_CARD),
    reduction > 0 ? [{ title: '', cards: [{ art: null, label: explained }] }] : [],
  );
  return (
    <g {...handlers}>
      {reduction > 0 && <Shield resource={resource} box={box} className={changes.shieldsRaised.includes(resource) ? 'shield raised' : 'shield'} label={explained} />}
      {reduction === 0 && changes.shieldsSpent.includes(resource) && <Shield key={version} resource={resource} box={box} className="shield spent" />}
      <Gauge resource={resource} value={game.galactica?.[resource] ?? null} box={box} />
    </g>
  );
}

// the shield reaches past the gauge's box on every side, and short of the next gauge's shield
const SHIELD_PAD_X = 14;
const SHIELD_PAD_Y = 12;
// the hexagons of the field, flat on top: a hexagon and the edge to the next column tile it
const CELL = 7;
const CELL_HEIGHT = Math.sqrt(3) * CELL;

// The field's gradient, its cells and the mask that keeps them to its edge, once for every shield: each is drawn in its
// shield's own box.
function ShieldDefs() {
  const half = CELL_HEIGHT / 2;
  return (
    <defs>
      <radialGradient id="shield-field">
        <stop offset="0%" stopColor="#8fd0ff" stopOpacity={0} />
        <stop offset="62%" stopColor="#8fd0ff" stopOpacity={0.02} />
        <stop offset="100%" stopColor="#8fd0ff" stopOpacity={0.16} />
      </radialGradient>
      <radialGradient id="shield-edge-fade">
        <stop offset="35%" stopColor="#000" />
        <stop offset="100%" stopColor="#fff" />
      </radialGradient>
      <mask id="shield-edge" maskContentUnits="objectBoundingBox">
        <rect width={1} height={1} fill="url(#shield-edge-fade)" />
      </mask>
      <pattern id="shield-cells" width={3 * CELL} height={CELL_HEIGHT} patternUnits="userSpaceOnUse">
        <path
          className="shield-cell"
          d={`M0,${half} L${CELL / 2},0 L${1.5 * CELL},0 L${2 * CELL},${half} L${1.5 * CELL},${CELL_HEIGHT} L${CELL / 2},${CELL_HEIGHT} Z M${2 * CELL},${half} L${3 * CELL},${half}`}
        />
      </pattern>
    </defs>
  );
}

function Shield({ resource, box, className, label }: { resource: ResourceName; box: Box; className: string; label?: string }) {
  const [x, y, width, height] = [box.x - SHIELD_PAD_X, box.y - SHIELD_PAD_Y, box.width + 2 * SHIELD_PAD_X, box.height + 2 * SHIELD_PAD_Y];
  const radius = height / 2;
  const outline = `M${x + radius},${y} H${x + width - radius} A${radius},${radius} 0 0 1 ${x + width - radius},${y + height} H${x + radius} A${radius},${radius} 0 0 1 ${x + radius},${y} Z`;
  return (
    <g className={className} data-shield={resource} {...(label ? { role: 'img', 'aria-label': label } : { 'aria-hidden': true })}>
      <path className="shield-field" d={outline} fill="url(#shield-field)" />
      <path className="shield-cells" d={outline} fill="url(#shield-cells)" mask="url(#shield-edge)" />
      <path className="shield-rim" d={outline} />
    </g>
  );
}

// the icon right-aligned in its place, so each strip starts as far from it; the printed dials go up to 15: a pip for
// each, as high as the resource's box, in fives a little apart
const ICON_WIDTH = 54;
// the phoenix is taller than wide, so it stands taller than the others to look as large
const ICON_HEIGHT: Record<ResourceName, number> = { fuel: 28, food: 28, morale: 42, population: 28 };
const ICON_GAP = 8;
const PIPS = 15;
const PIP_WIDTH = 6;
const PIP_GAP = 3;
const FIVES_GAP = 4;
// the amount hangs off the box's bottom left corner, as a deck's count does, and covers no icon: it ends left of where
// the narrow ones start (the phoenix 19 in) and starts under where the battlestar ends (39 down); growing left, it stays
// short of the gauge before and its shield
const AMOUNT_SIZE = 24;
const AMOUNT_RIGHT = 16;
const AMOUNT_TOP = 40;

/**
 * A resource as its icon, a pip after it for each of its amount, the red zone's pips red, and the amount in a chip at its
 * corner; while the amount is in the red zone the pips glow red and the chip turns red. Hovering anywhere on its box
 * shows its name and amount.
 */
function Gauge({ resource, value, box }: { resource: ResourceName; value: number | null; box: Box }) {
  const label = resourceLabel(resource);
  const left = box.x + ICON_WIDTH + ICON_GAP;
  return (
    <g className={inRedZone(resource, value) ? 'gauge red-zone' : 'gauge'} data-gauge={resource} role="img" aria-label={`${label}: ${value ?? 'unknown'}`}>
      {/* takes the hover over the gaps too */}
      <rect className="gauge-hit" x={box.x - 6} y={box.y - 6} width={box.width + 12} height={box.height + 12} />
      <image
        href={resourceIconUrl(resource)}
        x={box.x}
        y={box.y + (box.height - ICON_HEIGHT[resource]) / 2}
        width={ICON_WIDTH}
        height={ICON_HEIGHT[resource]}
        preserveAspectRatio="xMaxYMid meet"
      />
      {/* only the pips up to the amount: the box keeps its place and the hover */}
      <g className="pips">
        {Array.from({ length: Math.min(Math.max(value ?? 0, 0), PIPS) }, (_, index) => {
          const pip = index + 1;
          return (
            <rect
              key={pip}
              className={inRedZone(resource, pip) ? 'pip red' : 'pip'}
              x={left + index * (PIP_WIDTH + PIP_GAP) + Math.floor(index / 5) * FIVES_GAP}
              y={box.y}
              width={PIP_WIDTH}
              height={box.height}
            />
          );
        })}
      </g>
      {value !== null && <Count x={box.x + AMOUNT_RIGHT} y={box.y + AMOUNT_TOP} value={value} size={AMOUNT_SIZE} align="end" className="resource-amount" />}
      <Count x={box.x + box.width / 2} y={box.y - 50} value={`${label} ${value ?? '—'}`} size={26} align="middle" className="resource-tip" />
    </g>
  );
}

const TRACK_SPACES: Record<Track, Record<string, Point>> = { JumpPreparation: JUMP_TRACK, Pursuit: PURSUIT_TRACK };

function Tracks({ game, changes, version }: { game: GameProjection; changes: Changes; version: number }) {
  // the centurions of a space stand side by side
  const boarding = new Map<string, number>();
  for (const centurion of game.galactica?.boardingParty ?? []) {
    if (centurion.position) {
      boarding.set(centurion.position, (boarding.get(centurion.position) ?? 0) + 1);
    }
  }
  const centurion = tokenArt('CENTURION');
  const panel = SLOTS.boardingParty;
  return (
    <g className="tracks">
      {TRACKS.map((track) => {
        const position = trackPosition(game, track);
        const at = position ? TRACK_SPACES[track][position] : undefined;
        if (!position || !at) {
          return null;
        }
        // a marker that moved with the last game message fades out of the space it left, then in on its new one; keyed
        // by the version, so each move plays once
        const from = changes.tracks.find((change) => change.track === track)?.from;
        const left = from ? TRACK_SPACES[track][from] : undefined;
        return (
          <g key={track}>
            {left && <Marker key={`left-${version}`} track={track} at={left} size={88} leaving />}
            <Marker key={left ? `at-${version}` : 'at'} track={track} position={position} at={at} size={88} label={constantLabel(track, position)} arriving={!!left} />
          </g>
        );
      })}
      {/* the track isn't printed: it lies over the hull only while a centurion is on it */}
      {boarding.size > 0 && (
        <g className="boarding" data-track="BoardingParty">
          <image href={boardingPartyUrl} x={panel.x} y={panel.y} width={panel.width} height={panel.height} />
          {[...boarding.entries()].map(([position, count]) => {
            const at = BOARDING_TRACK[position];
            return at ? (
              <g key={position} className="centurions" data-position={position} aria-label={`${count} centurion${count > 1 ? 's' : ''} at ${constantLabel('BoardingParty', position)}`}>
                {centurion ? (
                  Array.from({ length: Math.min(count, 3) }, (_, index) => (
                    <SvgArt key={index} art={centurion} x={at.x - 32 + index * 8} y={at.y - 50 - index * 10} width={64} height={99} preview={false} className="centurion" />
                  ))
                ) : (
                  <circle className="centurion" cx={at.x} cy={at.y} r={30} />
                )}
                {count > 1 && <Count x={at.x + 36} y={at.y - 86} value={count} size={24} align="end" />}
              </g>
            ) : null;
          })}
        </g>
      )}
    </g>
  );
}

// the printed spaces of the Jump Preparation and Pursuit tracks: 79 pixels, their corners cut by 12
const TRACK_SPACE = 79;
const TRACK_SPACE_CUT = 12;

// the printed locations' corners are cut by 15, and the rings around the ships by about as much as the table's buttons
// at a usual height
const LOCATION_CUT = 15;
const RING_CUT = 12;
// a location action's "Act" chip lies across the top right corner of its location's frame, a little past its side
const ACT_WIDTH = 100;
const ACT_HEIGHT = 44;
const ACT_FONT = 24;
const ACT_CUT = 10;
const ACT_OUT = 12;
// how far the halo of a civilian ship the viewer looked at reaches past its pile
const HALO_GAP = 7;

// the portraits' top corners are cut by 14 of their 87 pixels, their bottom is square. The ring around a standee lies
// this far out, the middle of its stroke, which is twice as wide (styles.css)
const PORTRAIT_CUT = 14 / 87;
const TOKEN_RING_OUT = 2.5;

function topCutBox(left: number, top: number, width: number, height: number, cut: number): string {
  const [right, bottom] = [left + width, top + height];
  return [
    [left + cut, top],
    [right - cut, top],
    [right, top + cut],
    [right, bottom],
    [left, bottom],
    [left, top + cut],
  ]
    .map(([x, y]) => `${x},${y}`)
    .join(' ');
}

/** An outline parallel to a box with corners cut by `cut`, moved out by `out`: its cut grows by out times (2 - √2). */
function outsideCut(cut: number, out: number): number {
  return cut + out * (2 - Math.SQRT2);
}

function cutBox(left: number, top: number, width: number, height: number, cut: number): string {
  const [right, bottom] = [left + width, top + height];
  return [
    [left + cut, top],
    [right - cut, top],
    [right, top + cut],
    [right, bottom - cut],
    [right - cut, bottom],
    [left + cut, bottom],
    [left, bottom - cut],
    [left, top + cut],
  ]
    .map(([x, y]) => `${x},${y}`)
    .join(' ');
}

/** Cut at the top left and the bottom right only, like the board's chips and the mats' badges. */
function notchBox(left: number, top: number, width: number, height: number, cut: number): string {
  const [right, bottom] = [left + width, top + height];
  return [
    [left + cut, top],
    [right, top],
    [right, bottom - cut],
    [right - cut, bottom],
    [left, bottom],
    [left, top + cut],
  ]
    .map(([x, y]) => `${x},${y}`)
    .join(' ');
}

/**
 * A highlight around a track's space, its corners cut as the space's, at the same 45 degrees. The one `leaving` the
 * space the marker moved from only fades out, and names no space.
 */
function Marker(props: { track: string; at: Point; size: number } & ({ leaving: true } | { position: string; label: string; arriving: boolean })) {
  const { track, at, size } = props;
  const cut = outsideCut(TRACK_SPACE_CUT, (size - TRACK_SPACE) / 2);
  const polygon = <polygon points={cutBox(at.x - size / 2, at.y - size / 2, size, size, cut)} />;
  const className = `marker marker-${track.toLowerCase()}`;
  if ('leaving' in props) {
    return (
      <g className={`${className} leaving`} aria-hidden="true">
        {polygon}
      </g>
    );
  }
  return (
    <g className={props.arriving ? `${className} arriving` : className} data-track={track} data-position={props.position}>
      <title>{props.label}</title>
      {polygon}
    </g>
  );
}

// The supply in the Cylon reserves, a pile per kind side by side: where the pile lies and the size of its pieces.
const SUPPLY: { type: string; x: number; size: [number, number] }[] = [
  { type: 'BASESTAR', x: 1356, size: [110, 58] },
  { type: 'RAIDER', x: 1492, size: [64, 42] },
  { type: 'HEAVY_RAIDER', x: 1602, size: [86, 27] },
  { type: 'CENTURION', x: 1730, size: [32, 50] },
];

function Reserves({ game }: { game: GameProjection }) {
  const supply = game.cylonSupply;
  const counts: Record<string, number> = {
    BASESTAR: supply?.basestars ?? 0,
    RAIDER: supply?.raiders ?? 0,
    HEAVY_RAIDER: supply?.heavyRaiders ?? 0,
    CENTURION: supply?.centurions ?? 0,
  };
  const cylon = SLOTS.cylonReserves;
  const reserves = inset(SLOTS.shipReserves, 14, 24);
  // the civilian ships lie face down at the right end of the ship reserves
  const civilians = { ...reserves, x: reserves.x + reserves.width - CIVILIAN_PILE, width: CIVILIAN_PILE };
  return (
    <g className="reserves">
      <g data-slot="reserves">
        <ShipPiles box={{ ...reserves, width: reserves.width - CIVILIAN_PILE - 18 }} ships={game.galactica?.reserves ?? []} />
        <DeckPile deck={game.decks?.find((deck) => deck.deck === 'CIVILIAN_SHIPS')} slot={civilians} back={shipArt('CIVILIAN')} ships />
      </g>
      <g data-slot="damaged-vipers">
        <ShipPiles box={inset(SLOTS.damagedVipers, 14, 24)} ships={game.galactica?.damagedVipers ?? []} />
      </g>
      <g data-slot="cylon-supply">
        {SUPPLY.map(({ type, x, size }) => (
          <CountedPile key={type} type={type} count={counts[type]} x={x} y={cylon.y + (cylon.height - size[1]) / 2 + 6} size={size} />
        ))}
      </g>
    </g>
  );
}

function inset(box: Box, dx: number, dy: number): Box {
  return { x: box.x + dx, y: box.y + dy, width: box.width - 2 * dx, height: box.height - dy };
}

function DeckRack({ game }: { game: GameProjection }) {
  const deck = (id: string) => game.decks?.find((candidate) => candidate.deck === id);
  const rack = Object.entries(DECK_SLOTS).filter(([id]) => id !== 'MOTIVE' || (deck(id)?.size ?? 0) > 0);
  return (
    <g className="deck-rack">
      {rack.map(([id, slot]) => (
        <DeckPile key={id} deck={deck(id)} slot={slot} back={deckBackArt(id) ?? skillBackArt()} extra={id === 'LOYALTY' ? deck('LOYALTY_NOT_CYLON') : undefined} />
      ))}
      {/* each face-up discard pile lies over its deck, clear of the next one */}
      {rack
        .filter(([id]) => !FACEDOWN_DISCARDS.has(id))
        .map(([id, slot]) => (
          <Discard key={id} deck={deck(id)} slot={{ ...slot, x: slot.x + slot.width * 0.3, y: slot.y + 6 }} />
        ))}
    </g>
  );
}

function Objective({ game }: { game: GameProjection }) {
  const slot = SLOTS.objective;
  const objective = cardArt('ObjectiveCard', game.objective);
  const destinations = game.destinations ?? [];
  // the strips close up when more cards are reached than the printed space holds
  const strip = destinations.length > DISTANCE.count ? (DISTANCE.strip * DISTANCE.count) / destinations.length : DISTANCE.strip;
  return (
    <g className="objective">
      <RevealGroup id="distance" title="Destinations reached" sections={[{ title: 'Reached, first first', cards: destinations.map((card) => ({ art: cardArt('DestinationCard', card), label: constantLabel('DestinationCard', card) })) }]}>
        <g data-slot="distance">
          <rect className="hotspot" x={DISTANCE.x} y={DISTANCE.y} width={DISTANCE.width} height={Math.max(strip * destinations.length, DISTANCE.strip)} />
          {/* the later cards lie under the earlier ones, so each shows its own strip */}
          {destinations
            .map((card, index) => ({ card, index, art: cardArt('DestinationCard', card) }))
            .reverse()
            .map(({ card, index, art }) =>
              art ? (
                <SvgArt key={`${card}-${index}`} art={art} x={DISTANCE.x} y={DISTANCE.y + (index + 1) * strip - slot.height} width={DISTANCE.width} height={slot.height} className="card" preview={false} />
              ) : null,
            )}
          {objective && <SvgArt art={objective} x={slot.x} y={slot.y} width={slot.width} height={slot.height} className="card" />}
          <Count x={DISTANCE.x + DISTANCE.width + 8} y={DISTANCE.y + strip * destinations.length + 6} value={game.distanceTraveled} size={30} align="end" accent />
        </g>
      </RevealGroup>
    </g>
  );
}

function pileCards(cards: unknown[], kind: string | null): RevealCard[] {
  return cards.map((card) => ({
    art: deckCardArt(card, kind),
    label: kind === 'CivilianShip' ? `${cardLabel(card)}: ${cargoText(card as CivilianShip)}` : cardLabel(card),
  }));
}

// The draw pile top first, which only a sandbox sees, and the top of the discard pile, face up or not, with the pile's
// size: no one sees the cards under it.
export function deckSections(deck: DeckProjection | undefined): RevealSection[] {
  if (!deck) {
    return [];
  }
  const kind = deckCards(deck.deck);
  const name = constantLabel('DeckId', deck.deck);
  return [
    { title: `${name}: draw pile, top first`, cards: pileCards(deck.drawPile ?? [], kind), hidden: true },
    {
      title: `${name}: top of discard pile`,
      count: deck.discardSize,
      cards: pileCards(deck.discardTop === null ? [] : [deck.discardTop], kind),
      hidden: FACEDOWN_DISCARDS.has(deck.deck ?? ''),
    },
  ];
}

function DeckPile({ deck, slot, back, ships = false, extra }: {
  deck: DeckProjection | undefined;
  slot: Box;
  back: ArtRef | null;
  ships?: boolean;
  extra?: DeckProjection | undefined;
}) {
  if (!deck) {
    return null;
  }
  const sections = [...deckSections(deck), ...deckSections(extra)];
  const count = deck.size + (extra?.size ?? 0);
  if (ships) {
    const [width, height] = SHIP_SIZE.CIVILIAN.map((side) => side * RESERVE_SCALE);
    const shown = Math.min(count, CIVILIAN_SHOWN);
    const step = PILE_STEP * RESERVE_SCALE;
    return (
      <RevealGroup id={`deck-${deck.deck}`} title={constantLabel('DeckId', deck.deck)} sections={sections}>
        <g className="deck-slot" data-deck={deck.deck} data-pile="draw">
          <rect className="hotspot" x={slot.x} y={slot.y - 10} width={slot.width} height={slot.height} />
          {back &&
            Array.from({ length: shown }, (_, index) => (
              <SvgArt key={index} art={back} x={slot.x + index * step} y={slot.y + (shown - 1 - index) * 6} width={width} height={height} className="piece" preview={false} />
            ))}
          <Count x={slot.x + width + Math.max(shown - 1, 0) * step + 8} y={slot.y - 18} value={count} size={24} align="end" />
        </g>
      </RevealGroup>
    );
  }
  return (
    <RevealGroup id={`deck-${deck.deck}`} title={constantLabel('DeckId', deck.deck)} sections={sections}>
      <g className="deck-slot" data-deck={deck.deck} data-pile="draw">
        <rect className="hotspot" x={slot.x} y={slot.y} width={slot.width} height={slot.height} />
        {back && count > 0 && <SvgArt art={back} x={slot.x + 3} y={slot.y + 3} width={slot.width - 6} height={slot.height - 6} className="card" preview={false} />}
        {/* a count past 2 digits (the Crisis deck's) grows to the left, into the gap before the deck, clear of its own
            discard pile; a digit is 0.56 of the size, as in Count */}
        <Count x={slot.x - 8 - Math.max(String(count).length - 2, 0) * 26 * 0.56} y={slot.y + slot.height - 34} value={count} size={26} />
      </g>
    </RevealGroup>
  );
}

function Discard({ deck, slot }: { deck: DeckProjection | undefined; slot: Box }) {
  if (!deck) {
    return null;
  }
  const top = deck.discardTop;
  const art = top !== null ? deckCardArt(top, deckCards(deck.deck)) : null;
  if (!art) {
    return null;
  }
  return (
    <RevealGroup id={`discard-${deck.deck}`} title="Top of discard pile" sections={[{ ...deckSections(deck)[1], title: 'Discarded cards' }]}>
      <g className="deck-slot" data-deck={deck.deck} data-pile="discard">
        <SvgArt art={art} x={slot.x} y={slot.y} width={slot.width} height={slot.height} className="card" preview={false} />
        {/* its count at the top, clear of the next deck's count at the bottom */}
        {deck.discardSize > 1 && <Count x={slot.x + slot.width + 6} y={slot.y - 10} value={deck.discardSize} size={22} align="end" />}
      </g>
    </RevealGroup>
  );
}

function FreeSpace({ game }: { game: GameProjection }) {
  const slot = SLOTS.inPlay;
  return (
    <g className="free-space">
      <g className="in-play" data-slot="in-play">
        {(game.crisisCardsInPlay ?? []).map((type, index) => {
          const art = skillCheckArt(type);
          return art ? <SvgArt key={`${type}-${index}`} art={art} x={slot.x + index * 30} y={slot.y} width={slot.width} height={slot.height} className="card kept" /> : null;
        })}
      </g>
    </g>
  );
}

// The ship cuts: everything on the board but its model, once for every space area.
function SpaceSectorDefs() {
  return (
    <defs>
      {(Object.keys(SHIP_OUTLINES) as ShipModel[]).map((model) => (
        <clipPath key={model} id={`ship-cut-${model}`}>
          <path clipRule="evenodd" d={`M0,0H${BOARD_WIDTH}V${BOARD_HEIGHT}H0Z${SHIP_OUTLINES[model]}`} />
        </clipPath>
      ))}
    </defs>
  );
}

// a lit space area's glow from its outer side (0) to the centre its lines converge on (1): most of it near the outside
const SECTOR_FADE: [offset: number, opacity: number][] = [
  [0, 1],
  [0.3, 0.35],
  [0.6, 0.08],
  [1, 0],
];

/**
 * Where a space area's glow starts and where it ends: on its outer side, and at the centre its lines converge on (the
 * polygon's first point). The outer side runs between the two lines' ends (its second and last points), and the glow
 * crosses it square, so the whole side is as bright.
 */
function sectorAxis(points: string): { outside: Point; centre: Point } {
  const corners = points.split(' ').map((point) => point.split(',').map(Number));
  const [[cx, cy], [x1, y1], [x2, y2]] = [corners[0], corners[1], corners[corners.length - 1]];
  const [dx, dy] = [x2 - x1, y2 - y1];
  const along = ((cx - x1) * dx + (cy - y1) * dy) / (dx * dx + dy * dy);
  return { outside: { x: x1 + along * dx, y: y1 + along * dy }, centre: { x: cx, y: cy } };
}

/**
 * A lit space area: the whole of it the sector lines cut out, glowing from its outer side and fading out towards the
 * centre the areas converge on, cut off at the ship model it lies around. Its fill takes the click.
 */
function SpaceSector({ name, model }: { name: Location; model: ShipModel }) {
  const points = SPACE_SECTORS[name];
  if (!points) {
    return null;
  }
  const { outside, centre } = sectorAxis(points);
  const fade = `url(#space-sector-fade-${name})`;
  return (
    <g className={`space-sector ${model}`} clipPath={`url(#ship-cut-${model})`}>
      {/* inside the group, so its stops take the group's colour */}
      <linearGradient id={`space-sector-fade-${name}`} gradientUnits="userSpaceOnUse" x1={outside.x} y1={outside.y} x2={centre.x} y2={centre.y}>
        {SECTOR_FADE.map(([offset, opacity]) => (
          <stop key={offset} offset={offset} stopColor="currentColor" stopOpacity={opacity} />
        ))}
      </linearGradient>
      <clipPath id={`space-sector-${name}`}>
        <polygon points={points} />
      </clipPath>
      {/* the area clips the edge to its inner half */}
      <g clipPath={`url(#space-sector-${name})`}>
        <polygon className="sector-fill" points={points} fill={fade} />
        <polygon className="sector-edge" points={points} stroke={fade} />
      </g>
    </g>
  );
}

function LocationMarks({ place, destroyed, engineRoom }: { place: Place; destroyed: boolean; engineRoom: boolean }) {
  return (
    <>
      {destroyed && <rect className="destroyed-veil" x={place.x} y={place.y} width={place.width} height={place.height} rx={10} />}
      {engineRoom && <Count x={place.x + 10} y={place.y + 20} value="activated" size={26} accent />}
    </>
  );
}

// A damaged location's label, like the Engine Room's "activated": at the bottom of the panel its name is printed in,
// under the name (two lines of it leave room for no more than this size) and over the standees' feet.
const DAMAGED_SIZE = 24;

function DamagedLabel({ place, title }: { place: Place; title: Box | undefined }) {
  const bottom = title ? title.y + title.height - 2 : place.y + place.height - 10;
  return <Count x={place.x + place.width / 2} y={bottom - DAMAGED_SIZE * 1.44} value="damaged" size={DAMAGED_SIZE} align="middle" className="damaged-label" />;
}

// The standees stand on the printed name of their location, a little taller than its panel, so they reach up into the
// picture, side by side while they fit and overlapping when they don't. In a space area, where nothing is printed,
// they stand at the bottom. Hovering one shows the character sheet with the player's mat beside it. The acting
// player's standee has a red ring.
function Standees({ place, title, characters, acting, nameOf, game }: {
  place: Place;
  title: Box | undefined;
  characters: Character[];
  acting: Character | null;
  nameOf(playerNumber: number): string;
  game: GameProjection;
}) {
  const table = useTable();
  const { offer, onTarget } = useAnswering();
  const flashed = useFlash((state) => state.keys);
  const inTarget = useContext(InTarget);
  if (characters.length === 0) {
    return null;
  }
  const height = title ? title.height + 12 : 109;
  const width = (height * 74) / 109;
  const step = characters.length <= 1 ? 0 : Math.min(width + 4, (place.width - 8 - width) / (characters.length - 1));
  const left = place.x + (place.width - (width + step * (characters.length - 1))) / 2;
  const top = title ? title.y + title.height - height - 2 : place.y + place.height - height - 8;
  return (
    <>
      {characters.map((character, index) => {
        const art = characterArt(character);
        const player = game.players?.find((candidate) => candidate.character === character);
        const name = player ? nameOf(player.number) : constantLabel('Character', character);
        const x = left + index * step;
        const key = player ? `player:${player.number}` : '';
        const lit = player ? offer.targets.get(key) : undefined;
        const classes = ['character', character === acting ? 'acting' : '', lit ? 'target' : '', offer.picked.has(key) ? 'picked' : '', flashed.has(key) ? 'flash' : '']
          .join(' ')
          .trim();
        return (
          <g
            key={character}
            className={classes}
            data-character={character}
            {...(lit && player ? { ...targetHandlers({ type: 'player', playerNumber: player.number }, onTarget), 'aria-label': name } : {})}
          >
            {lit && <TargetHint text={hintOf(lit, table)} />}
            <InTarget value={inTarget || lit !== undefined}>
              {art ? (
                <>
                  <polygon
                    className="token-ring"
                    points={topCutBox(x - TOKEN_RING_OUT, top - TOKEN_RING_OUT, width + 2 * TOKEN_RING_OUT, height + 2 * TOKEN_RING_OUT, outsideCut(width * PORTRAIT_CUT, TOKEN_RING_OUT))}
                  />
                  <SvgArt art={art} x={x} y={top} width={width} height={height} title={name} previewExtra={player ? <PlayerMatOf playerNumber={player.number} /> : undefined} />
                </>
              ) : (
                <>
                  <rect x={place.x + 6} y={top + index * 40} width={place.width - 12} height={34} rx={14} />
                  <text x={place.x + place.width / 2} y={top + 24 + index * 40} textAnchor="middle">
                    {shortName(constantLabel('Character', character))}
                  </text>
                </>
              )}
            </InTarget>
          </g>
        );
      })}
    </>
  );
}

// The size of each ship's image on the board, in the proportions of the scans, and the order the ships of a space area
// lie in: the Cylon ships first.
const SHIP_SIZE: Record<string, [number, number]> = {
  BASESTAR: [214, 112],
  HEAVY_RAIDER: [122, 38],
  RAIDER: [82, 54],
  VIPER: [104, 52],
  VIPER_MARK_VII: [104, 58],
  RAPTOR: [88, 54],
  ASSAULT_RAPTOR: [72, 80],
  CIVILIAN: [84, 81],
  CENTURION: [44, 68],
};
const SHIP_ORDER = Object.keys(SHIP_SIZE);
const PILE_STEP = 12;
const PILE_MAX = 4;
// A ship is as large in every space area of a board, alone or piled: a basestar just fits the strips at Galactica's bow
// and stern, and the areas around the Cylon Fleet board's basestar are smaller.
const SPACE_SCALE: Record<'galacticaSpace' | 'cylonFleetSpace', number> = { galacticaSpace: 0.8, cylonFleetSpace: 0.5 };
// the reserves are a narrow strip: smaller ships
const RESERVE_SCALE = 0.7;
// the civilian ships' pile at the end of the reserves: as many as it shows, and its width
const CIVILIAN_SHOWN = 3;
const CIVILIAN_PILE = (SHIP_SIZE.CIVILIAN[0] + (CIVILIAN_SHOWN - 1) * PILE_STEP) * RESERVE_SCALE;

interface ShipGroup {
  type: string;
  ships: ShipProjection[];
}

/** A pilot or damage sets a ship apart. The others pile up by type. */
export function groupShips(ships: ShipProjection[]): ShipGroup[] {
  const groups: ShipGroup[] = [];
  const piles = new Map<string, ShipGroup>();
  const sorted = [...ships].sort((a, b) => SHIP_ORDER.indexOf(a.type ?? '') - SHIP_ORDER.indexOf(b.type ?? '') || a.id - b.id);
  for (const ship of sorted) {
    const type = ship.type ?? '';
    if (ship.pilot || (ship.damage ?? []).length > 0) {
      groups.push({ type, ships: [ship] });
      continue;
    }
    let pile = piles.get(type);
    if (!pile) {
      pile = { type, ships: [] };
      piles.set(type, pile);
      groups.push(pile);
    }
    pile.ships.push(ship);
  }
  return groups;
}

interface PlacedGroup {
  group: ShipGroup;
  x: number;
  y: number;
  width: number;
  height: number;
  step: number;
}

interface SizedPile {
  group: ShipGroup;
  width: number;
  height: number;
  // the room the pile takes: the ships stepping up to the right, a pilot's token above, damage tokens below
  outerWidth: number;
  outerHeight: number;
  pilot: number;
}

export function layOut(box: Box, groups: ShipGroup[], { scale = 1, centred = false }: { scale?: number; centred?: boolean } = {}): PlacedGroup[] {
  const step = PILE_STEP * scale;
  const gap = 18 * scale;
  const rowGap = 14 * scale;
  const piles: SizedPile[] = groups.map((group) => {
    const [width, height] = (SHIP_SIZE[group.type] ?? [90, 50]).map((side) => side * scale);
    const shown = Math.min(group.ships.length, PILE_MAX);
    const pilot = group.ships[0].pilot ? 30 : 0;
    const damage = (group.ships[0].damage ?? []).length > 0 ? 44 : 0;
    return { group, width, height, pilot, outerWidth: width + (shown - 1) * step, outerHeight: pilot + height + (shown - 1) * 6 + damage };
  });
  const rows: SizedPile[][] = [];
  for (const pile of piles) {
    const row = rows[rows.length - 1];
    const rowWidth = row ? row.reduce((sum, other) => sum + other.outerWidth + gap, 0) : 0;
    if (row && rowWidth + pile.outerWidth <= box.width) {
      row.push(pile);
    } else {
      rows.push([pile]);
    }
  }
  const heights = rows.map((row) => Math.max(...row.map((pile) => pile.outerHeight)));
  const total = heights.reduce((sum, height) => sum + height, 0) + rowGap * Math.max(rows.length - 1, 0);
  const placed: PlacedGroup[] = [];
  let y = centred ? box.y + (box.height - total) / 2 : box.y;
  rows.forEach((row, index) => {
    const width = row.reduce((sum, pile) => sum + pile.outerWidth, 0) + gap * (row.length - 1);
    let x = centred ? box.x + (box.width - width) / 2 : box.x;
    for (const pile of row) {
      const top = centred ? y + (heights[index] - pile.outerHeight) / 2 : y;
      placed.push({ group: pile.group, x, y: top + pile.pilot, width: pile.width, height: pile.height, step });
      x += pile.outerWidth + gap;
    }
    y += heights[index] + rowGap;
  });
  return placed;
}

// The part of a space area beside its printed launch tube, on the side with more room.
function besideTube(area: Box, tube: Box | undefined): Box {
  if (!tube) {
    return area;
  }
  const margin = 12;
  const left = tube.x - margin - area.x;
  const right = area.x + area.width - (tube.x + tube.width + margin);
  return left >= right ? { ...area, width: left } : { ...area, x: tube.x + tube.width + margin, width: right };
}

function Ships({ place, ships, toMiss, avoid }: { place: Place; ships: ShipProjection[]; toMiss: number; avoid?: Box }) {
  const scale = place.area === 'cylonFleetSpace' ? SPACE_SCALE.cylonFleetSpace : SPACE_SCALE.galacticaSpace;
  return (
    <g className="ships">
      {toMiss > 0 && <Count x={place.x + place.width - 10} y={place.y} value={`${toMiss} will miss`} size={26} align="end" accent />}
      <Piles placed={layOut(besideTube(place, avoid), groupShips(ships), { scale, centred: true })} stacks />
    </g>
  );
}

function ShipPiles({ box, ships }: { box: Box; ships: ShipProjection[] }) {
  return <Piles placed={layOut(box, groupShips(ships), { scale: RESERVE_SCALE })} />;
}

// Each pile with its count on it. Hovering civilian ships shows what each costs when destroyed, to whoever knows it:
// the players who looked at it, and a sandbox, each by its number in the pile, which the answers name it by too. A halo
// lies under a pile that holds a ship the viewer looked at (the asked player in a sandbox). In a space area (`stacks`),
// a stack with a lit ship is one target, ringed whole, as its ships lie too close to click one (from the fifth on, they
// hide under the fourth): a click picks its first lit ship, or lists a stack of civilian ships' lit ones to pick from. The
// reserves' piles keep a target per ship.
function Piles({ placed, stacks = false }: { placed: PlacedGroup[]; stacks?: boolean }) {
  const table = useTable();
  const { offer, onTarget, onStack, onUnpick } = useAnswering();
  const looked = new Set(knowingPlayer(table)?.knownCivilianShips ?? []);
  return (
    <>
      {placed.map(({ group, x, y, width, height, step }) => {
        const shown = Math.min(group.ships.length, PILE_MAX);
        const right = x + width + (shown - 1) * step;
        const known = group.ships.filter((ship) => ship.cargo);
        const halo = group.ships.some((ship) => looked.has(ship.id));
        const lit = group.ships.map((ship) => ship.id).filter((id) => offer.targets.has(`ship:${id}`));
        // the ships of it picked, which a click takes back
        const taken = group.ships.map((ship) => ship.id).filter((id) => offer.unpicks?.has(`ship:${id}`) ?? false);
        const stacked = stacks && group.ships.length > 1 && lit.length > 0;
        // a stack with a ship picked, or about which every answer is, shows picked whole: its ships lie too close to
        // outline one; still lit, its amber ring goes around the blue one
        const shownPicked = group.ships.filter((ship) => offer.picked.has(`ship:${ship.id}`)).map((ship) => ship.id);
        const stackPicked = stacks && group.ships.length > 1 && shownPicked.length > 0;
        // a stack lit by nothing but a pick: its click takes the pick back
        const unpicks = stacks && group.ships.length > 1 && lit.length === 0 && taken.length > 0 && !!onUnpick;
        // only civilian ships differ, by what they hold: any other stack is alike (one type, no pilot, no damage), so its
        // first lit ship is as good as any; a civilian stack lists its lit ships, and its picked ones to take back
        const lists = group.type === 'CIVILIAN' && lit.length > 0 && lit.length + taken.length > 1;
        const cargo: RevealSection[] =
          known.length === 0
            ? []
            : [
                {
                  title: 'Lost if destroyed',
                  cards: known.map((ship) => ({ art: null, label: constantLabel('ShipType', 'CIVILIAN'), icon: <CargoIcons cargo={ship.cargo!} />, number: table.civilianNumber(ship.id) ?? undefined })),
                  hidden: table.sandbox,
                },
              ];
        const pick = (event: React.MouseEvent) => {
          event.stopPropagation();
          if (lists && onStack) {
            onStack([...lit, ...taken], anchorOf(event));
          } else {
            onTarget({ type: 'ship', id: lit[0] }, anchorOf(event));
          }
        };
        const unpick = (event: React.MouseEvent) => {
          event.stopPropagation();
          taken.forEach((id) => onUnpick?.({ type: 'ship', id }));
        };
        const around = (gap: number) => cutBox(x - gap, y - gap, right - x + 2 * gap, height + (shown - 1) * 6 + 2 * gap, RING_CUT);
        return (
          <RevealGroup key={group.ships[0].id} id={`cargo-${group.ships[0].id}`} title={group.ships.length > 1 ? 'Civilian ships' : 'Civilian ship'} sections={cargo}>
            <g
              className={`ship-group ship-${group.type.toLowerCase()}${stacked ? ' ship-stack target' : unpicks ? ' ship-stack unpick' : ''}`}
              data-stack={group.ships.length > 1 ? group.ships[0].id : undefined}
              {...(stacked ? { role: 'button', onClick: pick } : unpicks ? { role: 'button', onClick: unpick } : {})}
            >
              {stacked && <TargetHint text={stackHint(lit, lists, offer, table)} />}
              {unpicks && <TargetHint text={UNPICK_HINT} />}
              {halo && <polygon className="known-halo" points={around(HALO_GAP)} />}
              {stacked && <polygon className="target-ring" points={around(stackPicked ? PICKED_STACK_GAP : 4)} />}
              <InTarget value={stacked || unpicks}>
                {group.ships.map((ship, index) => {
                  const at = Math.min(index, PILE_MAX - 1);
                  return <Ship key={ship.id} ship={ship} x={x + at * step} y={y + (shown - 1 - at) * 6} width={width} height={height} preview={cargo.length === 0} inStack={stacked || unpicks} />;
                })}
              </InTarget>
              {/* a ship picked here or in the panel, outlined over the ships that lie on it; in a stack, the stack */}
              {stackPicked ? (
                <polygon className="picked-ring" data-picked={shownPicked.join(' ')} points={around(4)} />
              ) : (
                group.ships.map((ship, index) => {
                  const at = Math.min(index, PILE_MAX - 1);
                  return offer.picked.has(`ship:${ship.id}`) ? (
                    <polygon key={`picked-${ship.id}`} className="picked-ring" data-picked={ship.id} points={cutBox(x + at * step - 4, y + (shown - 1 - at) * 6 - 4, width + 8, height + 8, RING_CUT)} />
                  ) : null;
                })
              )}
              {group.ships.length > 1 && <Count x={right + 8} y={y - 18} value={group.ships.length} size={24} align="end" />}
            </g>
          </RevealGroup>
        );
      })}
    </>
  );
}

// what a click on a picked ship, or a stack lit by nothing but one, does
const UNPICK_HINT = 'Deselect';
// how far a picked stack's amber ring, while still lit, lies outside its blue one
const PICKED_STACK_GAP = 10;

// What a click on a lit stack does: the move of the ship it picks, named as the answers name it, or the pick of one.
function stackHint(lit: number[], lists: boolean, offer: Offer, table: TableContext): string {
  if (lists) {
    return `Pick one of ${lit.length} ships`;
  }
  const moves = offer.targets.get(`ship:${lit[0]}`) ?? [];
  return hintOf(moves, shipsApart(table, shipsOf(moves)));
}

// A ship of a lit stack isn't a target of its own: the stack is (Piles). A picked one takes its click back.
function Ship({ ship, x, y, width, height, preview = true, inStack = false }: { ship: ShipProjection; x: number; y: number; width: number; height: number; preview?: boolean; inStack?: boolean }) {
  const table = useTable();
  const { offer, onTarget, onUnpick } = useAnswering();
  const art = shipArt(ship.type);
  const label = boardShipLabel(ship);
  const pilot = ship.pilot ? pilotArt(ship.pilot) : null;
  const flashed = useFlash((state) => state.keys);
  const inTarget = useContext(InTarget);
  const key = `ship:${ship.id}`;
  const lit = inStack ? undefined : offer.targets.get(key);
  const taken = !lit && !inStack && (offer.unpicks?.has(key) ?? false) && !!onUnpick;
  const classes = ['ship', `ship-${(ship.type ?? '').toLowerCase()}`, lit ? 'target' : '', taken ? 'unpick' : '', offer.picked.has(key) ? 'picked' : '', flashed.has(key) ? 'flash' : ''].join(' ').trim();
  const unpick = {
    role: 'button',
    onClick: (event: React.MouseEvent) => {
      event.stopPropagation();
      onUnpick?.({ type: 'ship', id: ship.id });
    },
  };
  return (
    <g className={classes} data-ship={ship.id} aria-label={label} {...(lit ? targetHandlers({ type: 'ship', id: ship.id }, onTarget) : taken ? unpick : {})}>
      {/* named as the answers name it: a civilian ship by its number, which tells which of a pile a click picks */}
      {lit && <TargetHint text={hintOf(lit, shipsApart(table, shipsOf(lit)))} />}
      {taken && <TargetHint text={UNPICK_HINT} />}
      <InTarget value={inTarget || lit !== undefined || taken}>
        {(lit || flashed.has(key)) && <polygon className="target-ring" points={cutBox(x - 4, y - 4, width + 8, height + 8, RING_CUT)} />}
        {art ? (
          <SvgArt art={art} x={x} y={y} width={width} height={height} title={label} className="piece" preview={preview} />
        ) : (
          <text x={x} y={y + 30}>
            {label}
          </text>
        )}
        {pilot && <SvgArt art={pilot} x={x + width - 30} y={y - 30} width={50} height={50} className="pilot-token" title={label} />}
        {(ship.damage ?? []).map((damage, index) => {
          const token = damageArt('BasestarDamage', damage);
          return token ? <SvgArt key={index} art={token} x={x + 8 + index * 46} y={y + height + 2} width={42} height={42} className="piece" /> : null;
        })}
      </InTarget>
    </g>
  );
}

/** Ships counted in a pile: the supply, where only the numbers are known. */
function CountedPile({ type, count, x, y, size }: { type: string; count: number; x: number; y: number; size: [number, number] }) {
  const art = type === 'CENTURION' ? tokenArt('CENTURION') : shipArt(type);
  const [width, height] = size;
  const shown = Math.min(count, PILE_MAX);
  const step = 8;
  return (
    <g className={`supply supply-${type.toLowerCase()}`} data-supply={type} aria-label={`${count} ${constantLabel('ShipType', type)}`}>
      {art &&
        Array.from({ length: shown }, (_, index) => (
          <SvgArt key={index} art={art} x={x + index * step} y={y + (shown - 1 - index) * 5} width={width} height={height} className="piece" preview={false} />
        ))}
      <Count x={x + width + Math.max(shown - 1, 0) * step + 8} y={y - 18} value={count} size={24} align="end" />
    </g>
  );
}

// the type, never the id, which means nothing on the table: "Viper · Starbuck"
export function boardShipLabel(ship: ShipProjection): string {
  return [constantLabel('ShipType', ship.type), ...shipMarks(ship)].join(' · ');
}

/**
 * A number on the board in a chip with cut corners: a count, a difficulty, a value. `y` is its top, and `x` its left
 * edge, its middle or its right edge.
 */
function Count({ x, y, value, size = 36, align = 'start', accent = false, className = '' }: {
  x: number;
  y: number;
  value: number | string;
  size?: number;
  align?: 'start' | 'middle' | 'end';
  accent?: boolean;
  className?: string;
}) {
  const text = String(value);
  const width = size * (0.72 + text.length * 0.56);
  const height = size * 1.44;
  const cut = size * 0.28;
  const left = align === 'start' ? x : align === 'middle' ? x - width / 2 : x - width;
  return (
    <g className={['count', accent ? 'accent' : '', className].join(' ').trim()}>
      <polygon points={notchBox(left, y, width, height, cut)} />
      <text x={left + width / 2} y={y + height / 2 + size * 0.36} textAnchor="middle" fontSize={size}>
        {text}
      </text>
    </g>
  );
}

function RevealGroup({ id, title, sections, children }: { id: string; title: string; sections: RevealSection[]; children: ReactNode }) {
  const handlers = useRevealHandlers(id, title, sections);
  return <g {...handlers}>{children}</g>;
}
