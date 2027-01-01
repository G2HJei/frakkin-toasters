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
import { anchorOf, hintOf, litHint, useAnswering, usePiece, type Offer } from '../../input/boardAnswers';
import type { Piece } from '../../input/pieces';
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
  JUMP_WORD,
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
 * The card being resolved, its skill check and the die are the turn panel's, the nukes the Admiral's mat's, and the
 * decks the decks dialog's. It stays in the page while the Crossroads board takes its place.
 */
export function BoardSvg() {
  const table = useTable();
  const { offer, onTarget } = useAnswering();
  const { changes, version } = useChanges();
  const chosenShip = useShipView((state) => state.shown);
  const shipSwapped = useShipView((state) => state.swapped);
  const aside = useCrossroadsShown();
  const wasAside = useRef(false);
  wasAside.current ||= aside;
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
        const own: Target = { type: 'location', location: name };
        const resurrection: Target = { type: 'piece', piece: 'resurrection' };
        const target = name === table.resurrectionLocation?.() && !offer.targets.has(targetKey(own)) ? resurrection : own;
        const key = targetKey(target);
        const isTarget = offer.targets.has(key);
        const picked = offer.picked.has(key);
        const act = offer.acts.get(name);
        const space = place.area === 'galacticaSpace' || place.area === 'cylonFleetSpace';
        const destroyed = (place.area === 'colonialOne' && (galactica?.colonialOneDestroyed ?? false))
          || (place.area === 'pegasus' && (game.pegasus?.destroyed ?? false))
          // away from New Caprica, out of reach as a destroyed one is
          || (away && (place.area === 'galactica' || place.area === 'pegasus'));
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
            onClick={isTarget ? (event) => onTarget(target, anchorOf(event)) : undefined}
            role={isTarget ? 'button' : undefined}
            aria-label={isTarget ? constantLabel('Location', name) : undefined}
          >
            {isTarget && <TargetHint text={litHint(offer, key, table)} />}
            <InTarget value={isTarget}>
              {name === 'HUB_DESTROYED' && card && <HubDestroyedCard place={place} art={card} />}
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
      {!away && <GalacticaTarget />}
      {shipBox && shipView?.hidden && (
        <ShipButton shipBox={shipBox} board={shipView.hidden} game={game} lit={boardHoldsTarget(offer, shipBox.boards[shipView.hidden])} />
      )}
      <Deltas changes={changes} version={version} />
    </svg>
  );
}

const LOCATION_FLIGHTS: Partial<Record<Location, string>> = { BRIDGE: 'mission', FTL_CONTROL: 'ftl-control' };

const NAME_GAP = 4;
const NAME_GROUP_GAP = 10;
const NAME_REACH = 12;

interface NameBand {
  top: number;
  height: number;
  standee: number;
}

function nameBand(place: Place, title: Box | undefined): NameBand {
  const height = title ? title.height + 12 : 109;
  const top = title ? title.y + title.height - height - 2 : place.y + place.height - height - 8;
  return { top, height, standee: (height * 74) / 109 };
}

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

const ALLY_TOKEN = 66;
const ALLY_TRAUMA = 38;
const LOCATION_TRAUMA = 56;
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

function MissionBeside({ art }: { art: ArtRef }) {
  return (
    <figure className="preview-mission">
      <figcaption>Mission completed</figcaption>
      <ArtImg art={art} preview={false} />
    </figure>
  );
}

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

/** A piece of the board the answers are about (`pieces.ts`), which takes their click where they light it. */
function PieceTarget({ piece, ring, children }: { piece: Piece; ring: string; children: ReactNode }) {
  const { lit, picked, hint, handlers } = usePiece(piece);
  return (
    <g className={['piece-target', lit ? 'target' : '', picked ? 'picked' : ''].join(' ').trim()} data-target={piece} aria-label={hint ?? undefined} {...handlers}>
      {hint && <TargetHint text={hint} />}
      <InTarget value={lit}>{children}</InTarget>
      {(lit || picked) && <polygon className={picked ? 'picked-ring' : 'target-ring'} points={ring} />}
    </g>
  );
}

const PIECE_RING = 8;
const ringAround = ({ x, y, width, height }: Box) => cutBox(x - PIECE_RING, y - PIECE_RING, width + 2 * PIECE_RING, height + 2 * PIECE_RING, RING_CUT);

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

const LABEL_HEIGHT = 30;
const LABEL_FONT = 15;
const LABEL_LETTER = 0.7;
const LABEL_PAD = 12;
const LABEL_CUT = 7;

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
        const label = (
          <g key={key} className="section-label" data-label={key}>
            <polygon points={notchBox(at.x - width / 2, at.y - LABEL_HEIGHT / 2, width, LABEL_HEIGHT, LABEL_CUT)} />
            <text x={at.x} y={at.y + LABEL_FONT * 0.36} textAnchor="middle" fontSize={LABEL_FONT}>
              {name.toUpperCase()}
            </text>
          </g>
        );
        // its label stands for the hull, which lies under everything on it
        return key === 'pegasus' ? (
          <PieceTarget key={key} piece="hull:pegasus" ring={ringAround({ x: at.x - width / 2, y: at.y - LABEL_HEIGHT / 2, width, height: LABEL_HEIGHT })}>
            {label}
          </PieceTarget>
        ) : (
          label
        );
      })}
    </g>
  );
}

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

function NewCapricaPiece({ board, appears }: { board: NewCapricaBoard; appears: boolean }) {
  return <image href={assetUrl('Board/new-caprica')} {...board.image} className={appears ? 'board-piece new-caprica-board appears' : 'board-piece new-caprica-board'} data-piece="new-caprica" />;
}

// During New Caprica's phase Galactica returns when the jump track reaches its end (rule 14.5).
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

/** Galactica's hull has no label of its own: one comes up on it while an answer is about it. */
function GalacticaTarget() {
  const { lit, picked } = usePiece('hull:galactica');
  if (!lit && !picked) {
    return null;
  }
  const { x, y } = AWAY_PLACES.galactica;
  const name = 'GALACTICA';
  const [width, height] = [name.length * AWAY_FONT * LABEL_LETTER + 2 * AWAY_FONT, AWAY_FONT * 2];
  const box = { x: x - width / 2, y: y - height / 2, width, height };
  return (
    <PieceTarget piece="hull:galactica" ring={ringAround(box)}>
      <g className="section-label">
        <polygon points={notchBox(box.x, box.y, width, height, AWAY_CUT)} />
        <text x={x} y={y + AWAY_FONT * 0.36} textAnchor="middle" fontSize={AWAY_FONT}>
          {name}
        </text>
      </g>
    </PieceTarget>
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

// The occupation forces, and the two stacks face down with their counts. Hovering a stack shows the ships its viewer
// looked at, with their costs.
const FORCES_SHOWN = 3;
const FORCE_STEP = 8;
const STACK_TITLES: Record<CivilianStack, string> = { PREPARED: 'Prepared Civilian Ships', LOCKED: 'Locked Civilian Ships' };

function NewCapricaPieces({ board, newCaprica }: { board: NewCapricaBoard; newCaprica: NewCapricaProjection }) {
  const token = tokenArt('OCCUPATION_FORCE');
  const table = useTable();
  const here = table.game?.players?.find((player) => player.number === table.askedPlayer)?.location ?? null;
  const all = usePiece('all-forces');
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
        const forces = (
          <g key={location} className="occupation-forces" data-forces={location} role="img" aria-label={label}>
            <title>{label}</title>
            {Array.from({ length: shown }, (_, index) => (
              <SvgArt key={index} art={token} x={slot.x + index * FORCE_STEP} y={slot.y - index * FORCE_STEP} width={slot.width} height={slot.height} className="occupation-force" preview={false} motion={`force:${location}:${index}`} />
            ))}
            {count > 1 && <Count x={slot.x + slot.width + (shown - 1) * FORCE_STEP + 6} y={slot.y - (shown - 1) * FORCE_STEP - 6} value={count} size={24} align="end" motion={`forces:${location}`} />}
          </g>
        );
        // the ones a player attacks are where he stands
        const piece = all.lit || all.picked ? 'all-forces' : location === here ? 'forces' : null;
        return piece ? (
          <PieceTarget key={location} piece={piece} ring={ringAround(slot)}>
            {forces}
          </PieceTarget>
        ) : (
          forces
        );
      })}
      {(['PREPARED', 'LOCKED'] as CivilianStack[]).map((name) => (
        <PieceTarget key={name} piece={`supply:${name}_CIVILIAN_SHIPS`} ring={ringAround(board.stackPictures[name])}>
          <CivilianStackPile name={name} board={board} stack={name === 'PREPARED' ? newCaprica.preparedShips : newCaprica.lockedShips} />
        </PieceTarget>
      ))}
    </g>
  );
}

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

const PURSUIT_END_FONT = 28;
const PURSUIT_END_LINE = 1.1;

// Not in CSS with `transform-box: fill-box`: Safari's engine, every iOS browser's, takes a wrong box for a text and
// moves it away.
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

function ShipModelPiece({ model }: { model: ShipModel }) {
  const { halos, lines } = SPACE_MARKS[model];
  return (
    <g className={`ship-model ${model}`}>
      <g className="space-marks" aria-hidden="true" mask={BOARD_FADE}>
        {halos.map((halo, index) => (
          <ellipse key={index} className={index === 0 ? 'halo outer' : 'halo inner'} {...halo} />
        ))}
        {lines.map((line, index) => (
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

const CRITICAL_FONT = 22;
const CRITICAL_CUT = 9;
const CRITICAL_BAND = 18;
const CRITICAL_PAD = 10;
const HAZARD_STRIPES = 14;

/** A warning from 4 damaged Galactica locations on: 6 destroy Galactica. */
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
    <PieceTarget piece={`resource:${resource.toUpperCase()}`} ring={ringAround(box)}>
      <g {...handlers}>
        {reduction > 0 && <Armor resource={resource} box={box} label={explained} />}
        <Gauge resource={resource} value={game.galactica?.[resource] ?? null} box={box} />
      </g>
    </PieceTarget>
  );
}

const ARMOR_PAD_X = 14;
const ARMOR_PAD_Y = 12;
const PLATE = 9;
const PLATE_ARM_X = 46;
const PLATE_ARM_Y = 30;
const PLATE_CUT = 10;
const RAIL = 4;
const RAIL_INSET = 3;
const BOLT = 2.6;
const PLATE_OUTLINE = `M0,${PLATE_CUT} L${PLATE_CUT},0 H${PLATE_ARM_X} V${PLATE} H${PLATE} V${PLATE_ARM_Y} H0 Z`;
const PLATE_EDGE = `M0,${PLATE_ARM_Y} V${PLATE_CUT} L${PLATE_CUT},0 H${PLATE_ARM_X}`;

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

function Armor({ resource, box, label }: { resource: ResourceName; box: Box; label: string }) {
  const [x, y, width, height] = [box.x - ARMOR_PAD_X, box.y - ARMOR_PAD_Y, box.width + 2 * ARMOR_PAD_X, box.height + 2 * ARMOR_PAD_Y];
  const rail = { x: x + PLATE_ARM_X - 2, width: width - 2 * PLATE_ARM_X + 4, height: RAIL };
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

const ICON_WIDTH = 54;
const ICON_HEIGHT: Record<ResourceName, number> = { fuel: 28, food: 28, morale: 42, population: 28 };
const ICON_GAP = 8;
const PIPS = 15;
const PIP_WIDTH = 6;
const PIP_GAP = 3;
const FIVES_GAP = 4;
const AMOUNT_SIZE = 24;
const AMOUNT_RIGHT = 16;
const AMOUNT_TOP = 40;

function Gauge({ resource, value, box }: { resource: ResourceName; value: number | null; box: Box }) {
  const label = resourceLabel(resource);
  const left = box.x + ICON_WIDTH + ICON_GAP;
  return (
    <g className={inRedZone(resource, value) ? 'gauge red-zone' : 'gauge'} data-gauge={resource} role="img" aria-label={`${label}: ${value ?? 'unknown'}`}>
      <rect className="gauge-hit" x={box.x - 6} y={box.y - 6} width={box.width + 12} height={box.height + 12} />
      <image
        href={resourceIconUrl(resource)}
        x={box.x}
        y={box.y + (box.height - ICON_HEIGHT[resource]) / 2}
        width={ICON_WIDTH}
        height={ICON_HEIGHT[resource]}
        preserveAspectRatio="xMaxYMid meet"
      />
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
        return position && at ? (
          <PieceTarget key={track} piece={`track:${track}`} ring={ringAround({ x: at.x - MARKER / 2, y: at.y - MARKER / 2, width: MARKER, height: MARKER })}>
            <Marker track={track} position={position} at={at} size={MARKER} label={constantLabel(track, position)} />
          </PieceTarget>
        ) : null;
      })}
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
              {lit.length > 0 && <TargetHint text={litHint(offer, `ship:${lit[0]}`, table)} />}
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

const MARKER = 88;
const TRACK_SPACE = 79;
const TRACK_SPACE_CUT = 12;

const LOCATION_CUT = 15;
const RING_CUT = 12;
const ACT_WIDTH = 100;
const ACT_HEIGHT = 44;
const ACT_FONT = 24;
const ACT_CUT = 10;
const ACT_OUT = 12;
const HALO_GAP = 7;

const PORTRAIT_CUT = 14 / 87;
const TOKEN_RING_OUT = 2.5;

function Marker({ track, position, at, size, label }: { track: string; position: string; at: Point; size: number; label: string }) {
  const cut = outsideCut(TRACK_SPACE_CUT, (size - TRACK_SPACE) / 2);
  return (
    <g className={`marker marker-${track.toLowerCase()}`} data-track={track} data-position={position} data-motion={`marker:${track}:${position}`}>
      <title>{label}</title>
      <polygon points={cutBox(at.x - size / 2, at.y - size / 2, size, size, cut)} />
    </g>
  );
}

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
  const civilians = { ...reserves, x: reserves.x + reserves.width - CIVILIAN_PILE, width: CIVILIAN_PILE };
  return (
    <g className="reserves">
      <g data-slot="reserves">
        <ShipPiles box={{ ...reserves, width: reserves.width - CIVILIAN_PILE - 18 }} ships={game.galactica?.reserves ?? []} pieceOf={({ type }) => `reserve:${type}`} />
        <PieceTarget piece="supply:CIVILIAN" ring={ringAround({ ...civilians, y: civilians.y - 10 })}>
          <CivilianPile deck={game.decks?.find((deck) => deck.deck === 'CIVILIAN_SHIPS')} slot={civilians} />
        </PieceTarget>
      </g>
      <g data-slot="damaged-vipers">
        <ShipPiles box={inset(SLOTS.damagedVipers, 14, 24)} ships={game.galactica?.damagedVipers ?? []} pieceOf={() => 'damaged'} />
      </g>
      <g data-slot="cylon-supply">
        {CYLON_SUPPLY.map(({ type, dx, size }) => {
          const [x, y] = [cylon.x + dx, cylon.y + (cylon.height - size[1]) / 2 + 6];
          return (
            <PieceTarget key={type} piece={`supply:${type}`} ring={ringAround({ x, y, width: size[0], height: size[1] })}>
              <CountedPile type={type} count={counts[type]} x={x} y={y} size={size} />
            </PieceTarget>
          );
        })}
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
  // the Mission Cards reached come after the destinations, since the game keeps the two apart, then a passed one still
  // on "Active Mission" that already counts, then "Legendary Discovery". "Misjump" follows the destinations, as the
  // game doesn't say which of them replaced it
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
  const strip = destinations.length > DISTANCE.count ? (DISTANCE.strip * DISTANCE.count) / destinations.length : DISTANCE.strip;
  const cards = [...(objective ? [{ art: objective, label: objective.label }] : []), ...destinations.map(({ art, label }) => ({ art, label }))];
  return (
    <g className="objective">
      <RevealGroup id="distance" title="Objective and distance" sections={[{ title: '', cards }]}>
        <g data-slot="distance" data-flight="distance">
          <rect className="hotspot" x={slot.x} y={slot.y} width={slot.width} height={slot.height + strip * destinations.length} />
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

const SECTOR_FADE: [offset: number, opacity: number][] = [
  [0, 1],
  [0.3, 0.35],
  [0.6, 0.08],
  [1, 0],
];

function sectorAxis(points: string): { outside: Point; center: Point } {
  const corners = points.split(' ').map((point) => point.split(',').map(Number));
  const [[cx, cy], [x1, y1], [x2, y2]] = [corners[0], corners[1], corners[corners.length - 1]];
  const [dx, dy] = [x2 - x1, y2 - y1];
  const along = ((cx - x1) * dx + (cy - y1) * dy) / (dx * dx + dy * dy);
  return { outside: { x: x1 + along * dx, y: y1 + along * dy }, center: { x: cx, y: cy } };
}

function SpaceSector({ name, model }: { name: Location; model: ShipModel }) {
  const points = SPACE_SECTORS[name];
  if (!points) {
    return null;
  }
  const { outside, center } = sectorAxis(points);
  const fade = `url(#space-sector-fade-${name})`;
  return (
    <g className={`space-sector ${model}`} clipPath={`url(#ship-cut-${model})`}>
      <linearGradient id={`space-sector-fade-${name}`} gradientUnits="userSpaceOnUse" x1={outside.x} y1={outside.y} x2={center.x} y2={center.y}>
        {SECTOR_FADE.map(([offset, opacity]) => (
          <stop key={offset} offset={offset} stopColor="currentColor" stopOpacity={opacity} />
        ))}
      </linearGradient>
      <clipPath id={`space-sector-${name}`}>
        <polygon points={points} />
      </clipPath>
      <g clipPath={`url(#space-sector-${name})`}>
        <polygon className="sector-fill" points={points} fill={fade} />
        <polygon className="sector-edge" points={points} stroke={fade} />
      </g>
    </g>
  );
}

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

const DAMAGED_SIZE = 24;

function DamagedLabel({ name, place, title }: { name: Location; place: Place; title: Box | undefined }) {
  const bottom = title ? title.y + title.height - 2 : place.y + place.height - 10;
  return <Count x={place.x + place.width / 2} y={bottom - DAMAGED_SIZE * 1.44} value="damaged" size={DAMAGED_SIZE} align="middle" className="damaged-label" motion={name} />;
}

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
const PILOT_TOKEN = 50;
const PILOT_LEFT = 20;
const PILOT_ABOVE = 30;
const GALACTICA_SPACE_SCALE = 0.8;
const CYLON_FLEET_SCALE: Record<string, number> = {
  RAIDER: supplyScale('RAIDER'),
  HEAVY_RAIDER: supplyScale('HEAVY_RAIDER'),
  BASESTAR: 0.62,
};
const CYLON_FLEET_GAPS = GALACTICA_SPACE_SCALE;

function supplyScale(type: string): number {
  return CYLON_SUPPLY.find((pile) => pile.type === type)!.size[0] / SHIP_SIZE[type][0];
}
const RESERVE_SCALE = 0.7;
const SHIP_TILT = 3;
const SHIP_NUDGE = 3;

function tiltOf(id: number, { x, y, width, height }: Box): string {
  const turn = SHIP_TILT * scatter(id, 1);
  const dx = SHIP_NUDGE * scatter(id, 2);
  const dy = SHIP_NUDGE * scatter(id, 3);
  return `translate(${dx.toFixed(2)} ${dy.toFixed(2)}) rotate(${turn.toFixed(2)} ${(x + width / 2).toFixed(1)} ${(y + height / 2).toFixed(1)})`;
}

function tiltReach(width: number): number {
  return SHIP_NUDGE + (width / 2) * Math.sin((SHIP_TILT * Math.PI) / 180);
}

function scatter(id: number, salt: number): number {
  let hash = Math.imul(id ^ Math.imul(salt, 0x9e3779b1), 0x85ebca6b);
  hash ^= hash >>> 13;
  hash = Math.imul(hash, 0xc2b2ae35);
  hash ^= hash >>> 16;
  return ((hash >>> 0) / 0xffffffff) * 2 - 1;
}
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
  outerWidth: number;
  outerHeight: number;
  pilotLeft: number;
  pilotAbove: number;
  step: number;
}

interface Rows {
  rows: SizedPile[][];
  heights: number[];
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

const AREA_NUMBER_CLEARANCE = 18;

function numberBand(at: Point): Band {
  const half = AREA_NUMBER_HEIGHT / 2 + AREA_NUMBER_CLEARANCE;
  return { top: at.y - half, bottom: at.y + half };
}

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

const SECTOR_MARGIN = 8;
const COUNT_ABOVE = 18;
const COUNT_PAST = 8;

export function layOutInSector(sector: Point[], groups: ShipGroup[], keepClear?: Box): PlacedGroup[] {
  if (groups.length === 0) {
    return [];
  }
  const frame = frameOf(sector);
  const region = (clearance: number) => (keepClear ? clearOf(sector, keepClear, clearance) : sector).map((point) => intoFrame(frame, point));
  const inset = insetPolygon(region(0), SECTOR_MARGIN);
  const tight = inset.length < 3 ? null : lineUp(inset, frame, groups);
  return tight && tight.overflow === 0 ? tight.placed : lineUp(region(SECTOR_MARGIN), frame, groups).placed;
}

interface Frame {
  transposed: boolean;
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
  above: number;
  along: number;
  across: number;
}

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

function insetPolygon(polygon: Point[], margin: number): Point[] {
  return inwardEdges(polygon).reduce((room, { normal, offset }) => (room.length < 3 ? room : clip(room, normal, offset + margin)), polygon);
}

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
  const keepClear = number && number.y > place.y && number.y < place.y + place.height ? numberBand(number) : undefined;
  const placed =
    place.area === 'cylonFleetSpace'
      ? layOutInSector(sectorPoints(name), groupShips(ships), SPACE_NUMBERS[name])
      : layOutGalacticaSpace(besideTube(place, LAUNCH_TUBES[name]), ships, keepClear);
  return (
    <g className="ships">
      {toMiss > 0 && <Count x={place.x + place.width - 10} y={place.y} value={`${toMiss} will miss`} size={26} align="end" accent motion={name} />}
      <Piles placed={placed} stacks askew={place.area === 'galacticaSpace'} pieceOf={unmannedViper} />
    </g>
  );
}

// The ships the answers are about without naming them: the ones of a pile off the map, of which they take one whichever
// it is, and the unmanned vipers in space.
type PieceOf = (ship: ShipProjection) => Piece | null;

const VIPERS = new Set<string | null>(['VIPER', 'VIPER_MARK_VII', 'ASSAULT_RAPTOR']);
const unmannedViper: PieceOf = ({ type, pilot }) => (VIPERS.has(type) && !pilot ? 'unmanned' : null);

function ShipPiles({ box, ships, pieceOf }: { box: Box; ships: ShipProjection[]; pieceOf: PieceOf }) {
  return <Piles placed={layOut(box, groupShips(ships), { scale: RESERVE_SCALE })} pieceOf={pieceOf} />;
}

// What a civilian ship costs when destroyed shows only to whoever knows it: the players who looked at it, and a
// sandbox. In a space area (`stacks`), a stack with a lit ship is one target: a click picks its first lit ship, or
// lists the lit ones to pick from when they differ (civilian ships, piloted fighters, damaged basestars). The reserves'
// piles keep a target per ship.
function Piles({ placed, stacks = false, askew = false, pieceOf }: { placed: PlacedGroup[]; stacks?: boolean; askew?: boolean; pieceOf?: PieceOf }) {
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
        const reach = askew ? tiltReach(width) : 0;
        const known = group.ships.filter((ship) => ship.cargo);
        const halo = group.ships.some((ship) => looked.has(ship.id));
        const lit = group.ships.map((ship) => ship.id).filter((id) => offer.targets.has(`ship:${id}`));
        // the ships of it picked, which a click takes back
        const taken = group.ships.map((ship) => ship.id).filter((id) => offer.unpicks?.has(`ship:${id}`) ?? false);
        const stacked = stacks && group.ships.length > 1 && lit.length > 0;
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
                  <Ship key={ship.id} ship={ship} {...shipAt(index)} width={width} height={height} tilt={tilt(ship, index)} preview={cargo.length === 0} inStack={stacked || unpicks} piece={pieceOf?.(ship) ?? undefined} />
                ))}
              </InTarget>
              {stackPicked ? (
                <polygon className="picked-ring" data-picked={shownPicked.join(' ')} points={around(4)} />
              ) : (
                group.ships.map((ship, index) => {
                  const at = shipAt(index);
                  // of the ships that are its piece, the first stands for the one the answer takes
                  return offer.picked.has(`ship:${ship.id}`) || ((index === 0 || stacks) && pieceOf && offer.picked.has(`piece:${pieceOf(ship)}`)) ? (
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
const PICKED_STACK_GAP = 10;

// What a click on a lit stack does: the move of the ship it picks, named as the answers name it, or the pick of one.
function stackHint(choices: number[], lists: boolean, offer: Offer, table: TableContext): string {
  if (lists) {
    return `Pick one of ${choices.length} ships`;
  }
  const key = `ship:${choices[0]}`;
  return litHint(offer, key, shipsApart(table, shipsOf(offer.targets.get(key) ?? [])));
}

// A ship of a lit stack isn't a target of its own: the stack is (Piles). A picked one takes its click back.
function Ship({ ship, x, y, width, height, tilt, preview = true, inStack = false, piece }: {
  ship: ShipProjection;
  x: number;
  y: number;
  width: number;
  height: number;
  tilt?: string;
  preview?: boolean;
  inStack?: boolean;
  piece?: Piece;
}) {
  const table = useTable();
  const { offer, onTarget, onUnpick } = useAnswering();
  const art = shipArt(ship.type);
  const label = boardShipLabel(ship);
  const pilot = ship.pilot ? pilotArt(ship.pilot) : null;
  const inTarget = useContext(InTarget);
  // an answer that names this very ship comes before one that takes any like it
  const own: Target = { type: 'ship', id: ship.id };
  const names = (key: string) => offer.targets.has(key) || (offer.unpicks?.has(key) ?? false);
  const target: Target = piece && !names(targetKey(own)) && names(`piece:${piece}`) ? { type: 'piece', piece } : own;
  const key = targetKey(target);
  const lit = inStack ? undefined : offer.targets.get(key);
  const taken = !lit && !inStack && (offer.unpicks?.has(key) ?? false) && !!onUnpick;
  const classes = ['ship', `ship-${(ship.type ?? '').toLowerCase()}`, lit ? 'target' : '', taken ? 'unpick' : '', offer.picked.has(key) ? 'picked' : ''].join(' ').trim();
  const unpick = {
    role: 'button',
    onClick: (event: React.MouseEvent) => {
      event.stopPropagation();
      onUnpick?.(target);
    },
  };
  return (
    <g className={classes} data-ship={ship.id} data-motion={`ship:${ship.id}`} data-home={ship.type} aria-label={label} {...(lit ? targetHandlers(target, onTarget) : taken ? unpick : {})}>
      {/* named as the answers name it: a civilian ship by its number, which tells which of a pile a click picks */}
      {lit && <TargetHint text={litHint(offer, key, shipsApart(table, shipsOf(lit)))} />}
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
      {count > 0 && <Count x={x + width + Math.max(shown - 1, 0) * step + 8} y={y - 18} value={count} size={24} align="end" motion={`piled:${type}`} />}
    </g>
  );
}

// the type, never the id, which means nothing on the table: "Viper · Starbuck"
export function boardShipLabel(ship: ShipProjection): string {
  return [constantLabel('ShipType', ship.type), ...shipMarks(ship)].join(' · ');
}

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
