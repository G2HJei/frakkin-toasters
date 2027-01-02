import { useEffect, useRef } from 'react';
import { reducedMotion } from '../motion';
import { useNotes } from '../notes/Notes';
import { useTable } from '../tableContext';
import { UNFOLDS, useOpenMat } from './openMat';
import { PlayerMat, viewerIs } from './PlayerMat';

export function PlayersPanel() {
  const table = useTable();
  const panel = useRef<HTMLElement>(null);
  const players = table.game?.players ?? [];
  const you = players.findIndex((player) => viewerIs(table.game, player.number));
  // his own last, after the others in turn order
  const ordered = you >= 0 ? [...players.slice(you + 1), ...players.slice(0, you + 1)] : players;
  // a sandbox answers for the asked player
  const home = you >= 0 ? players[you].number : table.sandbox ? table.askedPlayer : null;
  const mats = useOpenMat(panel, home);

  const scrolls = useRef<ReturnType<typeof setTimeout>>(undefined);
  useEffect(() => () => clearTimeout(scrolls.current), []);
  const keep = (player: number) => {
    mats.keep(player);
    // what he wrote stays (useNotes)
    if (player !== home) {
      useNotes.getState().hide();
    }
    if (mats.open !== player) {
      clearTimeout(scrolls.current);
      scrolls.current = setTimeout(() => {
        const mat = panel.current?.querySelector(`[data-player="${player}"]`);
        mat?.scrollIntoView?.({ block: 'nearest', behavior: reducedMotion() ? 'auto' : 'smooth' });
      }, UNFOLDS);
    }
  };
  return (
    <section className="players" aria-label="players" ref={panel}>
      <div className="mats">
        {ordered.map((player) => (
          <PlayerMat
            key={player.number}
            player={player}
            open={mats.open === player.number}
            reach={mats.open === player.number ? mats.reach : 0}
            kept={mats.keeps(player.number)}
            home={player.number === home}
            onKeep={() => keep(player.number)}
            onClose={() => mats.close(player.number)}
          />
        ))}
      </div>
    </section>
  );
}

/** A player's mat beside the sheet of his character on the board, closed: a popover has no room for an open one. */
export function PlayerMatOf({ playerNumber }: { playerNumber: number }) {
  const player = useTable().game?.players?.find((candidate) => candidate.number === playerNumber);
  return player ? <PlayerMat player={player} /> : null;
}
