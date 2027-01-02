// What a location's popover shows: its card, the allies on it with their trauma tokens, its own trauma token, and on the
// "Bridge" the mission completed.
import type { ReactNode } from 'react';
import { ArtImg } from '../../art/Art';
import { cardArt, characterArt, locationArt, traumaArt, type ArtRef } from '../../art/images';
import { constantLabel, playerLabel } from '../../labels/describe';
import type { AllyProjection, Character, GameProjection, LocationTrauma, PlayerProjection } from '../../wire/types';
import { activeMissionReached } from '../distance';
import { missionPlate } from './ShipBox';

export function alliesOn(game: GameProjection, location: string): AllyProjection[] {
  return (game.ionianNebula?.allies ?? []).filter((ally) => ally.location === location && ally.card);
}

export function traumaOn(game: GameProjection, location: string): LocationTrauma | undefined {
  return game.ionianNebula?.locationTrauma?.find((trauma) => trauma.location === location);
}

/** Null for a space area, which has no card. */
export function locationPreview(game: GameProjection, location: string): { art: ArtRef; extra?: ReactNode } | null {
  const art = locationArt(location);
  if (!art) {
    return null;
  }
  const mission = location === 'BRIDGE' && missionPlate(game) === 'PASSED' && !activeMissionReached(game) ? cardArt('MissionCard', game.missions?.active) : null;
  const allies = alliesOn(game, location);
  const spot = traumaOn(game, location);
  return { art, extra: mission || allies.length > 0 || spot ? <LocationBeside mission={mission} allies={allies} spot={spot} players={game.players ?? []} /> : undefined };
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

function MissionBeside({ art }: { art: ArtRef }) {
  return (
    <figure className="preview-mission">
      <figcaption>Mission completed</figcaption>
      <ArtImg art={art} preview={false} />
    </figure>
  );
}
