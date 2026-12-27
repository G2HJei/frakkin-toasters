import { useContext, useRef, type ReactNode } from 'react';
import { isCriticallyDamaged, lossReduction, signed, trackPosition, TRACKS, useChanges, type Changes, type Track } from '../changes';
import {
  cardArt,
  characterArt,
  damageArt,
  locationArt,
  pilotArt,
  shipArt,
  skillCheckArt,
  tokenArt,
  traumaArt,
  allyTokenArt,
  type ArtRef,
} from '../../art/images';
import { ArtImg, InTarget, previewHandlers, SvgArt, TargetHint } from '../../art/Art';
import { AWAY_PLATES, BOARD_LABELS, CRITICAL_DAMAGE_EXPLAINED, CRITICAL_DAMAGE_LABEL, JUMP_TRACK_END, LOSS_REDUCTION_CARD, lossReductionExplained, type BoardLabel } from '../../labels/board';
import { constantLabel, playerLabel, shortName } from '../../labels/describe';
import type {
  AllyProjection,
  Character,
  DeckProjection,
  GameProjection,
  Location,
  LocationTrauma,
  MissionOutcome,
  NewCapricaProjection,
  NewCapricaStep,
  PlayerProjection,
  ShipProjection,
} from '../../wire/types';
import { PlayerMatOf } from '../players/PlayersPanel';
import { anchorOf, hintOf, useAnswering, type Offer } from '../../input/boardAnswers';
import { targetKey, type Target } from '../../input/answers';
import { shipsApart, shipsOf } from '../../input/shipsApart';
import { useRevealHandlers, type RevealSection } from '../reveal';
import { knowingPlayer, shipMarks, useTable, type TableContext } from '../tableContext';
import { assetUrl } from '../../art/assets';
import { deckSections, stackSections } from './decks';
import { useCrossroadsShown } from '../crossroads/crossroadsStore';
import { activeMissionReached, countsAsDistance, MISJUMP, misjumped } from '../distance';
import {
  BOARD_HEIGHT,
  BOARD_WIDTH,
  BOARDING_TRACK,
  CYLON_SUPPLY,
  AREA_NUMBERS,
  DISTANCE,
  JUMP_TRACK,
  LAUNCH_TUBES,
  layoutFor,
  PIECES,
  PURSUIT_TRACK,
  RESOURCES,
  SHIP_OUTLINES,
  sectorPoints,
  SLOTS,
  SPACE_MARKS,
  SPACE_NUMBERS,
  SPACE_SECTORS,
  type Box,
  type CivilianStack,
  type NewCapricaBoard,
  type PieceName,
  type Place,
  type Point,
  type ShipBoard,
  type ShipModel,
} from './layout';
import { CargoIcons, inRedZone, RESOURCE_NAMES, resourceIconUrl, resourceLabel, type ResourceName } from './resources';
import { boardHoldsTarget, boardLocations, MissionPlate, missionPlate, ShipBoxImage, ShipButton, shipBoards } from './ShipBox';
import { useShipView } from './shipView';
import { cutBox, notchBox, outsideCut, topCutBox } from './shapes';

/**
 * The starfield with the board's pieces on it, every component on its slot, and the Cylon locations' overlay where the
 * objective lays it. The card being resolved, its skill check and the die are the turn panel's, the nukes the Admiral's
 * mat's, and the decks the decks dialog's, whose button lies over it (BoardButtons). It stays in the page, out of sight,
 * while the Crossroads board takes its place.
 */
export function BoardSvg() {
  const table = useTable();
  const { offer, onTarget } = useAnswering();
  const { changes, version } = useChanges();
  const chosenShip = useShipView((state) => state.shown);
  const shipSwapped = useShipView((state) => state.swapped);
  const aside = useCrossroadsShown();
  // the board fades in as it comes back from the Crossroads board, not as the table opens
  const wasAside = useRef(false);
  wasAside.current ||= aside;
  // the New Caprica board fades in as its phase begins, not as the table opens on it
  const beforeNewCaprica = useRef<boolean | null>(null);
  const newCapricaAppears = useRef(false);
  const game = table.game;
  if (!game) {
    return null;
  }
  const layout = layoutFor(game.objective);
  const shipBox = layout.shipBox;
  // New Caprica's phase: its board in Colonial One's place, which setup step 3 destroyed, and Galactica away until it
  // returns (rules 14.4, 14.5)
  const phase = game.newCaprica?.step ?? null;
  const newCapricaBoard = phase ? layout.newCaprica : null;
  const away = phase === 'OCCUPIED';
  newCapricaAppears.current ||= beforeNewCaprica.current === true && !!newCapricaBoard;
  beforeNewCaprica.current = !newCapricaBoard;
  const shipView = shipBox ? shipBoards(game, chosenShip) : null;
  const onShip = new Set(shipView ? boardLocations(game, shipView.shown).map((location) => location.location) : []);
  const galactica = game.galactica;
  // of Earth's two ship boards, only the shown one's locations: the other is a button
  const locations = [
    ...(galactica?.locations ?? []).filter((location) => !newCapricaBoard || layout.locations[location.location as Location]?.area !== 'colonialOne'),
    ...(game.pegasus?.locations ?? []),
    ...(game.cylonFleet?.locations ?? []),
    ...(shipView ? boardLocations(game, shipView.shown) : []),
    ...(newCapricaBoard ? (game.newCaprica?.locations ?? []) : []),
  ];
  const plate = missionPlate(game);
  const ships = [...(galactica?.ships ?? []), ...(game.cylonFleet?.ships ?? [])];
  const actingCharacter = game.players?.find((player) => player.number === game.turn?.actingPlayer)?.character ?? null;
  const labels = withoutLabel(
    shipBox && shipView ? { ...layout.labels, [SHIP_LABELS[shipView.shown]]: shipBox.label } : layout.labels,
    newCapricaBoard ? 'colonialOne' : 'newCaprica',
  );

  return (
    <svg
      className={[
        'board-svg',
        aside ? 'aside' : wasAside.current ? 'back' : '',
        shipSwapped ? 'ship-swapped' : '',
        away ? 'galactica-away' : '',
        phase && !away ? 'in-orbit' : '',
      ]
        .filter(Boolean)
        .join(' ')}
      viewBox={`0 0 ${BOARD_WIDTH} ${BOARD_HEIGHT}`}
      role="img"
      aria-label="the board"
      data-motion-in="board"
    >
      <BoardFade />
      <ShipModelPiece model="basestar" />
      <ShipModelPiece model="galactica" />
      {newCapricaBoard ? <NewCapricaPiece board={newCapricaBoard} appears={newCapricaAppears.current} /> : <Piece name="colonial-one" />}
      <Piece name="pegasus" />
      <JumpTrack phase={phase} />
      <Piece name="pursuit-track" />
      <PursuitEnd />
      <image href={assetUrl('Board/cylon-locations')} {...layout.cylonLocations} className="board-piece cylon-locations" />
      {/* by the board shown, so the other one fades in as it comes */}
      {shipBox && shipView && <ShipBoxImage key={shipView.shown} shipBox={shipBox} shown={shipView.shown} allegiance={game.rebelBasestar?.allegiance ?? null} />}
      <SpaceSectorDefs />
      <ShotDefs />
      <StandeeLiftDef />
      <ReservesFrame frame={SLOTS.damagedVipers} />
      <ReservesFrame frame={SLOTS.shipReserves} />
      <ReservesFrame frame={layout.cylonReserves} />
      <SectionLabels labels={labels} />
      <Resources game={game} />
      <Tracks game={game} />
      <Reserves game={game} cylon={layout.cylonReserves} />
      <Objective game={game} />
      <FreeSpace game={game} />
      <CriticalDamage game={game} changes={changes} />
      {newCapricaBoard && game.newCaprica && <NewCapricaPieces board={newCapricaBoard} newCaprica={game.newCaprica} />}

      {locations.map((location) => {
        const name = location.location as Location;
        const place = layout.locations[name];
        if (!place) {
          return null;
        }
        const targetKey = `location:${name}`;
        const lit = offer.targets.get(targetKey);
        const isTarget = lit !== undefined;
        const picked = offer.picked.has(targetKey);
        const act = offer.acts.get(name);
        const space = place.area === 'galacticaSpace' || place.area === 'cylonFleetSpace';
        const destroyed = (place.area === 'colonialOne' && (galactica?.colonialOneDestroyed ?? false))
          || (place.area === 'pegasus' && (game.pegasus?.destroyed ?? false))
          // away from New Caprica, out of reach as a destroyed one is
          || (away && (place.area === 'galactica' || place.area === 'pegasus'));
        // the location's card, large enough to read, on hover of it or of an ally on it; the space areas have none.
        // Beside it the Bridge shows a completed mission's card, but one that counts as distance, which lies in the
        // distance pile, and a location the cards of its allies.
        const card = locationArt(name);
        const mission = name === 'BRIDGE' && plate === 'PASSED' && !activeMissionReached(game) ? cardArt('MissionCard', game.missions?.active) : null;
        const allies = space ? [] : alliesOn(game, name);
        const spot = space ? undefined : game.ionianNebula?.locationTrauma?.find((trauma) => trauma.location === name);
        const beside = mission || allies.length > 0 || spot ? <LocationBeside mission={mission} allies={allies} spot={spot} players={game.players ?? []} /> : undefined;
        const hover = card ? previewHandlers(card, beside) : {};
        const characters = location.characters ?? [];
        const band = nameBand(place, layout.titles[name]);
        const [standeeXs, tokenXs] = overName(place, [characters.map(() => band.standee), ionianWidths(spot, allies)]);
        return (
          <g
            key={name}
            className={[
              'location',
              place.area,
              onShip.has(name) ? 'on-ship' : '',
              location.damaged ? 'damaged' : '',
              destroyed ? 'destroyed' : '',
              isTarget ? 'target' : '',
              picked ? 'picked' : '',
              changes.damaged.includes(name) ? 'just-damaged' : '',
            ].join(' ')}
            data-location={name}
            onClick={isTarget ? (event) => onTarget({ type: 'location', location: name }, anchorOf(event)) : undefined}
            role={isTarget ? 'button' : undefined}
            aria-label={isTarget ? constantLabel('Location', name) : undefined}
          >
            {lit && <TargetHint text={hintOf(lit, table)} />}
            <InTarget value={isTarget}>
              {name === 'HUB_DESTROYED' && card && <HubDestroyedCard place={place} art={card} />}
              {/* a space area has no frame: it lights as a whole while it is a target or picked */}
              {!space && <polygon className="frame" points={cutBox(place.x - 6, place.y - 6, place.width + 12, place.height + 12, outsideCut(LOCATION_CUT, 6))} />}
              {space && (isTarget || picked) && <SpaceSector name={name} model={place.area === 'cylonFleetSpace' ? 'basestar' : 'galactica'} />}
              {space ? (
                <Ships name={name} place={place} ships={ships.filter((ship) => ship.location === name)} toMiss={game.turn?.raidersToMiss?.[name] ?? 0} />
              ) : (
                <LocationMarks
                  name={name}
                  place={place}
                  destroyed={destroyed}
                  engineRoom={name === 'ENGINE_ROOM' && (game.pegasus?.engineRoomActivated ?? false)}
                  mission={name === 'BRIDGE' ? plate : null}
                />
              )}
              {/* under the standees, which show their own cards; a card flies from the location as a whole, not from a
                  standee on it */}
              {card && (
                <rect
                  className="location-hotspot"
                  data-flight={LOCATION_FLIGHTS[name]}
                  x={place.x}
                  y={place.y}
                  width={place.width}
                  height={place.height}
                  {...hover}
                />
              )}
              <Standees place={place} band={band} xs={standeeXs} characters={characters} acting={actingCharacter} nameOf={table.playerName} game={game} />
              <IonianTokens band={band} xs={tokenXs} spot={spot} allies={allies} hover={hover} />
              {!space && location.damaged && <DamagedLabel name={name} place={place} title={layout.titles[name]} />}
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
      {away && <AwayPlates pegasus={!!game.pegasus && !game.pegasus.destroyed} />}
      {shipBox && shipView?.hidden && (
        <ShipButton shipBox={shipBox} board={shipView.hidden} game={game} lit={boardHoldsTarget(offer, shipBox.boards[shipView.hidden])} />
      )}
      <Deltas changes={changes} version={version} />
    </svg>
  );
}

// the locations cards fly from (flights.ts): the active mission lies on the Bridge until the jump, and the fleet jumps
// from FTL Control to the destination it reaches
const LOCATION_FLIGHTS: Partial<Record<Location, string>> = { BRIDGE: 'mission', FTL_CONTROL: 'ftl-control' };

// Over a location's name stand its characters, and right of them its Ionian Nebula tokens, both rows centered together.
// Where the location is too narrow for them they reach up to NAME_REACH past its sides, and closer still each item
// lies over part of the one before it in its row; the two rows never mix.
const NAME_GAP = 4;
const NAME_GROUP_GAP = 10;
const NAME_REACH = 12;

interface NameBand {
  top: number;
  height: number;
  // a standee's width, in its portrait's proportions
  standee: number;
}

// the standees as high as the name's panel and a little more, standing on its bottom
function nameBand(place: Place, title: Box | undefined): NameBand {
  const height = title ? title.height + 12 : 109;
  const top = title ? title.y + title.height - height - 2 : place.y + place.height - height - 8;
  return { top, height, standee: (height * 74) / 109 };
}

// the left of each item of each group, from the items' widths
function overName(place: Place, groups: number[][]): number[][] {
  const kept = groups.filter((widths) => widths.length > 0);
  const lasts = kept.reduce((sum, widths) => sum + widths[widths.length - 1], 0) + NAME_GROUP_GAP * Math.max(0, kept.length - 1);
  const steps = kept.reduce((sum, widths) => sum + widths.slice(0, -1).reduce((all, width) => all + width + NAME_GAP, 0), 0);
  const fan = steps === 0 ? 1 : Math.max(0, Math.min(1, (place.width + 2 * NAME_REACH - lasts) / steps));
  let x = place.x + (place.width - lasts - steps * fan) / 2;
  return groups.map((widths) =>
    widths.map((width, index) => {
      const at = x;
      x += index < widths.length - 1 ? (width + NAME_GAP) * fan : width + NAME_GROUP_GAP;
      return at;
    }),
  );
}

// The Ionian Nebula's tokens over a location's name: the token of "Sickbay" or the "Brig", then its allies, each with
// its trauma token on its bottom right (face up to a viewer who knows it). Each lies over the next, so the trauma tokens
// show where they fan. A hover over one shows what one over the location does; where a player picks among allies, they
// are board answers.
const ALLY_TOKEN = 66;
const ALLY_TRAUMA = 38;
const LOCATION_TRAUMA = 56;
// the trauma tokens' images are higher than wide
const TRAUMA_HEIGHT = 113 / 100;

function alliesOn(game: GameProjection, name: Location): AllyProjection[] {
  return (game.ionianNebula?.allies ?? []).filter((ally) => ally.location === name && ally.card);
}

function ionianWidths(spot: LocationTrauma | undefined, allies: AllyProjection[]): number[] {
  return [...(spot ? [LOCATION_TRAUMA] : []), ...allies.map(() => ALLY_TOKEN)];
}

function IonianTokens({ band, xs, spot, allies, hover }: {
  band: NameBand;
  xs: number[];
  spot: LocationTrauma | undefined;
  allies: AllyProjection[];
  hover: ReturnType<typeof previewHandlers>;
}) {
  const table = useTable();
  const { offer, onTarget } = useAnswering();
  const middle = band.top + band.height / 2;
  const spotArt = spot ? traumaArt(spot.token) : null;
  const tokens = allies.map((ally, index) => {
    const card = ally.card as string;
    const art = allyTokenArt(card);
    if (!art) {
      return null;
    }
    const x = xs[index + (spot ? 1 : 0)];
    const y = middle - ALLY_TOKEN / 2;
    const target: Target = { type: 'card', deck: 'AllyCard', card };
    const lit = offer.targets.get(targetKey(target));
    const token = ally.hasToken ? traumaArt(ally.token) : null;
    return (
      <g
        key={card}
        className={['ally-token', lit ? 'target' : '', offer.picked.has(targetKey(target)) ? 'picked' : ''].join(' ')}
        data-ally={card}
        data-motion={`ally:${card}`}
        role={lit ? 'button' : undefined}
        aria-label={lit ? constantLabel('AllyCard', card) : undefined}
        onClick={
          lit
            ? (event) => {
                event.stopPropagation();
                onTarget(target, anchorOf(event));
              }
            : undefined
        }
      >
        {lit && <TargetHint text={hintOf(lit, table)} />}
        <circle className="token-ring" cx={x + ALLY_TOKEN / 2} cy={middle} r={ALLY_TOKEN / 2 + TOKEN_RING_OUT} />
        <g className="standee">
          <image href={art.url} x={x} y={y} width={ALLY_TOKEN} height={ALLY_TOKEN} data-art={art.key} {...hover} />
          {token && (
            <image
              href={token.url}
              x={x + ALLY_TOKEN - ALLY_TRAUMA * 0.7}
              y={y + ALLY_TOKEN - ALLY_TRAUMA * TRAUMA_HEIGHT * 0.8}
              width={ALLY_TRAUMA}
              height={ALLY_TRAUMA * TRAUMA_HEIGHT}
              data-art={token.key}
              data-motion={token.key}
              {...hover}
            />
          )}
        </g>
      </g>
    );
  });
  return (
    <g className="ionian-tokens">
      {tokens.reverse()}
      {spot && spotArt && (
        <g className="standee" data-motion={`trauma:${spot.location}:${spotArt.key}`}>
          <image
            className="location-trauma"
            href={spotArt.url}
            x={xs[0]}
            y={middle - (LOCATION_TRAUMA * TRAUMA_HEIGHT) / 2}
            width={LOCATION_TRAUMA}
            height={LOCATION_TRAUMA * TRAUMA_HEIGHT}
            data-art={spotArt.key}
            {...hover}
          />
        </g>
      )}
    </g>
  );
}

type Placer = { number: number; character: Character | null };

// "Ally token: benevolent, placed by William Adama", "Location token: unknown, placed by fate": a token from the pool is
// fate's, one from a player's own the player's, with his portrait; the kind in its token's color
function TokenLine({ what, token, art, placer }: { what: string; token: string | null; art: ArtRef; placer: Placer | null }) {
  const portrait = placer ? characterArt(placer.character) : null;
  return (
    <p className="preview-token">
      <ArtImg art={art} preview={false} />
      <span>
        {what} token:{' '}
        {token ? <span className={`trauma-${token.toLowerCase()}`}>{constantLabel('TraumaToken', token).toLowerCase()}</span> : 'unknown'}, placed by{' '}
        {placer ? (
          <span className="placer">
            {portrait && <img className="part-icon icon-portrait" src={portrait.url} alt="" draggable={false} data-icon={portrait.key} aria-hidden="true" />}
            {playerLabel(placer.number, placer.character)}
          </span>
        ) : (
          'fate'
        )}
      </span>
    </p>
  );
}

// beside a location's card on hover: a completed mission's card, each ally on it with its trauma token under its card,
// and the token of "Sickbay" or the "Brig", each token face up or down as the board shows it
function LocationBeside({ mission, allies, spot, players }: {
  mission: ArtRef | null;
  allies: AllyProjection[];
  spot: LocationTrauma | undefined;
  players: PlayerProjection[];
}) {
  const spotArt = spot ? traumaArt(spot.token) : null;
  const placer = (number: number | null): Placer | null =>
    number === null ? null : { number, character: players.find((player) => player.number === number)?.character ?? null };
  return (
    <div className="preview-beside">
      {mission && <MissionBeside art={mission} />}
      {allies.map((ally) => {
        const card = cardArt('AllyCard', ally.card);
        if (!card) {
          return null;
        }
        const token = ally.hasToken ? traumaArt(ally.token) : null;
        return (
          <figure key={card.key} className="preview-ally" data-ally={ally.card}>
            <ArtImg art={card} preview={false} />
            {token && <TokenLine what="Ally" token={ally.token} art={token} placer={placer(ally.placedBy)} />}
          </figure>
        );
      })}
      {/* always a pool token: setup's and the one that replaces a token taken (rule 8.2.1) */}
      {spot && spotArt && <TokenLine what="Location" token={spot.token} art={spotArt} placer={null} />}
    </div>
  );
}

// The overlay prints the "Resurrection Ship": once the hub is destroyed, "Hub Destroyed"'s card lies over it, without
// the hazard band of its image (HUB_DESTROYED_CARD, in the image's pixels), since the overlay prints one around it.
const HUB_DESTROYED_CARD = { x: 11, y: 11, width: 181, height: 299, imageWidth: 203, imageHeight: 321 };

function HubDestroyedCard({ place, art }: { place: Place; art: ArtRef }) {
  const card = HUB_DESTROYED_CARD;
  return (
    <g data-motion="hub-destroyed">
      <rect className="hub-destroyed-backing" x={place.x} y={place.y} width={place.width} height={place.height} rx={10} />
      <svg x={place.x} y={place.y} width={place.width} height={place.height} viewBox={`${card.x} ${card.y} ${card.width} ${card.height}`}>
        <image href={art.url} width={card.imageWidth} height={card.imageHeight} data-art={art.key} />
      </svg>
    </g>
  );
}

// a completed mission's card, which the Bridge's hover shows beside the Bridge's
function MissionBeside({ art }: { art: ArtRef }) {
  return (
    <figure className="preview-mission">
      <figcaption>Mission completed</figcaption>
      <ArtImg art={art} preview={false} />
    </figure>
  );
}

// What changed with the last game message floats up where it shows: the resources and the distance. Keyed by the
// version, so each change plays once.
function Deltas({ changes, version }: { changes: Changes; version: number }) {
  return (
    <g className="deltas" aria-hidden="true" data-motion="">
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

// like the badges on the players' mats: a chip with its top left and bottom right corners cut, in grays here so it stays
// out of the way; the board's font is about 0.62 of its size a letter, its letters 0.08 of it apart
const LABEL_HEIGHT = 30;
const LABEL_FONT = 15;
const LABEL_LETTER = 0.7;
const LABEL_PAD = 12;
const LABEL_CUT = 7;

// the shown board of Earth's ship box is named over its hull
const SHIP_LABELS: Record<ShipBoard, BoardLabel> = { DEMETRIUS: 'demetrius', REBEL_BASESTAR: 'rebelBasestar' };

function SectionLabels({ labels }: { labels: Partial<Record<BoardLabel, Point>> }) {
  return (
    <g className="section-labels">
      {(Object.keys(BOARD_LABELS) as BoardLabel[]).map((key) => {
        const name = BOARD_LABELS[key];
        const at = labels[key];
        if (!at) {
          return null;
        }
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

// The board has no space of its own: it lies on the page's. What reaches its edges fades out there, so no seam shows.
const BOARD_FADE = 'url(#board-fade)';

function BoardFade() {
  return (
    <defs>
      <linearGradient id="board-fade-x">
        <stop offset={0} stopColor="#fff" stopOpacity={0} />
        <stop offset={0.015} stopColor="#fff" />
        <stop offset={0.985} stopColor="#fff" />
        <stop offset={1} stopColor="#fff" stopOpacity={0} />
      </linearGradient>
      <linearGradient id="board-fade-y" x2={0} y2={1}>
        <stop offset={0} stopColor="#fff" stopOpacity={0} />
        <stop offset={0.01} stopColor="#fff" />
        <stop offset={0.99} stopColor="#fff" />
        <stop offset={1} stopColor="#fff" stopOpacity={0} />
      </linearGradient>
      <mask id="board-fade-y-mask" maskUnits="userSpaceOnUse" x={0} y={0} width={BOARD_WIDTH} height={BOARD_HEIGHT}>
        <rect width={BOARD_WIDTH} height={BOARD_HEIGHT} fill="url(#board-fade-y)" />
      </mask>
      <mask id="board-fade" maskUnits="userSpaceOnUse" x={0} y={0} width={BOARD_WIDTH} height={BOARD_HEIGHT}>
        <rect width={BOARD_WIDTH} height={BOARD_HEIGHT} fill="url(#board-fade-x)" mask="url(#board-fade-y-mask)" />
      </mask>
    </defs>
  );
}

function Piece({ name }: { name: PieceName }) {
  return <image href={assetUrl(`Board/${name}`)} {...PIECES[name]} className="board-piece" data-piece={name} />;
}

function withoutLabel(labels: Partial<Record<BoardLabel, Point>>, key: BoardLabel): Partial<Record<BoardLabel, Point>> {
  const kept = { ...labels };
  delete kept[key];
  return kept;
}

// The New Caprica board, which fades in where Colonial One was: the settlement with its locations, the two stacks and
// the occupation forces' slots, its edges fading into the starfield.
function NewCapricaPiece({ board, appears }: { board: NewCapricaBoard; appears: boolean }) {
  return <image href={assetUrl('Board/new-caprica')} {...board.image} className={appears ? 'board-piece new-caprica-board appears' : 'board-piece new-caprica-board'} data-piece="new-caprica" />;
}

// The printed "Jump" at the jump track's end, and what stands there instead during New Caprica's phase: Galactica
// returns when the track reaches it (rule 14.5), and once in orbit the track is done.
const JUMP_WORD: Box = { x: 700, y: 1383, width: 66, height: 36 };
const JUMP_END_FONT = 24;

function JumpTrack({ phase }: { phase: NewCapricaStep | null }) {
  if (!phase) {
    return <Piece name="jump-track" />;
  }
  const words = (phase === 'OCCUPIED' ? JUMP_TRACK_END.OCCUPIED : JUMP_TRACK_END.IN_ORBIT).toUpperCase().split(' ');
  const line = JUMP_END_FONT * PURSUIT_END_LINE;
  const middle = { x: JUMP_WORD.x + JUMP_WORD.width / 2, y: JUMP_WORD.y + JUMP_WORD.height / 2 };
  const first = middle.y + JUMP_END_FONT * 0.36;
  const track = PIECES['jump-track'];
  return (
    <g className="jump-track">
      <mask id="jump-word-hidden" maskUnits="userSpaceOnUse" {...track}>
        <rect {...track} fill="#fff" />
        <rect {...JUMP_WORD} fill="#000" />
      </mask>
      <image href={assetUrl('Board/jump-track')} {...track} className="board-piece" data-piece="jump-track" mask="url(#jump-word-hidden)" />
      <text className="pursuit-end jump-end" data-jump-end={phase} textAnchor="middle" fontSize={JUMP_END_FONT} transform={narrowedAt(middle.x)}>
        {words.map((word, index) => (
          <tspan key={index} x={0} y={first + index * line}>
            {word}
          </tspan>
        ))}
      </text>
    </g>
  );
}

// While Galactica is away its board and Pegasus' lie veiled, each under a plate that says when it comes back.
const AWAY_FONT = 26;
const AWAY_LINE_FONT = 17;
const AWAY_CUT = 10;
const AWAY_PLACES = {
  galactica: { x: 1001, y: 1858, width: 420 },
  pegasus: { x: 1457, y: 1080, width: 360 },
};

function AwayPlates({ pegasus }: { pegasus: boolean }) {
  return (
    <g className="away-plates">
      <AwayPlate at={AWAY_PLACES.galactica} {...AWAY_PLATES.galactica} name="galactica" />
      {pegasus && <AwayPlate at={AWAY_PLACES.pegasus} {...AWAY_PLATES.pegasus} name="pegasus" />}
    </g>
  );
}

function AwayPlate({ at, title, line, name }: { at: { x: number; y: number; width: number }; title: string; line: string; name: string }) {
  const height = AWAY_FONT + AWAY_LINE_FONT + 26;
  return (
    <g className="away-plate" data-away={name} role="img" aria-label={`${title}: ${line}`}>
      <polygon points={notchBox(at.x - at.width / 2, at.y - height / 2, at.width, height, AWAY_CUT)} />
      <text className="away-title" x={at.x} y={at.y - height / 2 + 10 + AWAY_FONT * 0.82} textAnchor="middle" fontSize={AWAY_FONT}>
        {title.toUpperCase()}
      </text>
      <text className="away-line" x={at.x} y={at.y + height / 2 - 12} textAnchor="middle" fontSize={AWAY_LINE_FONT}>
        {line}
      </text>
    </g>
  );
}

// What lies on the New Caprica board besides its locations: the occupation forces on their slots, a few tokens of a
// slot each a little up and right of the one under it and their count past one, and the two stacks face down as piles
// of civilian ships with their counts. Hovering a stack shows the ships its viewer looked at, with their costs.
const FORCES_SHOWN = 3;
const FORCE_STEP = 8;
const STACK_TITLES: Record<CivilianStack, string> = { PREPARED: 'Prepared Civilian Ships', LOCKED: 'Locked Civilian Ships' };

function NewCapricaPieces({ board, newCaprica }: { board: NewCapricaBoard; newCaprica: NewCapricaProjection }) {
  const token = tokenArt('OCCUPATION_FORCE');
  return (
    <g className="new-caprica-pieces">
      <NewCapricaPieceDefs />
      {(newCaprica.occupationForces ?? []).map(({ location, count }) => {
        const slot = location ? board.forces[location] : undefined;
        if (!location || !slot || count <= 0 || !token) {
          return null;
        }
        const shown = Math.min(count, FORCES_SHOWN);
        const label = `${count} occupation force${count > 1 ? 's' : ''} at ${constantLabel('Location', location)}`;
        return (
          <g key={location} className="occupation-forces" data-forces={location} role="img" aria-label={label}>
            <title>{label}</title>
            {Array.from({ length: shown }, (_, index) => (
              <SvgArt key={index} art={token} x={slot.x + index * FORCE_STEP} y={slot.y - index * FORCE_STEP} width={slot.width} height={slot.height} className="occupation-force" preview={false} motion={`force:${location}:${index}`} />
            ))}
            {count > 1 && <Count x={slot.x + slot.width + (shown - 1) * FORCE_STEP + 6} y={slot.y - (shown - 1) * FORCE_STEP - 6} value={count} size={24} align="end" motion={`forces:${location}`} />}
          </g>
        );
      })}
      {(['PREPARED', 'LOCKED'] as CivilianStack[]).map((name) => (
        <CivilianStackPile key={name} name={name} board={board} stack={name === 'PREPARED' ? newCaprica.preparedShips : newCaprica.lockedShips} />
      ))}
    </g>
  );
}

// The pieces on the settlement picture would sink into it: an occupation force takes a red edge along its outline, and
// a stack's civilian ships a white one with the standees' two shadows, lifted off the stack's picture
// (`.occupation-force` and `.stack-ship` in styles.css). In the board's pixels, about 2 a screen pixel.
function NewCapricaPieceDefs() {
  return (
    <defs>
      <filter id="occupation-force-edge" x="-20%" y="-20%" width="140%" height="140%" colorInterpolationFilters="sRGB">
        <feMorphology in="SourceAlpha" operator="dilate" radius={2.5} />
        <feGaussianBlur stdDeviation={0.5} result="grown" />
        <feFlood floodColor="#e5372c" />
        <feComposite in2="grown" operator="in" result="edge" />
        <feGaussianBlur in="SourceAlpha" stdDeviation={3} />
        <feOffset dy={4} result="drop" />
        <feFlood floodColor="#000" floodOpacity={0.85} />
        <feComposite in2="drop" operator="in" result="shadow" />
        <feMerge>
          <feMergeNode in="shadow" />
          <feMergeNode in="edge" />
          <feMergeNode in="SourceGraphic" />
        </feMerge>
      </filter>
      <filter id="stack-ship-lift" x="-50%" y="-50%" width="200%" height="240%" colorInterpolationFilters="sRGB">
        <feMorphology in="SourceAlpha" operator="dilate" radius={2.5} />
        <feGaussianBlur stdDeviation={0.5} result="grown" />
        <feFlood floodColor="#fff" />
        <feComposite in2="grown" operator="in" result="edge" />
        <feGaussianBlur in="SourceAlpha" stdDeviation={2.5} />
        <feOffset dy={5} result="near" />
        <feFlood floodColor="#000" floodOpacity={0.9} />
        <feComposite in2="near" operator="in" result="contact" />
        <feGaussianBlur in="SourceAlpha" stdDeviation={8} />
        <feOffset dy={14} result="far" />
        <feFlood floodColor="#000" floodOpacity={0.6} />
        <feComposite in2="far" operator="in" result="ambient" />
        <feMerge>
          <feMergeNode in="ambient" />
          <feMergeNode in="contact" />
          <feMergeNode in="edge" />
          <feMergeNode in="SourceGraphic" />
        </feMerge>
      </filter>
    </defs>
  );
}

function CivilianStackPile({ name, board, stack }: { name: CivilianStack; board: NewCapricaBoard; stack: NewCapricaProjection['lockedShips'] }) {
  const back = shipArt('CIVILIAN');
  const count = stack?.size ?? 0;
  const picture = board.stackPictures[name];
  const [width, height] = SHIP_SIZE.CIVILIAN.map((side) => side * RESERVE_SCALE);
  const shown = Math.min(count, CIVILIAN_SHOWN);
  const step = PILE_STEP * RESERVE_SCALE;
  const left = picture.x + (picture.width - width - Math.max(shown - 1, 0) * step) / 2;
  const top = picture.y + (picture.height - height - Math.max(shown - 1, 0) * 6) / 2;
  const title = STACK_TITLES[name];
  return (
    <RevealGroup id={`stack-${name}`} title={title} sections={stackSections(title, stack)}>
      {/* a ship a stack gives or takes glides from or to it (motion.ts) */}
      <g className="civilian-stack" data-stack={name} data-pile-of={`${name}_CIVILIAN_SHIPS`} data-pile-holds="CIVILIAN" data-pile-size={count} aria-label={`${title}: ${count}`}>
        <rect className="hotspot" {...board.stacks[name]} />
        {back &&
          Array.from({ length: shown }, (_, index) => (
            <SvgArt key={index} art={back} x={left + index * step} y={top + (shown - 1 - index) * 6} width={width} height={height} className="stack-ship" preview={false} motion={`stack:${name}:${index}`} />
          ))}
        <Count x={picture.x + picture.width - 4} y={picture.y + 4} value={count} size={24} align="end" motion={`stacked:${name}`} />
      </g>
    </RevealGroup>
  );
}

// The pursuit track's last space has no tile: its name stands on the starfield, a word a line within the space's width,
// where the track's last arrow points. Its capitals are as tall as the jump track's printed "Jump", 20 pixels.
const PURSUIT_END_FONT = 28;
const PURSUIT_END_LINE = 1.1;

// Narrowed to the printed letters' width, narrower than the font's narrowest, around the words' own middle. Not in CSS
// with `transform-box: fill-box`: Safari's engine, every iOS browser's, takes a wrong box for a text and moves it away.
function narrowedAt(x: number): string {
  return `translate(${x} 0) scale(0.8 1)`;
}

function PursuitEnd() {
  const at = PURSUIT_TRACK.AUTO_ATTACK;
  const words = constantLabel('Pursuit', 'AUTO_ATTACK').toUpperCase().split(' ');
  const line = PURSUIT_END_FONT * PURSUIT_END_LINE;
  const first = at.y - ((words.length - 1) * line) / 2 + PURSUIT_END_FONT * 0.36;
  return (
    <text className="pursuit-end" textAnchor="middle" fontSize={PURSUIT_END_FONT} transform={narrowedAt(at.x)}>
      {words.map((word, index) => (
        <tspan key={index} x={0} y={first + index * line}>
          {word}
        </tspan>
      ))}
    </text>
  );
}

const AREA_PREFIX: Record<ShipModel, string> = { galactica: 'GALACTICA_SPACE_', basestar: 'CYLON_FLEET_SPACE_' };

/** A ship model with what lies around it, under it: its halos, the sector lines its space areas lie between, and their numbers. */
function ShipModelPiece({ model }: { model: ShipModel }) {
  const { halos, lines } = SPACE_MARKS[model];
  return (
    <g className={`ship-model ${model}`}>
      <g className="space-marks" aria-hidden="true" mask={BOARD_FADE}>
        {halos.map((halo, index) => (
          <ellipse key={index} className={index === 0 ? 'halo outer' : 'halo inner'} {...halo} />
        ))}
        {lines.map((line, index) => (
          // the line straight up and down is fainter than the slanted ones
          <g key={index} className={line.x1 === line.x2 ? 'sector-line upright' : 'sector-line'}>
            <line className="glow wide" {...line} />
            <line className="glow" {...line} />
            <line className="core" {...line} />
          </g>
        ))}
        <AreaNumbers prefix={AREA_PREFIX[model]} />
      </g>
      <Piece name={model} />
    </g>
  );
}

// AREA_NUMBER_HEIGHT is the digits' height, the board's font's digits 0.76 of its size
const AREA_NUMBER_HEIGHT = 22;
const AREA_NUMBER_FONT = AREA_NUMBER_HEIGHT / 0.76;

function AreaNumbers({ prefix }: { prefix: string }) {
  return (
    <g className="area-numbers">
      {Object.entries(AREA_NUMBERS)
        .filter(([name]) => name.startsWith(prefix))
        .map(([name, at]) => (
          <text key={name} x={at.x} y={at.y + AREA_NUMBER_HEIGHT / 2} textAnchor="middle" fontSize={AREA_NUMBER_FONT}>
            {name.slice(prefix.length).replace('_', '–')}
          </text>
        ))}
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
 * Galactica locations on. Its words are fitted between the bands whatever the font, and it flickers on as the damage
 * becomes critical. Hovering it explains that 6 destroy Galactica, in the table's popover.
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
    <g className={critical ? 'critical-damage just-critical' : 'critical-damage'} data-motion="critical-damage" data-label="criticalDamage" role="img" aria-label={CRITICAL_DAMAGE_EXPLAINED}>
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

function Resources({ game }: { game: GameProjection }) {
  return (
    <g className="resources">
      <ArmorDefs />
      {RESOURCE_NAMES.map((resource) => (
        <ResourceSlot key={resource} game={game} resource={resource} />
      ))}
    </g>
  );
}

/**
 * A resource's gauge, and while "Preventive Policy" makes its next loss this turn smaller armor around it, which
 * explains that in the table's popover.
 */
function ResourceSlot({ game, resource }: { game: GameProjection; resource: ResourceName }) {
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
      {reduction > 0 && <Armor resource={resource} box={box} label={explained} />}
      <Gauge resource={resource} value={game.galactica?.[resource] ?? null} box={box} />
    </g>
  );
}

// the armor reaches past the gauge's box on every side, and short of the next gauge's armor
const ARMOR_PAD_X = 14;
const ARMOR_PAD_Y = 12;
// a corner plate: as thick as a rail is apart from the box, its arms along the top and down the side, its corner cut
const PLATE = 9;
const PLATE_ARM_X = 46;
const PLATE_ARM_Y = 30;
const PLATE_CUT = 10;
const RAIL = 4;
const RAIL_INSET = 3;
const BOLT = 2.6;
// the top left plate, and its outer edge: lit on the top plates, amber on the bottom ones
const PLATE_OUTLINE = `M0,${PLATE_CUT} L${PLATE_CUT},0 H${PLATE_ARM_X} V${PLATE} H${PLATE} V${PLATE_ARM_Y} H0 Z`;
const PLATE_EDGE = `M0,${PLATE_ARM_Y} V${PLATE_CUT} L${PLATE_CUT},0 H${PLATE_ARM_X}`;

// The steel's and the bolts' gradients, once for every armor.
function ArmorDefs() {
  return (
    <defs>
      <linearGradient id="armor-steel" x1={0} x2={0} y1={0} y2={1}>
        <stop offset="0" stopColor="#c3cbd4" />
        <stop offset="0.45" stopColor="#7f8a96" />
        <stop offset="1" stopColor="#3b434c" />
      </linearGradient>
      <radialGradient id="armor-bolt" cx={0.35} cy={0.3} r={0.75}>
        <stop offset="0" stopColor="#f4f7fa" />
        <stop offset="0.5" stopColor="#9ba5b0" />
        <stop offset="1" stopColor="#3b434c" />
      </radialGradient>
    </defs>
  );
}

/** Four bolted steel plates at the corners of the gauge on rails along its top and bottom, its sides open. */
function Armor({ resource, box, label }: { resource: ResourceName; box: Box; label: string }) {
  const [x, y, width, height] = [box.x - ARMOR_PAD_X, box.y - ARMOR_PAD_Y, box.width + 2 * ARMOR_PAD_X, box.height + 2 * ARMOR_PAD_Y];
  const rail = { x: x + PLATE_ARM_X - 2, width: width - 2 * PLATE_ARM_X + 4, height: RAIL };
  // each corner's plate is the top left one turned over onto it
  const corners = [
    [x, y, 1, 1],
    [x + width, y, -1, 1],
    [x, y + height, 1, -1],
    [x + width, y + height, -1, -1],
  ];
  return (
    <g className="armor" data-armor={resource} data-motion={`armor:${resource}`} role="img" aria-label={label}>
      <rect className="armor-rail" {...rail} y={y + RAIL_INSET} />
      <rect className="armor-rail" {...rail} y={y + height - RAIL_INSET - RAIL} />
      {corners.map(([cornerX, cornerY, flipX, flipY]) => (
        <g key={`${flipX}${flipY}`} transform={`translate(${cornerX} ${cornerY}) scale(${flipX} ${flipY})`}>
          <path className="armor-plate" d={PLATE_OUTLINE} />
          <path className={flipY > 0 ? 'armor-lit' : 'armor-edge'} d={PLATE_EDGE} />
          <circle className="armor-bolt" cx={PLATE / 2 + 2} cy={PLATE / 2 + 2} r={BOLT} />
        </g>
      ))}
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
// short of the gauge before and its armor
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
              data-motion={`pip:${resource}:${pip}`}
              className={inRedZone(resource, pip) ? 'pip red' : 'pip'}
              x={left + index * (PIP_WIDTH + PIP_GAP) + Math.floor(index / 5) * FIVES_GAP}
              y={box.y}
              width={PIP_WIDTH}
              height={box.height}
            />
          );
        })}
      </g>
      {value !== null && <Count x={box.x + AMOUNT_RIGHT} y={box.y + AMOUNT_TOP} value={value} size={AMOUNT_SIZE} align="end" className="resource-amount" motion={`amount:${resource}`} />}
      <Count x={box.x + box.width / 2} y={box.y - 50} value={`${label} ${value ?? '—'}`} size={26} align="middle" className="resource-tip" motion={null} />
    </g>
  );
}

const TRACK_SPACES: Record<Track, Record<string, Point>> = { JumpPreparation: JUMP_TRACK, Pursuit: PURSUIT_TRACK };

function Tracks({ game }: { game: GameProjection }) {
  const table = useTable();
  const { offer, onTarget, onUnpick } = useAnswering();
  // the centurions of a space stand side by side
  const boarding = new Map<string, number[]>();
  for (const centurion of game.galactica?.boardingParty ?? []) {
    if (centurion.position) {
      boarding.set(centurion.position, [...(boarding.get(centurion.position) ?? []), centurion.id]);
    }
  }
  const centurion = tokenArt('CENTURION');
  const panel = SLOTS.boardingParty;
  return (
    <g className="tracks">
      {TRACKS.map((track) => {
        const position = trackPosition(game, track);
        const at = position ? TRACK_SPACES[track][position] : undefined;
        return position && at ? <Marker key={track} track={track} position={position} at={at} size={88} label={constantLabel(track, position)} /> : null;
      })}
      {/* the track isn't printed: it lies over the hull */}
      <g className="boarding" data-track="BoardingParty">
        <image href={assetUrl('Board/boarding-party')} x={panel.x} y={panel.y} width={panel.width} height={panel.height} />
        {[...boarding.entries()].map(([position, ids]) => {
          const at = BOARDING_TRACK[position];
          if (!at) {
            return null;
          }
          const count = ids.length;
          // the centurions of a space are alike, as a stack's ships: a click picks the first lit one, and on a space
          // lit by nothing but its picks takes them back
          const lit = ids.filter((id) => offer.targets.has(`ship:${id}`));
          const taken = ids.filter((id) => offer.unpicks?.has(`ship:${id}`) ?? false);
          const unpicks = lit.length === 0 && taken.length > 0 && !!onUnpick;
          const shownPicked = ids.filter((id) => offer.picked.has(`ship:${id}`));
          const click = (event: React.MouseEvent) => {
            event.stopPropagation();
            if (lit.length > 0) {
              onTarget({ type: 'ship', id: lit[0] }, anchorOf(event));
            } else {
              taken.forEach((id) => onUnpick?.({ type: 'ship', id }));
            }
          };
          const shown = Math.min(count, 3);
          const ring = cutBox(at.x - 38, at.y - 56 - (shown - 1) * 10, 76 + (shown - 1) * 8, 111 + (shown - 1) * 10, RING_CUT);
          return (
            <g
              key={position}
              className={['centurions', lit.length > 0 ? 'target' : '', unpicks ? 'unpick' : ''].join(' ').trim()}
              data-position={position}
              aria-label={`${count} centurion${count > 1 ? 's' : ''} at ${constantLabel('BoardingParty', position)}`}
              {...(lit.length > 0 || unpicks ? { role: 'button', onClick: click } : {})}
            >
              {lit.length > 0 && <TargetHint text={offer.hint ?? hintOf(offer.targets.get(`ship:${lit[0]}`) ?? [], table)} />}
              {unpicks && <TargetHint text={UNPICK_HINT} />}
              {lit.length > 0 && <polygon className="target-ring" points={ring} />}
              {centurion ? (
                ids.slice(0, shown).map((id, index) => (
                  <g key={id} data-motion={`ship:${id}`} data-home="CENTURION">
                    <SvgArt art={centurion} x={at.x - 32 + index * 8} y={at.y - 50 - index * 10} width={64} height={99} preview={false} className="centurion" />
                  </g>
                ))
              ) : (
                <circle className="centurion" cx={at.x} cy={at.y} r={30} />
              )}
              {shownPicked.length > 0 && <polygon className="picked-ring" data-picked={shownPicked.join(' ')} points={ring} />}
              {count > 1 && <Count x={at.x + 36} y={at.y - 86} value={count} size={24} align="end" motion={`boarded:${position}`} />}
            </g>
          );
        })}
      </g>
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

/** A highlight around a track's space, its corners cut as the space's, at the same 45 degrees. */
function Marker({ track, position, at, size, label }: { track: string; position: string; at: Point; size: number; label: string }) {
  const cut = outsideCut(TRACK_SPACE_CUT, (size - TRACK_SPACE) / 2);
  return (
    <g className={`marker marker-${track.toLowerCase()}`} data-track={track} data-position={position} data-motion={`marker:${track}:${position}`}>
      <title>{label}</title>
      <polygon points={cutBox(at.x - size / 2, at.y - size / 2, size, size, cut)} />
    </g>
  );
}

// A reserves' frame: a thin outer line, a heavier one inside it, as the frames printed on the board's old picture.
const FRAME_INSET = 7;
const FRAME_RADIUS = 12;

function ReservesFrame({ frame }: { frame: Box }) {
  return (
    <g className="reserves-frame" aria-hidden="true">
      <rect className="outer" x={frame.x + 0.75} y={frame.y + 0.75} width={frame.width - 1.5} height={frame.height - 1.5} rx={FRAME_RADIUS} />
      <rect
        className="inner"
        x={frame.x + FRAME_INSET}
        y={frame.y + FRAME_INSET}
        width={frame.width - 2 * FRAME_INSET}
        height={frame.height - 2 * FRAME_INSET}
        rx={FRAME_RADIUS - FRAME_INSET / 2}
      />
    </g>
  );
}

function Reserves({ game, cylon }: { game: GameProjection; cylon: Box }) {
  const supply = game.cylonSupply;
  const counts: Record<string, number> = { CENTURION: supply?.centurions ?? 0 };
  for (const ship of supply?.ships ?? []) {
    counts[ship.type ?? ''] = (counts[ship.type ?? ''] ?? 0) + 1;
  }
  const reserves = inset(SLOTS.shipReserves, 14, 24);
  // the civilian ships lie face down at the right end of the ship reserves
  const civilians = { ...reserves, x: reserves.x + reserves.width - CIVILIAN_PILE, width: CIVILIAN_PILE };
  return (
    <g className="reserves">
      <g data-slot="reserves">
        <ShipPiles box={{ ...reserves, width: reserves.width - CIVILIAN_PILE - 18 }} ships={game.galactica?.reserves ?? []} />
        <CivilianPile deck={game.decks?.find((deck) => deck.deck === 'CIVILIAN_SHIPS')} slot={civilians} />
      </g>
      <g data-slot="damaged-vipers">
        <ShipPiles box={inset(SLOTS.damagedVipers, 14, 24)} ships={game.galactica?.damagedVipers ?? []} />
      </g>
      <g data-slot="cylon-supply">
        {CYLON_SUPPLY.map(({ type, dx, size }) => (
          <CountedPile key={type} type={type} count={counts[type]} x={cylon.x + dx} y={cylon.y + (cylon.height - size[1]) / 2 + 6} size={size} />
        ))}
      </g>
    </g>
  );
}

function inset(box: Box, dx: number, dy: number): Box {
  return { x: box.x + dx, y: box.y + dy, width: box.width - 2 * dx, height: box.height - dy };
}

function Objective({ game }: { game: GameProjection }) {
  const slot = SLOTS.objective;
  const objective = cardArt('ObjectiveCard', game.objective);
  // the Mission Cards reached lie among the destinations, each showing its distance on its strip as a destination does:
  // after them, since the game keeps the two apart, then a passed one still on "Active Mission" that already counts,
  // and "Legendary Discovery" kept in play after those. "Misjump" follows the destinations, as the game doesn't say
  // which of them replaced it
  const reachedMission = activeMissionReached(game);
  const destinations = [
    ...[...(game.destinations ?? []), ...(misjumped(game) ? [MISJUMP] : [])].map((card) => ({ card, art: cardArt('DestinationCard', card), label: constantLabel('DestinationCard', card) })),
    ...[...(game.missions?.reached ?? []), ...(reachedMission ? [reachedMission] : [])].map((card) => ({
      card,
      art: cardArt('MissionCard', card),
      label: constantLabel('MissionCard', card),
    })),
    ...(game.crisisCardsInPlay ?? [])
      .filter(countsAsDistance)
      .map((type) => ({ card: type, art: skillCheckArt(type), label: constantLabel('SkillCheckType', type) })),
  ];
  // the strips close up when more cards are reached than the printed space holds
  const strip = destinations.length > DISTANCE.count ? (DISTANCE.strip * DISTANCE.count) / destinations.length : DISTANCE.strip;
  // the popover shows the column as it lies: the objective, then the cards under it, the first reached first
  const cards = [...(objective ? [{ art: objective, label: objective.label }] : []), ...destinations.map(({ art, label }) => ({ art, label }))];
  return (
    <g className="objective">
      <RevealGroup id="distance" title="Objective and distance" sections={[{ title: '', cards }]}>
        <g data-slot="distance" data-flight="distance">
          <rect className="hotspot" x={slot.x} y={slot.y} width={slot.width} height={slot.height + strip * destinations.length} />
          {/* the later cards lie under the earlier ones, so each shows its own strip */}
          {destinations
            .map(({ card, art }, index) => ({ card, index, art }))
            .reverse()
            .map(({ card, index, art }) =>
              art ? (
                <SvgArt key={`${card}-${index}`} art={art} x={DISTANCE.x} y={DISTANCE.y + (index + 1) * strip - slot.height} width={DISTANCE.width} height={slot.height} className="card" preview={false} motion={`reached:${card}`} />
              ) : null,
            )}
          {objective && <SvgArt art={objective} x={slot.x} y={slot.y} width={slot.width} height={slot.height} className="card" preview={false} />}
          <Count x={DISTANCE.x + DISTANCE.width + 8} y={DISTANCE.y + strip * destinations.length + 6} value={game.distanceTraveled} size={30} align="end" accent motion="distance" />
        </g>
      </RevealGroup>
    </g>
  );
}

// the civilian ships' draw pile, which lies face down at the end of the ship reserves
function CivilianPile({ deck, slot }: { deck: DeckProjection | undefined; slot: Box }) {
  const back = shipArt('CIVILIAN');
  if (!deck) {
    return null;
  }
  const count = deck.size;
  const [width, height] = SHIP_SIZE.CIVILIAN.map((side) => side * RESERVE_SCALE);
  const shown = Math.min(count, CIVILIAN_SHOWN);
  const step = PILE_STEP * RESERVE_SCALE;
  return (
    <RevealGroup id={`deck-${deck.deck}`} title={constantLabel('DeckId', deck.deck)} sections={deckSections(deck)}>
      <g className="deck-slot" data-deck={deck.deck} data-pile="draw" data-pile-of="CIVILIAN" data-flight={`draw-${deck.deck}`}>
        <rect className="hotspot" x={slot.x} y={slot.y - 10} width={slot.width} height={slot.height} />
        {back &&
          Array.from({ length: shown }, (_, index) => (
            <SvgArt key={index} art={back} x={slot.x + index * step} y={slot.y + (shown - 1 - index) * 6} width={width} height={height} className="piece" preview={false} motion={`pile:CIVILIAN:${index}`} />
          ))}
        <Count x={slot.x + width + Math.max(shown - 1, 0) * step + 8} y={slot.y - 18} value={count} size={24} align="end" motion="piled:CIVILIAN" />
      </g>
    </RevealGroup>
  );
}

function FreeSpace({ game }: { game: GameProjection }) {
  const slot = SLOTS.inPlay;
  const kept = (game.crisisCardsInPlay ?? []).filter((type) => !countsAsDistance(type));
  // they overlap, so they show together on hover, each without a preview of its own
  const sections = [{ title: '', cards: kept.map((type) => ({ art: skillCheckArt(type), label: constantLabel('SkillCheckType', type) })) }];
  return (
    <g className="free-space">
      <RevealGroup id="kept-crisis-cards" title="Crisis Cards in play" sections={sections}>
        <g className="in-play" data-slot="in-play" data-flight="in-play">
          {kept.map((type, index) => {
            const art = skillCheckArt(type);
            return art ? <SvgArt key={`${type}-${index}`} art={art} x={slot.x + index * 30} y={slot.y} width={slot.width} height={slot.height} className="card kept" preview={false} motion={`kept:${type}`} /> : null;
          })}
        </g>
      </RevealGroup>
    </g>
  );
}

// The paint of an attack's rounds and flashes (table/spotlight.ts): a round runs from a clear tail to a white-hot head.
function ShotDefs() {
  return (
    <defs>
      <linearGradient id="shot-round">
        <stop offset="0" stopColor="#ff6a10" stopOpacity={0} />
        <stop offset="0.55" stopColor="#ffa733" stopOpacity={0.85} />
        <stop offset="0.86" stopColor="#ffe7a8" />
        <stop offset="1" stopColor="#fff" />
      </linearGradient>
      <radialGradient id="shot-flash">
        <stop offset="0" stopColor="#fffbe8" />
        <stop offset="0.35" stopColor="#ffd36b" stopOpacity={0.9} />
        <stop offset="1" stopColor="#ff7a1a" stopOpacity={0} />
      </radialGradient>
    </defs>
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

// A standee is as gray as the location panel it stands on, so it stands off the board: a pale edge along its outline, a
// dark shadow close under it and a wide soft one (`.standee` in styles.css). In the board's pixels, about 2 a screen
// pixel.
function StandeeLiftDef() {
  return (
    <defs>
      <filter id="standee-lift" x="-50%" y="-50%" width="200%" height="240%" colorInterpolationFilters="sRGB">
        <feMorphology in="SourceAlpha" operator="dilate" radius={1.6} result="grown" />
        <feGaussianBlur in="grown" stdDeviation={0.9} result="edge" />
        <feFlood floodColor="#c8dcf2" floodOpacity={0.45} />
        <feComposite in2="edge" operator="in" result="rim" />
        <feGaussianBlur in="SourceAlpha" stdDeviation={2.5} />
        <feOffset dy={4} result="near" />
        <feFlood floodColor="#000" floodOpacity={0.9} />
        <feComposite in2="near" operator="in" result="contact" />
        <feGaussianBlur in="SourceAlpha" stdDeviation={9} />
        <feOffset dy={12} result="far" />
        <feFlood floodColor="#000" floodOpacity={0.6} />
        <feComposite in2="far" operator="in" result="ambient" />
        <feMerge>
          <feMergeNode in="ambient" />
          <feMergeNode in="contact" />
          <feMergeNode in="rim" />
          <feMergeNode in="SourceGraphic" />
        </feMerge>
      </filter>
    </defs>
  );
}

// a lit space area's glow from its outer side (0) to the center its lines converge on (1): most of it near the outside
const SECTOR_FADE: [offset: number, opacity: number][] = [
  [0, 1],
  [0.3, 0.35],
  [0.6, 0.08],
  [1, 0],
];

/**
 * Where a space area's glow starts and where it ends: on its outer side, and at the center its lines converge on (the
 * polygon's first point). The outer side runs between the two lines' ends (its second and last points), and the glow
 * crosses it square, so the whole side is as bright.
 */
function sectorAxis(points: string): { outside: Point; center: Point } {
  const corners = points.split(' ').map((point) => point.split(',').map(Number));
  const [[cx, cy], [x1, y1], [x2, y2]] = [corners[0], corners[1], corners[corners.length - 1]];
  const [dx, dy] = [x2 - x1, y2 - y1];
  const along = ((cx - x1) * dx + (cy - y1) * dy) / (dx * dx + dy * dy);
  return { outside: { x: x1 + along * dx, y: y1 + along * dy }, center: { x: cx, y: cy } };
}

/**
 * A lit space area: the whole of it the sector lines cut out, glowing from its outer side and fading out toward the
 * center the areas converge on, cut off at the ship model it lies around. Its fill takes the click.
 */
function SpaceSector({ name, model }: { name: Location; model: ShipModel }) {
  const points = SPACE_SECTORS[name];
  if (!points) {
    return null;
  }
  const { outside, center } = sectorAxis(points);
  const fade = `url(#space-sector-fade-${name})`;
  return (
    <g className={`space-sector ${model}`} clipPath={`url(#ship-cut-${model})`}>
      {/* inside the group, so its stops take the group's color */}
      <linearGradient id={`space-sector-fade-${name}`} gradientUnits="userSpaceOnUse" x1={outside.x} y1={outside.y} x2={center.x} y2={center.y}>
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

// the size of the Bridge's plate: "completed" at a third larger fits the card's width with the Engine Room's margins
const MISSION_PLATE = 17;

function LocationMarks({ name, place, destroyed, engineRoom, mission }: { name: Location; place: Place; destroyed: boolean; engineRoom: boolean; mission: MissionOutcome | null }) {
  return (
    <>
      {destroyed && <rect className="destroyed-veil" data-motion={`destroyed:${name}`} x={place.x} y={place.y} width={place.width} height={place.height} rx={10} />}
      {engineRoom && <Count x={place.x + 10} y={place.y + 20} value="activated" size={26} accent motion={name} />}
      <MissionPlate outcome={mission} x={place.x + place.width / 2} y={place.y + 20} size={MISSION_PLATE} />
    </>
  );
}

// A damaged location's label, like the Engine Room's "activated": at the bottom of the panel its name is printed in,
// under the name (two lines of it leave room for no more than this size) and over the standees' feet.
const DAMAGED_SIZE = 24;

function DamagedLabel({ name, place, title }: { name: Location; place: Place; title: Box | undefined }) {
  const bottom = title ? title.y + title.height - 2 : place.y + place.height - 10;
  return <Count x={place.x + place.width / 2} y={bottom - DAMAGED_SIZE * 1.44} value="damaged" size={DAMAGED_SIZE} align="middle" className="damaged-label" motion={name} />;
}

// The standees stand on the printed name of their location, a little taller than its panel, so they reach up into the
// picture, side by side while they fit and overlapping when they don't (overName). In a space area, where nothing is printed,
// they stand at the bottom. Hovering one shows the character sheet with the player's mat beside it. The acting
// player's standee has a red ring.
function Standees({ place, band, xs, characters, acting, nameOf, game }: {
  place: Place;
  band: NameBand;
  xs: number[];
  characters: Character[];
  acting: Character | null;
  nameOf(playerNumber: number): string;
  game: GameProjection;
}) {
  const table = useTable();
  const { offer, onTarget } = useAnswering();
  const inTarget = useContext(InTarget);
  if (characters.length === 0) {
    return null;
  }
  const { top, height, standee: width } = band;
  return (
    <>
      {characters.map((character, index) => {
        const art = characterArt(character);
        const player = game.players?.find((candidate) => candidate.character === character);
        const name = player ? nameOf(player.number) : constantLabel('Character', character);
        const x = xs[index];
        const key = player ? `player:${player.number}` : '';
        const lit = player ? offer.targets.get(key) : undefined;
        const classes = ['character', character === acting ? 'acting' : '', lit ? 'target' : '', offer.picked.has(key) ? 'picked' : '']
          .join(' ')
          .trim();
        return (
          <g
            key={character}
            className={classes}
            data-character={character}
            data-motion={`character:${character}`}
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
                  {/* the portrait's clip would cut off a filter of its own: the lift goes around it */}
                  <g className="standee">
                    <SvgArt art={art} x={x} y={top} width={width} height={height} title={name} previewExtra={player ? <PlayerMatOf playerNumber={player.number} /> : undefined} />
                  </g>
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
// A pilot's token lies on its ship's top left corner, reaching PILOT_LEFT past its left end and PILOT_ABOVE above it: on
// the top right, the pile's count chip and the ship stepping up next in a pile would cover it.
const PILOT_TOKEN = 50;
const PILOT_LEFT = 20;
const PILOT_ABOVE = 30;
// A ship is as large in every Galactica space area, alone or piled: a basestar just fits the strips at its bow and stern.
const GALACTICA_SPACE_SCALE = 0.8;
// On the Cylon Fleet board, raiders and heavy raiders are as large as in the Cylon reserves, and a basestar larger: as
// large as it still fits every area beside a pile of raiders (Galactica's size fits it only alone). The gaps between
// piles are Galactica's.
const CYLON_FLEET_SCALE: Record<string, number> = {
  RAIDER: supplyScale('RAIDER'),
  HEAVY_RAIDER: supplyScale('HEAVY_RAIDER'),
  BASESTAR: 0.62,
};
const CYLON_FLEET_GAPS = GALACTICA_SPACE_SCALE;

function supplyScale(type: string): number {
  return CYLON_SUPPLY.find((pile) => pile.type === type)!.size[0] / SHIP_SIZE[type][0];
}
// the reserves are a narrow strip: smaller ships
const RESERVE_SCALE = 0.7;
// In a Galactica space area each ship lies a little askew, so that ships of a type look less alike: turned up to
// SHIP_TILT degrees either way and nudged up to SHIP_NUDGE pixels, by its id, so it lies the same on every render.
const SHIP_TILT = 3;
const SHIP_NUDGE = 3;

function tiltOf(id: number, { x, y, width, height }: Box): string {
  const turn = SHIP_TILT * scatter(id, 1);
  const dx = SHIP_NUDGE * scatter(id, 2);
  const dy = SHIP_NUDGE * scatter(id, 3);
  return `translate(${dx.toFixed(2)} ${dy.toFixed(2)}) rotate(${turn.toFixed(2)} ${(x + width / 2).toFixed(1)} ${(y + height / 2).toFixed(1)})`;
}

// how far a tilted ship reaches past its box at most: the ends of its long side swing out the furthest
function tiltReach(width: number): number {
  return SHIP_NUDGE + (width / 2) * Math.sin((SHIP_TILT * Math.PI) / 180);
}

// a number in [-1, 1] from a ship's id alone, another one for each salt (a 32-bit integer hash)
function scatter(id: number, salt: number): number {
  let hash = Math.imul(id ^ Math.imul(salt, 0x9e3779b1), 0x85ebca6b);
  hash ^= hash >>> 13;
  hash = Math.imul(hash, 0xc2b2ae35);
  hash ^= hash >>> 16;
  return ((hash >>> 0) / 0xffffffff) * 2 - 1;
}
// the civilian ships' pile at the end of the reserves: as many as it shows, and its width
const CIVILIAN_SHOWN = 3;
const CIVILIAN_PILE = (SHIP_SIZE.CIVILIAN[0] + (CIVILIAN_SHOWN - 1) * PILE_STEP) * RESERVE_SCALE;

interface ShipGroup {
  type: string;
  ships: ShipProjection[];
}

const marked = (ship: ShipProjection) => !!ship.pilot || (ship.damage ?? []).length > 0;

// A ship of a stack that any other of its type would do for: no pilot, no damage, and not a civilian ship, which
// differs by what it holds.
const interchangeable = (ship: ShipProjection) => ship.type !== 'CIVILIAN' && !marked(ship);

// The kinds of ships that pile up, one more at a time, while a Galactica space area runs out of room: the piloted
// fighters last, which then join their type's pile.
const GALACTICA_SPACE_PILING: ((ship: ShipProjection) => boolean)[] = [
  (ship) => ship.type === 'RAIDER',
  (ship) => ship.type === 'HEAVY_RAIDER',
  (ship) => ship.type === 'CIVILIAN',
  (ship) => ship.type === 'VIPER' && !ship.pilot,
  (ship) => ship.type === 'VIPER_MARK_VII' && !ship.pilot,
  (ship) => ship.type === 'ASSAULT_RAPTOR' && !ship.pilot,
  (ship) => ship.type === 'BASESTAR',
  (ship) => !!ship.pilot,
];

/**
 * The ships `piles` takes pile up by type, the others lie alone. Unless told otherwise, a pilot or damage sets a ship
 * apart. A pile's piloted or damaged ships lie on top, where their tokens show.
 */
export function groupShips(ships: ShipProjection[], piles: (ship: ShipProjection) => boolean = (ship) => !marked(ship)): ShipGroup[] {
  const groups: ShipGroup[] = [];
  const byType = new Map<string, ShipGroup>();
  const sorted = [...ships].sort(
    (a, b) => SHIP_ORDER.indexOf(a.type ?? '') - SHIP_ORDER.indexOf(b.type ?? '') || Number(marked(a)) - Number(marked(b)) || a.id - b.id,
  );
  for (const ship of sorted) {
    const type = ship.type ?? '';
    if (!piles(ship)) {
      groups.push({ type, ships: [ship] });
      continue;
    }
    let pile = byType.get(type);
    if (!pile) {
      pile = { type, ships: [] };
      byType.set(type, pile);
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
  // the room the pile takes: the ships stepping up to the right, a pilot's token on the top left, damage tokens below
  outerWidth: number;
  outerHeight: number;
  pilotLeft: number;
  pilotAbove: number;
  // how far each ship of the pile steps up to the right
  step: number;
}

interface Rows {
  rows: SizedPile[][];
  heights: number[];
  // the rows' height with the gaps between them
  total: number;
}

const gapOf = (scale: number) => 18 * scale;
const rowGapOf = (scale: number) => 14 * scale;

function sizePile(group: ShipGroup, scale: number): SizedPile {
  const [width, height] = (SHIP_SIZE[group.type] ?? [90, 50]).map((side) => side * scale);
  const shown = Math.min(group.ships.length, PILE_MAX);
  const piloted = group.ships.some((ship) => ship.pilot);
  const pilotLeft = piloted ? PILOT_LEFT : 0;
  const pilotAbove = piloted ? PILOT_ABOVE : 0;
  const damage = group.ships.some((ship) => (ship.damage ?? []).length > 0) ? 44 : 0;
  const step = PILE_STEP * scale;
  return {
    group,
    width,
    height,
    pilotLeft,
    pilotAbove,
    step,
    outerWidth: pilotLeft + width + (shown - 1) * step,
    outerHeight: pilotAbove + height + (shown - 1) * 6 + damage,
  };
}

// The piles in rows as wide as the box, each pile in the first row it fits.
function rowsOf(box: Box, groups: ShipGroup[], scale: number): Rows {
  const gap = gapOf(scale);
  const piles = groups.map((group) => sizePile(group, scale));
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
  const total = heights.reduce((sum, height) => sum + height, 0) + rowGapOf(scale) * Math.max(rows.length - 1, 0);
  return { rows, heights, total };
}

/**
 * The ships of a Galactica space area, each apart while they fit, and piled up by kind, one more at a time
 * (`GALACTICA_SPACE_PILING`), once they don't. A single row fits however low the area: a basestar is taller than the
 * Space 5–6 strip, which no pile helps. An area number in the area (`keepClear`, across the area) has the rows close up
 * above and below it instead.
 */
export function layOutGalacticaSpace(box: Box, ships: ShipProjection[], keepClear?: Band): PlacedGroup[] {
  const scale = GALACTICA_SPACE_SCALE;
  for (let kinds = 0; ; kinds++) {
    const piling = GALACTICA_SPACE_PILING.slice(0, kinds);
    const groups = groupShips(ships, (ship) => piling.some((kind) => kind(ship)));
    const last = kinds === GALACTICA_SPACE_PILING.length;
    if (keepClear) {
      const around = layOutAround(box, groups, scale, keepClear);
      if (around || last) {
        return around ?? layOut(box, groups, { scale, centered: true });
      }
      continue;
    }
    const { rows, total } = rowsOf(box, groups, scale);
    if (rows.length <= 1 || total <= box.height || last) {
      return layOut(box, groups, { scale, centered: true });
    }
  }
}

interface Band {
  top: number;
  bottom: number;
}

// how far the ships of a Galactica side area keep from its number: as far as a pile's count chip reaches above it
const AREA_NUMBER_CLEARANCE = 18;

function numberBand(at: Point): Band {
  const half = AREA_NUMBER_HEIGHT / 2 + AREA_NUMBER_CLEARANCE;
  return { top: at.y - half, bottom: at.y + half };
}

// The rows on either side of the band, each half next to it, or as near half as fit; null if no split fits.
function layOutAround(box: Box, groups: ShipGroup[], scale: number, band: Band): PlacedGroup[] | null {
  const { rows, heights } = rowsOf(box, groups, scale);
  const rowGap = rowGapOf(scale);
  const stack = (from: number, to: number) => heights.slice(from, to).reduce((sum, height) => sum + height + rowGap, 0) - (to > from ? rowGap : 0);
  const half = Math.ceil(rows.length / 2);
  const above = Array.from({ length: rows.length + 1 }, (_, count) => count)
    .sort((a, b) => Math.abs(a - half) - Math.abs(b - half) || b - a)
    .find((count) => stack(0, count) <= band.top - box.y && stack(count, rows.length) <= box.y + box.height - band.bottom);
  if (above === undefined) {
    return null;
  }
  let y = band.top - stack(0, above);
  const tops = heights.map((height, index) => {
    if (index === above) {
      y = band.bottom;
    }
    const top = y;
    y += height + rowGap;
    return top;
  });
  return placeRows(box, rows, heights, tops, scale, true);
}

// how far a Cylon Fleet area's ships keep in from its printed lines
const SECTOR_MARGIN = 8;
// a pile's count chip reaches this far above its top and past its right end (Piles)
const COUNT_ABOVE = 18;
const COUNT_PAST = 8;

/**
 * The piles of a Cylon Fleet board's space area, each type as large as anywhere on the board (`CYLON_FLEET_SCALE`), in
 * rows along the area's outer edge (`lineUp`) within the sector its printed lines cut out, over the basestar in its
 * middle too, and clear of an area number printed in it: SECTOR_MARGIN in from the lines, or up to them. Where they
 * don't fit even so, each row still lies in the middle of its area, past its lines.
 */
export function layOutInSector(sector: Point[], groups: ShipGroup[], keepClear?: Box): PlacedGroup[] {
  if (groups.length === 0) {
    return [];
  }
  const frame = frameOf(sector);
  // the number keeps the margin either way
  const region = (clearance: number) => (keepClear ? clearOf(sector, keepClear, clearance) : sector).map((point) => intoFrame(frame, point));
  const inset = insetPolygon(region(0), SECTOR_MARGIN);
  const tight = inset.length < 3 ? null : lineUp(inset, frame, groups);
  return tight && tight.overflow === 0 ? tight.placed : lineUp(region(SECTOR_MARGIN), frame, groups).placed;
}

// Where a Cylon Fleet area's outer edge lies, the one away from where the sectors meet in the board's middle (their
// first point). In the frame, a point's x runs along that edge and its y in from it, so that the piles lie in rows
// along it, the first one by it at the top.
interface Frame {
  // the edge runs up and down the board: x and y trade places
  transposed: boolean;
  // the edge lies on the far side of the middle: y counts the other way
  flipped: boolean;
}

function frameOf(sector: Point[]): Frame {
  const [middle, from, to] = sector;
  const transposed = Math.abs(to.x - from.x) < Math.abs(to.y - from.y);
  const across = (point: Point) => (transposed ? point.x : point.y);
  return { transposed, flipped: across(from) + across(to) > 2 * across(middle) };
}

function intoFrame(frame: Frame, point: Point): Point {
  const [along, across] = frame.transposed ? [point.y, point.x] : [point.x, point.y];
  return { x: along, y: frame.flipped ? -across : across };
}

function boxOutOfFrame(frame: Frame, { x, y, width, height }: Box): Box {
  const across = frame.flipped ? -(y + height) : y;
  return frame.transposed ? { x: across, y: x, width: height, height: width } : { x, y: across, width, height };
}

interface LinedPile {
  pile: SizedPile;
  // the count chip's room above the ships
  above: number;
  // the pile's room in the frame, its count chip's too: along the edge and in from it
  along: number;
  across: number;
}

/**
 * The piles in rows along the frame's top, and how much they overlap or reach past the room (0 where they fit): of the
 * ways to break them into rows (the first row holding the first one, two, ... piles and the others breaking at its
 * length), the first that fits, or else the one that crowds the least. The longest row lies at the top, each as near it
 * as the narrowing room lets it lie, in the middle of the room there.
 */
function lineUp(room: Point[], frame: Frame, groups: ShipGroup[]): { placed: PlacedGroup[]; overflow: number } {
  const gap = gapOf(CYLON_FLEET_GAPS);
  const piles: LinedPile[] = groups.map((group) => {
    const pile = sizePile(group, CYLON_FLEET_SCALE[group.type] ?? CYLON_FLEET_GAPS);
    const counted = group.ships.length > 1;
    const width = pile.outerWidth + (counted ? COUNT_PAST : 0);
    const height = pile.outerHeight + (counted ? COUNT_ABOVE : 0);
    return { pile, above: counted ? COUNT_ABOVE : 0, along: frame.transposed ? height : width, across: frame.transposed ? width : height };
  });
  const lengthOf = (row: LinedPile[]) => row.reduce((sum, lined) => sum + lined.along, 0) + gap * (row.length - 1);
  let best: { placed: PlacedGroup[]; overflow: number } | null = null;
  for (let first = 1; first <= piles.length; first++) {
    // a hair longer, so that the sum's rounding doesn't send its last pile down a row
    const length = lengthOf(piles.slice(0, first)) + 0.01;
    const rows: LinedPile[][] = [];
    for (const lined of piles) {
      const row = rows[rows.length - 1];
      if (row && lengthOf([...row, lined]) <= length) {
        row.push(lined);
      } else {
        rows.push([lined]);
      }
    }
    rows.sort((a, b) => lengthOf(b) - lengthOf(a));
    const placed = new Map<ShipGroup, PlacedGroup>();
    let overflow = 0;
    let top = Math.min(...room.map((point) => point.y));
    for (const row of rows) {
      const thickness = Math.max(...row.map((lined) => lined.across));
      const at = nearestRoom(room, top, thickness, lengthOf(row));
      // a row too long for its band closes up, its piles overlapping by up to half the shortest one, before it reaches
      // past the room, which counts ten times as much
      const closing = row.length < 2 ? 0 : Math.min(at.overflow, (gap + Math.min(...row.map((lined) => lined.along)) / 2) * (row.length - 1));
      const spacing = gap - closing / Math.max(row.length - 1, 1);
      overflow += closing + 10 * (at.overflow - closing);
      let x = at.middle - (lengthOf(row) - closing) / 2;
      for (const lined of row) {
        const box = boxOutOfFrame(frame, { x, y: at.y + (thickness - lined.across) / 2, width: lined.along, height: lined.across });
        const { group, width, height, pilotLeft, pilotAbove, step } = lined.pile;
        placed.set(group, { group, x: box.x + pilotLeft, y: box.y + lined.above + pilotAbove, width, height, step });
        x += lined.along + spacing;
      }
      top = at.y + thickness + rowGapOf(CYLON_FLEET_GAPS);
    }
    const lined = { placed: groups.map((group) => placed.get(group)!), overflow };
    if (overflow === 0) {
      return lined;
    }
    if (!best || overflow < best.overflow) {
      best = lined;
    }
  }
  return best!;
}

/**
 * The band of the convex room `thickness` deep nearest its top from `from` on that is `length` wide, its middle, and how
 * far a row that long reaches past it (0 where it fits): the band's width rises and then falls the further down it lies,
 * so the widest by thirds, then the nearest one wide enough by halves. A row that fits nowhere lies in the widest band,
 * and one the room is too shallow for at its far point.
 */
function nearestRoom(room: Point[], from: number, thickness: number, length: number): { y: number; middle: number; overflow: number } {
  const to = Math.max(...room.map((point) => point.y)) - thickness;
  if (to < from) {
    const deepest = room.reduce((far, point) => (point.y > far.y ? point : far));
    return { y: from, middle: deepest.x, overflow: length + from - to };
  }
  const span = (y: number) => {
    const upper = across(room, y);
    const lower = across(room, y + thickness);
    return upper && lower ? { left: Math.max(upper.left, lower.left), right: Math.min(upper.right, lower.right) } : null;
  };
  const width = (y: number) => {
    const band = span(y);
    return band ? band.right - band.left : -Infinity;
  };
  let near = from;
  let far = to;
  for (let step = 0; step < 40; step++) {
    const third = (far - near) / 3;
    if (width(near + third) < width(far - third)) {
      near += third;
    } else {
      far -= third;
    }
  }
  const widest = (near + far) / 2;
  if (width(widest) < length) {
    const band = span(widest)!;
    return { y: widest, middle: (band.left + band.right) / 2, overflow: length - width(widest) };
  }
  let y = from;
  if (width(from) < length) {
    let short = from;
    let wide = widest;
    for (let step = 0; step < 40; step++) {
      const half = (short + wide) / 2;
      if (width(half) >= length) {
        wide = half;
      } else {
        short = half;
      }
    }
    y = wide;
  }
  const band = span(y)!;
  return { y, middle: (band.left + band.right) / 2, overflow: 0 };
}

// where the line at height y crosses a convex polygon
function across(polygon: Point[], y: number): { left: number; right: number } | null {
  let left = Infinity;
  let right = -Infinity;
  polygon.forEach((from, index) => {
    const to = polygon[(index + 1) % polygon.length];
    if ((from.y - y) * (to.y - y) > 0) {
      return;
    }
    const xs = from.y === to.y ? [from.x, to.x] : [from.x + ((y - from.y) * (to.x - from.x)) / (to.y - from.y)];
    left = Math.min(left, ...xs);
    right = Math.max(right, ...xs);
  });
  return left <= right ? { left, right } : null;
}

// a convex polygon with each edge moved in by the margin
function insetPolygon(polygon: Point[], margin: number): Point[] {
  return inwardEdges(polygon).reduce((room, { normal, offset }) => (room.length < 3 ? room : clip(room, normal, offset + margin)), polygon);
}

// The sector less what lies between its printed number and the edge it is printed by: cut along that edge, past it.
function clearOf(sector: Point[], number: Box, clearance: number): Point[] {
  const corners = [
    { x: number.x, y: number.y },
    { x: number.x + number.width, y: number.y },
    { x: number.x, y: number.y + number.height },
    { x: number.x + number.width, y: number.y + number.height },
  ];
  const middle = { x: number.x + number.width / 2, y: number.y + number.height / 2 };
  const inside = (edge: { normal: Point; offset: number }) => edge.normal.x * middle.x + edge.normal.y * middle.y - edge.offset;
  const [edge] = inwardEdges(sector).sort((a, b) => inside(a) - inside(b));
  return clip(sector, edge.normal, clearance + Math.max(...corners.map((corner) => edge.normal.x * corner.x + edge.normal.y * corner.y)));
}

// each edge of a convex polygon as the half-plane normal · p >= offset it bounds, the normal of length 1
function inwardEdges(polygon: Point[]): { normal: Point; offset: number }[] {
  const middle = centroid(polygon);
  return polygon.flatMap((from, index) => {
    const to = polygon[(index + 1) % polygon.length];
    const length = Math.hypot(to.x - from.x, to.y - from.y);
    if (length < 1e-9) {
      return [];
    }
    const across = { x: (from.y - to.y) / length, y: (to.x - from.x) / length };
    const normal = across.x * (middle.x - from.x) + across.y * (middle.y - from.y) >= 0 ? across : { x: -across.x, y: -across.y };
    return [{ normal, offset: normal.x * from.x + normal.y * from.y }];
  });
}

// the part of a convex polygon where normal · p >= bound (Sutherland-Hodgman)
function clip(polygon: Point[], normal: Point, bound: number): Point[] {
  const kept: Point[] = [];
  polygon.forEach((point, index) => {
    const next = polygon[(index + 1) % polygon.length];
    const here = normal.x * point.x + normal.y * point.y - bound;
    const there = normal.x * next.x + normal.y * next.y - bound;
    if (here >= 0) {
      kept.push(point);
    }
    if (here >= 0 !== there >= 0) {
      const along = here / (here - there);
      kept.push({ x: point.x + along * (next.x - point.x), y: point.y + along * (next.y - point.y) });
    }
  });
  return kept;
}

function centroid(points: Point[]): Point {
  return { x: points.reduce((sum, point) => sum + point.x, 0) / points.length, y: points.reduce((sum, point) => sum + point.y, 0) / points.length };
}

export function layOut(box: Box, groups: ShipGroup[], { scale = 1, centered = false }: { scale?: number; centered?: boolean } = {}): PlacedGroup[] {
  const rowGap = rowGapOf(scale);
  const { rows, heights, total } = rowsOf(box, groups, scale);
  let y = centered ? box.y + (box.height - total) / 2 : box.y;
  const tops = heights.map((height) => {
    const top = y;
    y += height + rowGap;
    return top;
  });
  return placeRows(box, rows, heights, tops, scale, centered);
}

function placeRows(box: Box, rows: SizedPile[][], heights: number[], tops: number[], scale: number, centered: boolean): PlacedGroup[] {
  const step = PILE_STEP * scale;
  const gap = gapOf(scale);
  return rows.flatMap((row, index) => {
    const width = row.reduce((sum, pile) => sum + pile.outerWidth, 0) + gap * (row.length - 1);
    let x = centered ? box.x + (box.width - width) / 2 : box.x;
    return row.map((pile) => {
      const top = centered ? tops[index] + (heights[index] - pile.outerHeight) / 2 : tops[index];
      const placed = { group: pile.group, x: x + pile.pilotLeft, y: top + pile.pilotAbove, width: pile.width, height: pile.height, step };
      x += pile.outerWidth + gap;
      return placed;
    });
  });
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

function Ships({ name, place, ships, toMiss }: { name: Location; place: Place; ships: ShipProjection[]; toMiss: number }) {
  const number = AREA_NUMBERS[name];
  // the side areas' numbers lie in them, the others' outside
  const keepClear = number && number.y > place.y && number.y < place.y + place.height ? numberBand(number) : undefined;
  const placed =
    place.area === 'cylonFleetSpace'
      ? layOutInSector(sectorPoints(name), groupShips(ships), SPACE_NUMBERS[name])
      : layOutGalacticaSpace(besideTube(place, LAUNCH_TUBES[name]), ships, keepClear);
  return (
    <g className="ships">
      {toMiss > 0 && <Count x={place.x + place.width - 10} y={place.y} value={`${toMiss} will miss`} size={26} align="end" accent motion={name} />}
      <Piles placed={placed} stacks askew={place.area === 'galacticaSpace'} />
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
// hide under the fourth): a click picks its first lit ship, or lists the lit ones to pick from when they differ (civilian
// ships, and the piloted fighters or damaged basestars a crowded Galactica area piles). The reserves' piles keep a target
// per ship.
function Piles({ placed, stacks = false, askew = false }: { placed: PlacedGroup[]; stacks?: boolean; askew?: boolean }) {
  const table = useTable();
  const { offer, onTarget, onStack, onUnpick } = useAnswering();
  const looked = new Set(knowingPlayer(table)?.knownCivilianShips ?? []);
  return (
    <>
      {placed.map(({ group, x, y, width, height, step }) => {
        const shown = Math.min(group.ships.length, PILE_MAX);
        const right = x + width + (shown - 1) * step;
        const shipAt = (index: number) => {
          const at = Math.min(index, PILE_MAX - 1);
          return { x: x + at * step, y: y + (shown - 1 - at) * 6 };
        };
        const tilt = (ship: ShipProjection, index: number) => (askew ? tiltOf(ship.id, { ...shipAt(index), width, height }) : undefined);
        // the rings around the pile clear its ships however they lie
        const reach = askew ? tiltReach(width) : 0;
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
        // a stack of interchangeable ships picks its first lit one, as good as any; a stack whose ships differ lists its lit
        // ones, the interchangeable among them once, and its picked ones to take back
        const differs = (id: number) => !interchangeable(group.ships.find((ship) => ship.id === id)!);
        const choices = lit.filter((id, index) => differs(id) || index === lit.findIndex((other) => !differs(other)));
        const lists = lit.length > 0 && [...lit, ...taken].some(differs) && choices.length + taken.length > 1;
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
            onStack([...choices, ...taken], anchorOf(event));
          } else {
            onTarget({ type: 'ship', id: choices[0] }, anchorOf(event));
          }
        };
        const unpick = (event: React.MouseEvent) => {
          event.stopPropagation();
          taken.forEach((id) => onUnpick?.({ type: 'ship', id }));
        };
        const around = (gap: number) =>
          cutBox(x - gap - reach, y - gap - reach, right - x + 2 * (gap + reach), height + (shown - 1) * 6 + 2 * (gap + reach), RING_CUT);
        return (
          <RevealGroup key={group.ships[0].id} id={`cargo-${group.ships[0].id}`} title={group.ships.length > 1 ? 'Civilian ships' : 'Civilian ship'} sections={cargo}>
            <g
              className={`ship-group ship-${group.type.toLowerCase()}${stacked ? ' ship-stack target' : unpicks ? ' ship-stack unpick' : ''}`}
              data-stack={group.ships.length > 1 ? group.ships[0].id : undefined}
              {...(stacked ? { role: 'button', onClick: pick } : unpicks ? { role: 'button', onClick: unpick } : {})}
            >
              {stacked && <TargetHint text={stackHint(choices, lists, offer, table)} />}
              {unpicks && <TargetHint text={UNPICK_HINT} />}
              {halo && <polygon className="known-halo" data-motion={`known:${group.ships[0].id}`} points={around(HALO_GAP)} />}
              {stacked && <polygon className="target-ring" points={around(stackPicked ? PICKED_STACK_GAP : 4)} />}
              <InTarget value={stacked || unpicks}>
                {group.ships.map((ship, index) => (
                  <Ship key={ship.id} ship={ship} {...shipAt(index)} width={width} height={height} tilt={tilt(ship, index)} preview={cargo.length === 0} inStack={stacked || unpicks} />
                ))}
              </InTarget>
              {/* a ship picked here or in the panel, outlined over the ships that lie on it; in a stack, the stack */}
              {stackPicked ? (
                <polygon className="picked-ring" data-picked={shownPicked.join(' ')} points={around(4)} />
              ) : (
                group.ships.map((ship, index) => {
                  const at = shipAt(index);
                  return offer.picked.has(`ship:${ship.id}`) ? (
                    <polygon
                      key={`picked-${ship.id}`}
                      className="picked-ring"
                      data-picked={ship.id}
                      transform={tilt(ship, index)}
                      points={cutBox(at.x - 4, at.y - 4, width + 8, height + 8, RING_CUT)}
                    />
                  ) : null;
                })
              )}
              {group.ships.length > 1 && <Count x={right + 8} y={y - 18} value={group.ships.length} size={24} align="end" motion={`piled:${group.ships[0].id}`} />}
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
function stackHint(choices: number[], lists: boolean, offer: Offer, table: TableContext): string {
  if (lists) {
    return `Pick one of ${choices.length} ships`;
  }
  if (offer.hint) {
    return offer.hint;
  }
  const moves = offer.targets.get(`ship:${choices[0]}`) ?? [];
  return hintOf(moves, shipsApart(table, shipsOf(moves)));
}

// A ship of a lit stack isn't a target of its own: the stack is (Piles). A picked one takes its click back. Its tilt goes
// on a group inside it, as a glide animates the outer one's transform.
function Ship({ ship, x, y, width, height, tilt, preview = true, inStack = false }: {
  ship: ShipProjection;
  x: number;
  y: number;
  width: number;
  height: number;
  tilt?: string;
  preview?: boolean;
  inStack?: boolean;
}) {
  const table = useTable();
  const { offer, onTarget, onUnpick } = useAnswering();
  const art = shipArt(ship.type);
  const label = boardShipLabel(ship);
  const pilot = ship.pilot ? pilotArt(ship.pilot) : null;
  const inTarget = useContext(InTarget);
  const key = `ship:${ship.id}`;
  const lit = inStack ? undefined : offer.targets.get(key);
  const taken = !lit && !inStack && (offer.unpicks?.has(key) ?? false) && !!onUnpick;
  const classes = ['ship', `ship-${(ship.type ?? '').toLowerCase()}`, lit ? 'target' : '', taken ? 'unpick' : '', offer.picked.has(key) ? 'picked' : ''].join(' ').trim();
  const unpick = {
    role: 'button',
    onClick: (event: React.MouseEvent) => {
      event.stopPropagation();
      onUnpick?.({ type: 'ship', id: ship.id });
    },
  };
  return (
    <g className={classes} data-ship={ship.id} data-motion={`ship:${ship.id}`} data-home={ship.type} aria-label={label} {...(lit ? targetHandlers({ type: 'ship', id: ship.id }, onTarget) : taken ? unpick : {})}>
      {/* named as the answers name it: a civilian ship by its number, which tells which of a pile a click picks */}
      {lit && <TargetHint text={offer.hint ?? hintOf(lit, shipsApart(table, shipsOf(lit)))} />}
      {taken && <TargetHint text={UNPICK_HINT} />}
      <InTarget value={inTarget || lit !== undefined || taken}>
        <g transform={tilt}>
          {lit && <polygon className="target-ring" points={cutBox(x - 4, y - 4, width + 8, height + 8, RING_CUT)} />}
          {art ? (
            <SvgArt art={art} x={x} y={y} width={width} height={height} title={label} className="piece" preview={preview} />
          ) : (
            <text x={x} y={y + 30}>
              {label}
            </text>
          )}
          {pilot && (
            <SvgArt
              art={pilot}
              x={x - PILOT_LEFT}
              y={y - PILOT_ABOVE}
              width={PILOT_TOKEN}
              height={PILOT_TOKEN}
              className="pilot-token"
              title={label}
              motion={`pilot:${ship.pilot}`}
            />
          )}
          {(ship.damage ?? []).map((damage, index) => {
            const token = damageArt('BasestarDamage', damage);
            return token ? <SvgArt key={index} art={token} x={x + 8 + index * 46} y={y + height + 2} width={42} height={42} className="piece" motion={`damage:${damage}`} /> : null;
          })}
        </g>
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
    <g className={`supply supply-${type.toLowerCase()}`} data-supply={type} data-pile-of={type} aria-label={`${count} ${constantLabel('ShipType', type)}`}>
      {art &&
        Array.from({ length: shown }, (_, index) => (
          <SvgArt key={index} art={art} x={x + index * step} y={y + (shown - 1 - index) * 5} width={width} height={height} className="piece" preview={false} motion={`pile:${type}:${index}`} />
        ))}
      {/* none left shows nothing, not a 0 */}
      {count > 0 && <Count x={x + width + Math.max(shown - 1, 0) * step + 8} y={y - 18} value={count} size={24} align="end" motion={`piled:${type}`} />}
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
 * @param motion what it counts, for its data-motion key (motion.ts)
 */
function Count({ x, y, value, size = 36, align = 'start', accent = false, className = '', motion }: {
  x: number;
  y: number;
  value: number | string;
  size?: number;
  align?: 'start' | 'middle' | 'end';
  accent?: boolean;
  className?: string;
  motion: string | null;
}) {
  const text = String(value);
  const width = size * (0.72 + text.length * 0.56);
  const height = size * 1.44;
  const cut = size * 0.28;
  const left = align === 'start' ? x : align === 'middle' ? x - width / 2 : x - width;
  return (
    <g className={['count', accent ? 'accent' : '', className].join(' ').trim()} data-motion={motion === null ? '' : `${motion}:${text}`}>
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
