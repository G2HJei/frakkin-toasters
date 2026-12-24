import { useEffect, useRef } from 'react';
import { CardTile, CharacterToken, previewHandlers } from '../art/Art';
import { Glyph, WinnerMark } from '../art/Glyph';
import { locationArt } from '../art/images';
import { choiceArt } from '../art/refs';
import { partArt, Words } from '../art/Words';
import { constantLabel } from '../labels/describe';
import { pauseOf } from '../labels/pause';
import { endingHeading } from '../labels/results';
import { ruleFor } from '../labels/rules';
import { RuleLink } from '../table/reference/ReferenceDrawer';
import { useGameStore } from '../live/gameStore';
import { useIsLive } from '../table/playback';
import { useResults } from '../table/results/ResultsDialog';
import { sandboxUser, useTable } from '../table/tableContext';
import { activeAllyArt, PlayerPortrait } from '../table/turn/TurnPanel';
import { AnswerPanel, choiceCardKeys } from './AnswerPanel';
import type { Answer, Move } from './answers';
import { AutoPassButton } from './AutoPassButton';
import { CardsAhead } from './CardsAhead';
import { SkipCheckCards } from './SkipCheckCards';
import { WaitingTip } from './WaitingTip';

export interface InputPanelProps {
  onMove(move: Move, event: Answer | null): void;
  // the cards the engine puts into the skill check for the viewer once it asks him (CardsAhead); null takes them back
  onCardsAhead?(event: Answer | null): void;
}

export function InputPanel({ onMove, onCardsAhead }: InputPanelProps) {
  const table = useTable();
  const rejected = useGameStore((state) => state.rejected);
  const asked = useGameStore((state) => state.asked);
  // the table has lines to play until it shows what the game waits for
  const isLive = useIsLive();
  // a move chose its option and answers the decision it asks next: the panel waits for it
  const sending = useGameStore((state) => state.intent !== null);
  // a move is on its way: the answers shown are the last game's until its reply comes
  const awaiting = useGameStore((state) => state.awaiting);
  const input = table.game?.input ?? null;
  const outcome = table.game?.outcome ?? null;
  const hasReport = useGameStore((state) => state.report !== null);
  // what every option names, but the cards the options lie as and the ally the turn panel shows as the card being resolved
  const tiled = choiceCardKeys(input, table);
  const ally = activeAllyArt(table.game)?.key;
  const art = input?.kind === 'Choose' ? choiceArt(input.options ?? []).filter((ref) => !tiled.has(ref.key) && ref.key !== ally) : [];

  // the viewer is asked: a Choose or a Decide only reaches the one who answers
  const yourMove = input?.kind === 'Choose' || input?.kind === 'Decide';
  // the game waits for someone else: a seat it names, or a secret input that may be anyone's
  const waiting = input?.kind === 'WaitingFor' || input?.kind === 'Waiting';
  // a player has the toggles, an observer is never asked
  const answersFor = sandboxUser(table) || table.game?.viewer?.kind === 'PlayerViewer';
  const pause = pauseOf(input, { ...table, artOf: partArt });
  // the game waits for a seat whose user isn't there, or that nobody holds
  const waitedFor = input?.kind === 'WaitingFor' ? (input.players ?? []) : [];
  // who holds the seat the heading names: a Choose or a Decide asks the viewer himself, and a bot's seat names its bot
  // under the heading
  const user = waitedFor.length === 1 && table.seatState(waitedFor[0]) !== 'bot' ? table.userName(waitedFor[0]) : null;
  const panelRef = useRef<HTMLElement>(null);
  // a new input starts at its top, not where the last one was scrolled to: the turn's panel scrolls as a whole
  // (TablePage's .turn-scroll), and brings the decision's top back under its tab where it went past it
  useEffect(() => {
    const panel = panelRef.current;
    const scroller = panel?.closest('.turn-scroll');
    if (panel && scroller) {
      const above = scroller.getBoundingClientRect().top - panel.getBoundingClientRect().top;
      if (above > 0) {
        scroller.scrollTop -= above;
      }
    }
  }, [asked, isLive]);
  return (
    // the lower part of the turn's panel, which lights up while the viewer is asked (TablePage)
    <section ref={panelRef} className={['input-panel', yourMove && 'asking', sending && 'sending'].filter(Boolean).join(' ')} aria-label="input" aria-busy={sending || awaiting}>
      <div className="input-head">
        <div className="input-title">
          <div className="input-who">
            {/* the heading names the player */}
            {pause.player !== null && (
              <span aria-hidden="true">
                <PlayerPortrait player={pause.player} />
              </span>
            )}
            <h2>{isLive ? pause.heading : 'The game plays on'}</h2>
            {/* amber as the play page's last game */}
            {outcome && <span className="badge outcome">{endingHeading(outcome.winner, false)}</span>}
            {user && <span className="user">{user}</span>}
          </div>
          {answersFor && !outcome && <AutoPassButton />}
        </div>
        {(pause.line || pause.location || ruleFor(input)) && (
          <p className="pause-line">
            {pause.line && <Words parts={pause.line} />}
            {pause.location && <PauseLocation location={pause.location} after={pause.line !== null} />}
            {ruleFor(input) && <RuleLink article={ruleFor(input)!.article} found={ruleFor(input)} />}
          </p>
        )}
        {/* while the viewer is asked, the input itself is in front of him */}
        {answersFor && !outcome && !yourMove && <SkipCheckCards />}
        {waitedFor.map((player) => (
          <SeatNote key={player} player={player} />
        ))}
      </div>
      <div className="input-body">
        {outcome && (
          <div className="game-over">
            {/* the winners by their characters, as the play page's last game shows them */}
            {(outcome.winners ?? []).length > 0 && (
              <ul className="announcement-seats">
                {(outcome.winners ?? []).map((player) => (
                  <Winner key={player} player={player} cylon={outcome.winner === 'CYLONS'} />
                ))}
              </ul>
            )}
            {/* a row of its own, as wide and as high as an answer's */}
            {hasReport && (
              <button type="button" className="option answer-row results-row" onClick={() => useResults.getState().show()}>
                <span className="art-slot">
                  <Glyph name="WINNER" />
                </span>
                <span>Results</span>
              </button>
            )}
          </div>
        )}
        {art.length > 0 && (
          <div className="choice-subject">
            {art.map((ref) => (
              <CardTile key={ref.key} art={ref} label={ref.label} size="lg" />
            ))}
          </div>
        )}
        {yourMove && <AnswerPanel key={asked} onMove={onMove} />}
        {/* a player who waits for the others to put their cards into the check picks his now */}
        {!yourMove && onCardsAhead && <CardsAhead onSend={onCardsAhead} />}
        {/* a sandbox's user is always asked, and its observers watch a test */}
        {waiting && !table.sandbox && <WaitingTip />}
      </div>
      {rejected && (
        <p className="rejected" role="alert">
          {rejected.reason === 'STALE' ? 'The game moved on: try again.' : rejected.message}
        </p>
      )}
    </section>
  );
}

// what the wait for a seat depends on besides its player: a bot, whoever isn't there, or whoever takes it
function SeatNote({ player }: { player: number }) {
  const table = useTable();
  const seat = table.seatState(player);
  const name = table.playerName(player);
  const user = table.userName(player);
  const note =
    seat === 'away'
      ? `${user ? `${user} (${name})` : name} is disconnected: the game waits for them.`
      : seat === 'bot'
        ? `${user ?? 'A bot'} decides for ${name}.`
        : seat === 'vacant'
          ? `Nobody holds ${name}'s seat: the game waits for someone to take it under "Seats".`
          : null;
  return (
    note && (
      <p className="presence-note" role="status">
        {note}
      </p>
    )
  );
}

// a seat that won: its character's token, its player's name with the trophy, and its character
function Winner({ player, cylon }: { player: number; cylon: boolean }) {
  const table = useTable();
  const character = (table.game?.players ?? []).find((candidate) => candidate.number === player)?.character ?? null;
  return (
    <li className="won">
      <CharacterToken character={character} cylon={cylon} />
      <span className="announcement-seat">
        <span className="announcement-player">
          {table.userName(player) ?? `Player ${player}`}
          <WinnerMark />
        </span>
        {character && <span className="muted small">{constantLabel('Character', character)}</span>}
      </span>
    </li>
  );
}

// where the player stands, at the pin of the board's answers, its card on hover
function PauseLocation({ location, after }: { location: string; after: boolean }) {
  const card = locationArt(location);
  return (
    <>
      {after && ' · '}
      <span className="pause-location named" {...(card ? previewHandlers(card) : {})}>
        <Glyph name="LOCATION" />
        {constantLabel('Location', location)}
      </span>
    </>
  );
}
