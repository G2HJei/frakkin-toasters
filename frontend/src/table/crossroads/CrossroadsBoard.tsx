import { useMemo, useState, type CSSProperties, type ReactNode } from 'react';
import { ArtImg } from '../../art/Art';
import { Words } from '../../art/Words';
import { cardArt, characterArt, deckBackArt, traumaArt } from '../../art/images';
import { ArtSlot } from '../../input/ArtSlot';
import { anchorOf, useAnswering } from '../../input/boardAnswers';
import { targetKey, type Target } from '../../input/answers';
import { constantLabel } from '../../labels/describe';
import type { CrossroadsCard, CrossroadsStep, TraumaToken } from '../../wire/types';
import { Badge, TitleBadge } from '../players/Badge';
import { usePlayback } from '../playback';
import { Revealing } from '../reveal';
import { useTable } from '../tableContext';
import { seatPlaces } from './crossroads.layout';
import { useCrossroads } from './crossroadsStore';
import { revealLines, sideOf, type CrossroadsView, type SeatView, type Side, type Stage, type TokenSlot } from './crossroadsView';

// what is happening, under the board's name
export const WHAT: Record<CrossroadsStep, string> = {
  BATTLE: 'A Cylon ambush: the battle is set around Galactica',
  PICKS: 'Each player plays a trauma token beside his card, face down',
  REVEALS: 'The cards are revealed, from the current player clockwise',
  TRIAL: 'The Trial: who holds the most trauma leaves the game',
  OVER: 'The phase is over: how it went',
};

const PLATES: { name: string; steps: CrossroadsStep[]; note?: string }[] = [
  // the battle always sets up the same ships, with as many vipers as the Reserves hold (rule 15.2)
  { name: 'Battle of the Ionian Nebula', steps: ['BATTLE'], note: '2 basestars · 8 raiders · vipers launched' },
  { name: 'Crossroads', steps: ['PICKS', 'REVEALS'] },
  { name: 'Trial', steps: ['TRIAL'] },
];
const ORDER: CrossroadsStep[] = ['BATTLE', 'PICKS', 'REVEALS', 'TRIAL', 'OVER'];

// the Trial's steps (rule 15.4.1), in short
const BEATS = [
  'The played tokens and those on the board go back to the pool; the cards and the allies leave the game',
  'Every stack is turned face up',
  'Each human discards his benevolent tokens, each Cylon his antagonistic ones',
  'A stack of 2 or fewer is discarded',
  'The most tokens left are eliminated',
  'The trauma tokens go back in the box',
];

const STATES: Record<NonNullable<SeatView['state']>, string> = { deciding: 'deciding', ready: 'ready', resolving: 'resolving', done: 'done' };

const RESULT_TOKENS: { token: TraumaToken; label: string }[] = [
  { token: 'BENEVOLENT', label: 'Upper result' },
  { token: 'ANTAGONISTIC', label: 'Lower result' },
];

/**
 * The Crossroads board: the seats around an oval in turn order, clockwise from the viewer at the bottom (an observer has
 * the current player there), and the stage in its middle, step by step. Its buttons answer through the same moves as
 * the turn panel, which keeps them too: the token pick, a result without a token, a player the result names, the
 * President's pick at the Trial.
 */
export function CrossroadsBoard({ view }: { view: CrossroadsView }) {
  const places = seatPlaces(view.seats.length);
  return (
    <div className={`crossroads-board step-${view.step.toLowerCase()}`} data-motion-in="crossroads">
      <StepTrack step={view.step} />
      <div className="cr-table">
        <div className="cr-oval" aria-hidden="true" />
        <div className="cr-stage">
          <StageView stage={view.stage} view={view} />
        </div>
        <ol className="cr-seats">
          {view.seats.map((seat, index) => (
            <Seat key={seat.playerNumber} seat={seat} view={view} index={index} style={{ '--x': `${places[index].x}%`, '--y': `${places[index].y}%`, '--i': index } as CSSProperties} />
          ))}
        </ol>
      </div>
    </div>
  );
}

function StepTrack({ step }: { step: CrossroadsStep }) {
  const at = ORDER.indexOf(step);
  return (
    <ol className="cr-track" aria-label="steps">
      {PLATES.map((plate) => {
        const first = ORDER.indexOf(plate.steps[0]);
        const last = ORDER.indexOf(plate.steps[plate.steps.length - 1]);
        const state = at > last ? 'done' : at >= first ? 'on' : '';
        return (
          <li key={plate.name} className={`cr-plate ${state}`.trim()} data-motion={`plate:${plate.name}:${state}`} aria-current={state === 'on' ? 'step' : undefined}>
            <span className="cr-plate-name">{plate.name}</span>
            {plate.note && <small>{plate.note}</small>}
          </li>
        );
      })}
    </ol>
  );
}

function Seat({ seat, view, index, style }: { seat: SeatView; view: CrossroadsView; index: number; style: CSSProperties }) {
  const table = useTable();
  const { offer, onTarget } = useAnswering();
  const target: Target = { type: 'player', playerNumber: seat.playerNumber };
  const lit = offer.targets.has(targetKey(target));
  const name = table.playerName(seat.playerNumber);
  const portrait = characterArt(seat.character);
  // cut like the mats; "you" would take the table's chip style (.table-page .you), so the viewer's seat is "mine"
  const classes = ['cr-seat', 'cf', seat.you ? 'mine' : '', seat.state === 'resolving' ? 'lit' : '', lit ? 'target' : '', seat.eliminated ? 'out' : ''].filter(Boolean).join(' ');
  return (
    <li className={classes} style={style} data-player={seat.playerNumber} data-seat={index} data-motion-in={`seat-${seat.playerNumber}`} aria-label={name}>
      <div className="cr-who">
        <span className="cr-portrait">{portrait ? <ArtImg art={portrait} className="cr-avatar" /> : <span className="cr-avatar empty" />}</span>
        <span className="cr-names">
          <strong>{name}</strong>
          <span className="cr-badges">
            {seat.you && <em className="you">you</em>}
            {seat.current && <Badge className="current" art={null} label="Current" />}
            {seat.president && <TitleBadge title="PRESIDENT" />}
            {seat.cylon && <Badge className="cylon" art={null} label="Cylon" />}
            {seat.judged && <Badge className={`judged ${seat.judged.toLowerCase()}`} art={null} label={seat.judged === 'human' ? 'Judged human' : 'Judged Cylon'} />}
            {/* the Trial put him out of the game, as his mat says (rule 15.4.1.1) */}
            {seat.eliminated && <Badge className="eliminated" art={null} label="Eliminated" />}
          </span>
        </span>
      </div>
      <div className="cr-slots">
        {seat.card && <CardSlot seat={seat} faded={view.step === 'TRIAL'} />}
        {seat.token && <TokenSlotView slot={seat.token} playerNumber={seat.playerNumber} />}
        <Stack seat={seat} />
      </div>
      {seat.state && (
        <p className={`cr-state ${seat.state}`} data-motion={`state:${seat.state}`}>
          {STATES[seat.state]}
        </p>
      )}
      {lit && (
        <button type="button" className="option cr-pick" onClick={(event) => onTarget(target, anchorOf(event))}>
          {view.asks === 'ChooseTrialEliminationEvent' ? 'Eliminate' : 'Choose'}
        </button>
      )}
    </li>
  );
}

function CardSlot({ seat, faded }: { seat: SeatView; faded: boolean }) {
  const card = seat.card!;
  const face = card.face ? cardArt('CrossroadsCard', card.face) : null;
  const back = deckBackArt('CROSSROADS');
  const className = ['cr-card', faded ? 'faded' : ''].filter(Boolean).join(' ');
  const motion = `crossroads-card:${card.face ?? 'down'}`;
  const body = (
    <>
      {/* by its face, so that it flips over as it turns up */}
      {face ? <ArtImg key={card.face} art={face} className="cr-card-face" /> : back && <ArtImg art={back} className="cr-card-back" preview={false} />}
      {card.result && <span className={`cr-mark ${card.result}`} data-motion={`result:${card.result}`} />}
    </>
  );
  if (card.secret) {
    return (
      <Revealing
        id={`crossroads-card-${seat.playerNumber}`}
        title="Crossroads Card"
        sections={[{ title: 'Face down', cards: [{ art: cardArt('CrossroadsCard', card.secret), label: constantLabel('CrossroadsCard', card.secret) }], hidden: true }]}
        className={className}
        motion={motion}
      >
        {body}
      </Revealing>
    );
  }
  return (
    <span className={className} data-motion={motion}>
      {body}
    </span>
  );
}

function TokenSlotView({ slot, playerNumber }: { slot: TokenSlot; playerNumber: number }) {
  switch (slot.kind) {
    case 'empty':
      return <span className="cr-token empty" data-motion="token:none" title="No token yet" />;
    case 'none':
      return (
        <span className="cr-token-none" data-motion={`token:${slot.chosen ? 'chosen' : 'chooses'}`}>
          {slot.chosen ? 'chose at the reveal' : 'chooses at the reveal'}
        </span>
      );
    case 'face': {
      const art = traumaArt(slot.token);
      return (
        <span className="cr-token face" data-motion={`token:${slot.token}`}>
          {art && <ArtImg key={slot.token} art={art} className="cr-token-art" preview={false} />}
        </span>
      );
    }
    case 'down': {
      const back = traumaArt(null);
      const body = back && <ArtImg art={back} className="cr-token-art" preview={false} />;
      if (slot.secret) {
        return (
          <Revealing
            id={`crossroads-token-${playerNumber}`}
            title="Trauma token played"
            sections={[{ title: 'Face down', cards: [{ art: traumaArt(slot.secret), label: constantLabel('TraumaToken', slot.secret) }], hidden: true }]}
            className="cr-token down"
            motion="token:down"
          >
            {body}
          </Revealing>
        );
      }
      return (
        <span className="cr-token down" data-motion="token:down">
          {body}
        </span>
      );
    }
  }
}

function Stack({ seat }: { seat: SeatView }) {
  const { stack } = seat;
  if (stack.count === 0) {
    return (
      <span className="cr-stack none" data-motion="stack:none">
        no tokens
      </span>
    );
  }
  const shown: (TraumaToken | null)[] = stack.faces ?? Array.from({ length: Math.min(stack.count, 5) }, () => null);
  const body = (
    <>
      {/* each chip in a slot that narrows where the seat is tight, the chip overlapping the next one */}
      <span className="cr-chips">
        {shown.slice(0, 6).map((token, index) => {
          const art = traumaArt(token);
          return (
            art && (
              <span key={index} className="cr-chip" data-motion={`chip:${token}`}>
                <ArtImg art={art} className="cr-stack-token" preview={false} />
              </span>
            )
          );
        })}
      </span>
      <span className="n" data-motion={`tokens:${stack.count}`}>
        ×{stack.count}
      </span>
    </>
  );
  // the Trial's count is the stack's, the highest lit
  const className = seat.trial?.highest ? 'cr-stack high' : 'cr-stack';
  if (stack.secret) {
    return (
      <Revealing
        id={`crossroads-stack-${seat.playerNumber}`}
        title="Trauma"
        sections={[{ title: 'Face down', cards: stack.secret.map((token) => ({ art: traumaArt(token), label: constantLabel('TraumaToken', token) })), hidden: true }]}
        className={className}
        label={`${stack.count} trauma`}
      >
        {body}
      </Revealing>
    );
  }
  return (
    <span className={className} aria-label={`${stack.count} trauma`}>
      {body}
    </span>
  );
}

function StageView({ stage, view }: { stage: Stage; view: CrossroadsView }) {
  switch (stage.kind) {
    case 'battle':
      return (
        <div className="cr-text" data-motion="stage:battle">
          <h3>The battle</h3>
          <p>A basestar and 4 raiders on each side of Galactica, and the vipers of the Reserves launched. The cards are dealt next.</p>
        </div>
      );
    case 'picks':
      return <PicksStage stage={stage} view={view} />;
    case 'reveal':
      return <RevealStage stage={stage} view={view} />;
    case 'trial':
      return <TrialStage stage={stage} view={view} />;
    case 'over':
      return <OverStage stage={stage} />;
  }
}

function PicksStage({ stage, view }: { stage: Extract<Stage, { kind: 'picks' }>; view: CrossroadsView }) {
  const table = useTable();
  const [hover, setHover] = useState<TraumaToken | null>(null);
  if (stage.playerNumber === null) {
    return (
      <div className="cr-text" data-motion="stage:picks">
        <h3>The picks</h3>
        <p>Each player with trauma plays one of his tokens beside his card, face down. A player without picks his result at the reveal.</p>
      </div>
    );
  }
  const mine = view.asks === 'PlayCrossroadsTokenEvent';
  const owner = view.seats.find((seat) => seat.playerNumber === stage.playerNumber);
  const whose = owner?.you ? 'Your card' : `${table.playerName(stage.playerNumber)}'s card`;
  const lit = sideOf(hover) ?? sideOf(stage.played);
  const hints = stage.played ? [] : stage.tokens.filter(({ token }) => sideOf(token));
  return (
    <div className="cr-focus" data-motion={`stage:picks:${stage.playerNumber}`}>
      <BigCard card={stage.card} lit={lit} token={stage.played} />
      <div className="cr-side" data-motion={`picks:${mine}:${stage.played}:${stage.tokens.length}`}>
        <h3>
          {whose}
          {stage.card && `: ${constantLabel('CrossroadsCard', stage.card)}`}
        </h3>
        {mine ? (
          <p>Play one of the trauma tokens beside it, face down. Its kind picks the result at the reveal: benevolent the upper one, antagonistic the lower.</p>
        ) : stage.played ? (
          <p>{aToken(stage.played)} lies beside it. The cards are revealed once every player has played.</p>
        ) : stage.tokens.length === 0 ? (
          <p>No trauma to play: the result is picked as the card is revealed.</p>
        ) : (
          <p>The others are playing their tokens.</p>
        )}
        {stage.tokens.length > 0 && !stage.played && (
          <TokenButtons
            options={stage.tokens.map(({ token, count }) => ({ token, label: `${constantLabel('TraumaToken', token)} ×${count}` }))}
            onHover={setHover}
          />
        )}
        {/* every kind's hint laid out at once, the hovered one seen: a hint that came and went would move the centered
            buttons from under the pointer, which would take it away again */}
        {hints.length > 0 && (
          <p className="cr-hint cr-hints">
            {hints.map(({ token }) => (
              <span key={token} className={token === hover ? 'on' : undefined}>
                {constantLabel('TraumaToken', token)} picks the {sideOf(token)} result.
              </span>
            ))}
          </p>
        )}
      </div>
    </div>
  );
}

function RevealStage({ stage, view }: { stage: Extract<Stage, { kind: 'reveal' }>; view: CrossroadsView }) {
  const table = useTable();
  const story = usePlayback((state) => state.story);
  const hidden = usePlayback((state) => state.hidden);
  const entering = usePlayback((state) => state.entering);
  const lines = useMemo(() => revealLines(story, hidden, stage.playerNumber), [story, hidden, stage.playerNumber]);
  const [hover, setHover] = useState<TraumaToken | null>(null);
  const choosing = view.asks === 'ChooseCrossroadsResultEvent';
  const side = stage.result;
  return (
    <div className="cr-focus" data-motion={`stage:reveal:${stage.playerNumber}`}>
      <BigCard key={stage.playerNumber} card={stage.card} lit={sideOf(hover) ?? side} token={stage.token} />
      <div className="cr-side">
        <h3>
          {table.playerName(stage.playerNumber)}
          {stage.card && `: ${constantLabel('CrossroadsCard', stage.card)}`}
        </h3>
        <p data-motion={`result:${stage.token}:${side}`}>
          {stage.token
            ? `${aToken(stage.token)}: the ${sideOf(stage.token) ?? ''} result.`
            : side
              ? `No token: the ${side} result was chosen.`
              : 'No token: the result is picked now.'}
        </p>
        {choosing && <TokenButtons options={RESULT_TOKENS} onHover={setHover} />}
        {view.asks === 'CrossroadsTargetEvent' && <p className="cr-hint">Choose a player on his seat, or in the turn panel.</p>}
        <ul className="cr-effects" aria-label="effects">
          {lines.map((line) => (
            <li key={line.key} className={line.key === entering ? 'new' : undefined} data-motion="">
              {line.actor !== null && <span className="cr-actor">{table.playerName(line.actor)}</span>}
              <Words parts={line.words} />
            </li>
          ))}
        </ul>
      </div>
    </div>
  );
}

// a trauma token's kind as an answer: the token to play, or the result of a player without one. Rows like the turn
// panel's answers, each as wide as the others.
function TokenButtons({ options, onHover }: { options: { token: TraumaToken; label: string }[]; onHover(token: TraumaToken | null): void }) {
  const { offer, onTarget } = useAnswering();
  return (
    <div className="cr-buttons">
      {options.map(({ token, label }) => {
        const target: Target = { type: 'card', deck: 'TraumaToken', card: token };
        const on = offer.targets.has(targetKey(target));
        const art = traumaArt(token);
        return (
          <button
            key={token}
            type="button"
            className="option answer-row cr-button"
            disabled={!on}
            onMouseEnter={() => onHover(token)}
            onMouseLeave={() => onHover(null)}
            onFocus={() => onHover(token)}
            onBlur={() => onHover(null)}
            onClick={(event) => onTarget(target, anchorOf(event))}
          >
            {/* hovering lights the band it picks on the card beside, so no preview over it */}
            <ArtSlot refs={art ? [art] : []} preview={false} />
            <span>{label}</span>
          </button>
        );
      })}
    </div>
  );
}

function TrialStage({ stage, view }: { stage: Extract<Stage, { kind: 'trial' }>; view: CrossroadsView }) {
  const table = useTable();
  const picks = view.asks === 'ChooseTrialEliminationEvent';
  const waits = view.waitsFor?.action === 'ChooseTrialEliminationEvent';
  const count = view.seats.find((seat) => seat.playerNumber === stage.tie[0])?.trial?.count ?? 0;
  return (
    <div className="cr-text" data-motion="stage:trial">
      <Beats beat={stage.beat} />
      {stage.tie.length > 1 && (
        <Banner title={`Tied at ${count}`}>
          {listed(stage.tie.map((number) => table.playerName(number)))} hold {count} each. Every tied Cylon is eliminated, and one tied human, whom the
          President picks.{' '}
          {picks ? 'Pick him on his seat, or in the turn panel.' : waits ? `${table.playerName(view.waitsFor!.player)} is choosing.` : ''}
        </Banner>
      )}
    </div>
  );
}

function OverStage({ stage }: { stage: Extract<Stage, { kind: 'over' }> }) {
  const table = useTable();
  return (
    <div className="cr-text" data-motion="stage:trial">
      <Beats beat={BEATS.length + 1} />
      <p className="cr-summary" data-motion="summary">{stage.eliminated.length > 0 ? `Eliminated: ${listed(stage.eliminated.map((number) => table.playerName(number)))}.` : 'Nobody was eliminated.'}</p>
      {/* the board stays after the phase, for the players to look it over, until one of them leaves it */}
      <button type="button" className="option cr-main-board" onClick={() => useCrossroads.getState().hide()}>
        Go to main board
      </button>
    </div>
  );
}

function Beats({ beat }: { beat: number }) {
  return (
    <ol className="cr-beats">
      {BEATS.map((text, index) => (
        <li key={index} data-motion={`beat:${index}:${Math.sign(index + 1 - beat)}`} className={index + 1 < beat ? 'done' : index + 1 === beat ? 'now' : undefined} style={{ '--i': index } as CSSProperties}>
          {text}
        </li>
      ))}
    </ol>
  );
}

function Banner({ title, children }: { title: string; children: ReactNode }) {
  return (
    <div className="cr-banner" data-motion={`banner:${title}`} role="status">
      <b>{title}</b>
      {children}
    </div>
  );
}

// the card shown large, its result lit and the other dimmed, its token on it
function BigCard({ card, lit, token }: { card: CrossroadsCard | null; lit: Side | null; token: TraumaToken | null }) {
  const art = card ? cardArt('CrossroadsCard', card) : deckBackArt('CROSSROADS');
  const tokenArt = token ? traumaArt(token) : null;
  return (
    <div className="cr-big" data-motion={`big:${card}`}>
      {art && <ArtImg key={card ?? 'back'} art={art} className="cr-big-art" />}
      {card && lit && (
        <>
          <span className={`cr-band lit ${lit}`} data-motion={`band:lit:${lit}`} />
          <span data-motion={`band:dim:${lit}`} className={`cr-band dim ${lit === 'upper' ? 'lower' : 'upper'}`} />
        </>
      )}
      {tokenArt && <ArtImg key={token} art={tokenArt} className={`cr-on-token ${sideOf(token) ?? ''}`} preview={false} motion={`played:${token}`} />}
    </div>
  );
}

// "a benevolent token", "an antagonistic token"
function aToken(token: TraumaToken): string {
  const kind = constantLabel('TraumaToken', token).toLowerCase();
  return `${/^[aeiou]/.test(kind) ? 'An' : 'A'} ${kind} token`;
}

function listed(names: string[]): string {
  return names.length <= 1 ? (names[0] ?? '') : `${names.slice(0, -1).join(', ')} and ${names[names.length - 1]}`;
}
