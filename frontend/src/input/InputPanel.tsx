import { useEffect, useRef } from 'react';
import { CardTile } from '../art/Art';
import { choiceArt } from '../art/refs';
import { partArt, Words } from '../art/Words';
import { pauseOf } from '../labels/pause';
import { ruleFor } from '../labels/rules';
import { RuleLink } from '../table/reference/ReferenceDrawer';
import { useGameStore } from '../live/gameStore';
import { useResults } from '../table/results/ResultsDialog';
import { sandboxUser, useTable } from '../table/tableContext';
import { PlayerPortrait } from '../table/turn/TurnPanel';
import { AnswerPanel, choiceCardKeys } from './AnswerPanel';
import type { Answer, Move } from './answers';
import { AutoPassButton } from './AutoPassButton';
import { toggleLabel, useSkippedPass } from './autoPass';

export interface InputPanelProps {
  onMove(move: Move, event: Answer | null): void;
}

export function InputPanel({ onMove }: InputPanelProps) {
  const table = useTable();
  const rejected = useGameStore((state) => state.rejected);
  const version = useGameStore((state) => state.version);
  // a move chose its option and answers the decision it asks next: the panel waits for it
  const sending = useGameStore((state) => state.intent !== null);
  // a move is on its way: the answers shown are the last game's until its reply comes
  const awaiting = useGameStore((state) => state.awaiting);
  const input = table.game?.input ?? null;
  const outcome = table.game?.outcome ?? null;
  const hasReport = useGameStore((state) => state.report !== null);
  // what every option names, but the cards the options lie as
  const tiled = choiceCardKeys(input, table);
  const art = input?.kind === 'Choose' ? choiceArt(input.options ?? []).filter((ref) => !tiled.has(ref.key)) : [];

  // the viewer is asked: a Choose or a Decide only reaches the one who answers
  const yourMove = input?.kind === 'Choose' || input?.kind === 'Decide';
  // the pass his toggles send for him (TablePage), which shows instead of the answers until the next game
  const skipped = useSkippedPass(input, table.game?.players?.find((player) => player.number === table.askedPlayer), table.game?.turn?.dieRoll, version);
  // a player has the toggles, an observer is never asked
  const answersFor = sandboxUser(table) || table.game?.viewer?.kind === 'PlayerViewer';
  const pause = pauseOf(input, { ...table, artOf: partArt });
  // the game waits for a seat whose user isn't there, or that nobody holds
  const waitingFor = input?.kind === 'WaitingFor' ? input.player : null;
  const seat = waitingFor !== null ? table.seatState(waitingFor) : null;
  const bodyRef = useRef<HTMLDivElement>(null);
  // a new input starts at its top, not where the last one was scrolled to
  useEffect(() => {
    if (bodyRef.current) {
      bodyRef.current.scrollTop = 0;
    }
  }, [version]);
  return (
    // the lower part of the turn's panel, which lights up while the viewer is asked (TablePage)
    <section className={`panel cf input-panel ${sending ? 'sending' : ''}`.trim()} aria-label="input" aria-busy={sending || awaiting || skipped !== null}>
      <div className="input-head">
        <div className="input-title">
          <div className="input-who">
            {/* the heading names the player */}
            {pause.player !== null && (
              <span aria-hidden="true">
                <PlayerPortrait player={pause.player} />
              </span>
            )}
            <h2>{pause.heading}</h2>
          </div>
          {answersFor && !outcome && <AutoPassButton />}
        </div>
        {(pause.line || ruleFor(input)) && (
          <p className="pause-line">
            {pause.line && <Words parts={pause.line} />}
            {ruleFor(input) && <RuleLink article={ruleFor(input)!.article} found={ruleFor(input)} />}
          </p>
        )}
        {waitingFor !== null && seat === 'away' && (
          <p className="presence-note" role="status">
            {table.playerName(waitingFor)} is disconnected: the game waits for them.
          </p>
        )}
        {waitingFor !== null && seat === 'vacant' && (
          <p className="presence-note" role="status">
            Nobody holds {table.playerName(waitingFor)}'s seat: the game waits for someone to take it under "Seats".
          </p>
        )}
      </div>
      {/* the body scrolls where the column leaves the panel less than it needs; the heading stays above it */}
      <div className="input-body" ref={bodyRef}>
        {outcome && (
          <p className="outcome">
            The {outcome.winner === 'HUMANS' ? 'humans' : 'Cylons'} win
            {outcome.winners && outcome.winners.length > 0 ? `: ${outcome.winners.map(table.playerName).join(', ')}` : ''}.{' '}
            {hasReport && (
              <button type="button" className="link" onClick={() => useResults.getState().show()}>
                Results
              </button>
            )}
          </p>
        )}
        {art.length > 0 && (
          <div className="choice-subject">
            {art.map((ref) => (
              <CardTile key={ref.key} art={ref} label={ref.label} size="lg" />
            ))}
          </div>
        )}
        {skipped ? (
          <p className="auto-passing" role="status">
            Passing for you: {skipped.toggles.map(toggleLabel).join(', ')}
          </p>
        ) : (
          yourMove && <AnswerPanel key={version} onMove={onMove} />
        )}
      </div>
      {rejected && (
        <p className="rejected" role="alert">
          {rejected.reason === 'STALE' ? 'The game moved on: try again.' : rejected.message}
        </p>
      )}
    </section>
  );
}
