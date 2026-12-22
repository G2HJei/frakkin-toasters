import { useState } from 'react';
import { useNavigate } from 'react-router';
import { useCreateSandbox, useDeleteSandbox, useMe } from '../api/queries';
import { typeLabel } from '../labels/describe';
import { wholeOptions } from '../labels/gameOptions';
import { sandboxName } from '../labels/sandboxName';
import { useGameStore } from '../live/gameStore';
import type { EventValue } from '../input/eventModel';
import { schema } from '../wire/schema';
import { useBotAnswer } from './botAnswer';
import { SetupForm } from './SetupForm';

export interface SandboxToolbarProps {
  gameId: string;
  seed: number | null;
  onUndo(): void;
  onInject(event: EventValue): void;
  // the default bot answers the asked seat once, from that seat's own view
  onBotAnswer(): void;
}

// A sandbox that ended takes no command, as any finished game: it keeps the export, the restart, the deletion and the
// inspector.
export function SandboxToolbar({ gameId, seed, onUndo, onInject, onBotAnswer }: SandboxToolbarProps) {
  const game = useGameStore((state) => state.game);
  const version = useGameStore((state) => state.version);
  const said = useBotAnswer((state) => state.said);
  const navigate = useNavigate();
  const restart = useCreateSandbox();
  const discard = useDeleteSandbox();
  const me = useMe().data;
  const [setup, setSetup] = useState<string>(schema.lists.sandboxEvents[0] ?? '');
  const over = !!game?.outcome;
  const asked = game?.input?.kind === 'Decide' || game?.input?.kind === 'Choose';

  return (
    <section className="sandbox" aria-label="sandbox">
      <h3 className="settings-head">
        Sandbox
        <span className="seed">seed {seed ?? '—'}</span>
      </h3>
      {!over && (
        <div className="toolbar">
          <button type="button" onClick={onUndo}>
            Undo
          </button>
          {asked && (
            <button type="button" onClick={onBotAnswer}>
              Let the bot answer
            </button>
          )}
        </div>
      )}
      {said && (
        <p className="muted bot-said" role="status">
          The bot ({said.policy}): {said.reason}
        </p>
      )}
      {!over && (
        <details>
          <summary>Setup</summary>
          <select className="setup-picked" value={setup} onChange={(event) => setSetup(event.target.value)} aria-label="setup">
            {schema.lists.sandboxEvents.map((name) => (
              <option key={name} value={name}>
                {typeLabel(name)}
              </option>
            ))}
          </select>
          {setup && <SetupForm key={`${setup}-${version}`} kind={setup} onSubmit={onInject} />}
        </details>
      )}
      <details>
        <summary>Inspector</summary>
        <pre className="inspector">{JSON.stringify({ input: game?.input, game }, null, 2)}</pre>
      </details>
      <div className="toolbar settings-foot">
        <button
          type="button"
          disabled={seed === null || restart.isPending}
          onClick={() =>
            restart.mutate(
              {
                playerCount: game?.players?.length ?? 3,
                seed,
                objective: game?.objective ?? undefined,
                options: wholeOptions(game?.options),
                name: me ? sandboxName(me.name) : undefined,
              },
              { onSuccess: ({ id }) => navigate(`/games/${id}`) },
            )
          }
        >
          Restart with this seed
        </button>
        <a className="button" href={`/api/games/${gameId}/journal`} download={`sandbox-${gameId}.json`}>
          Export
        </a>
        {/* the server closes every tab out of it, this one too, and the page says so */}
        <button
          type="button"
          className="danger"
          disabled={discard.isPending}
          onClick={() =>
            window.confirm('Abandon this sandbox and delete it? Export its journal first to keep it.') && discard.mutate(gameId)
          }
        >
          Abandon and delete
        </button>
      </div>
      {discard.error && (
        <p className="error" role="alert">
          {discard.error.message}
        </p>
      )}
    </section>
  );
}
