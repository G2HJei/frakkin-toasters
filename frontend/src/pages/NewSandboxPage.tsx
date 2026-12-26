import { useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { useCreateSandbox, useImportSandbox, useMe } from '../api/queries';
import { ArtPreview } from '../art/Art';
import { constantLabel } from '../labels/describe';
import { DEFAULT_OPTIONS } from '../labels/gameOptions';
import { sandboxName } from '../labels/sandboxName';
import { useHoldReload } from '../live/newBuild';
import { ObjectiveCard_VALUES, type ObjectiveCard } from '../wire/types';
import { GameOptionsPicker } from './GameOptionsPicker';
import { usePageTitle } from './pageTitle';

const PLAYERS = 4;
const OBJECTIVE = 'KOBOL';

export function NewSandboxPage() {
  usePageTitle('New sandbox');
  const navigate = useNavigate();
  const create = useCreateSandbox();
  const importJournal = useImportSandbox();
  const me = useMe().data;
  const name = () => (me ? sandboxName(me.name) : undefined);
  const [players, setPlayers] = useState(PLAYERS);
  const [seed, setSeed] = useState('');
  const [objective, setObjective] = useState<ObjectiveCard>(OBJECTIVE);
  const [options, setOptions] = useState(DEFAULT_OPTIONS);
  useHoldReload(players !== PLAYERS || seed !== '' || objective !== OBJECTIVE || options !== DEFAULT_OPTIONS);

  return (
    <main className="page narrow">
      <Link className="back-link" to="/play">
        ← Play
      </Link>
      <header className="page-head">
        <h1 className="label">New sandbox</h1>
        <p className="muted">You play every seat and see everything, and you can undo, set up scenarios and export the journal.</p>
      </header>
      <form
        className="panel cf form-panel"
        onSubmit={(event) => {
          event.preventDefault();
          create.mutate(
            { playerCount: players, seed: seed.trim() === '' ? null : Number(seed), objective, options, name: name() },
            { onSuccess: ({ id }) => navigate(`/games/${id}`) },
          );
        }}
      >
        <label className="field">
          <span className="field-name">Players</span>
          <select value={players} onChange={(event) => setPlayers(Number(event.target.value))} aria-label="players">
            {[3, 4, 5, 6, 7].map((count) => (
              <option key={count} value={count}>
                {count}
              </option>
            ))}
          </select>
        </label>
        <label className="field">
          <span className="field-name">Objective</span>
          <select value={objective} onChange={(event) => setObjective(event.target.value as ObjectiveCard)} aria-label="objective">
            {ObjectiveCard_VALUES.map((each) => (
              <option key={each} value={each}>
                {constantLabel('ObjectiveCard', each)}
              </option>
            ))}
          </select>
        </label>
        <label className="field">
          <span className="field-name">Seed</span>
          <input value={seed} onChange={(event) => setSeed(event.target.value.replace(/[^0-9]/g, ''))} placeholder="random" aria-label="seed" />
        </label>
        <details className="sandbox-options">
          <summary>Options</summary>
          <GameOptionsPicker options={options} onChange={setOptions} />
        </details>
        <button type="submit" className="primary" disabled={create.isPending}>
          Start the sandbox
        </button>
        {create.error && <p className="error">{create.error.message}</p>}
      </form>
      <div className="panel cf form-panel">
        <label className="field">
          <span className="field-name">Import a journal</span>
          <input
            type="file"
            accept="application/json,.json"
            aria-label="journal file"
            onChange={(event) => {
              const file = event.target.files?.[0];
              if (file) {
                importJournal.mutate({ file, name: name() }, { onSuccess: ({ id }) => navigate(`/games/${id}`) });
              }
            }}
          />
        </label>
        {importJournal.error && <p className="error">{importJournal.error.message}</p>}
      </div>
      {/* the sheets of the characters to ban */}
      <ArtPreview />
    </main>
  );
}
