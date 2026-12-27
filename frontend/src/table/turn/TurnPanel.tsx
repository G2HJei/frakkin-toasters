import { useMemo, type CSSProperties, type ReactNode } from 'react';
import { Link } from 'react-router';
import type { Room } from '../../api/queries';
import { cardArt, characterArt, dieArt, MISSION_CHECK, skillCardArt, skillCheckArt, skillTypeArt, traumaArt, type ArtRef } from '../../art/images';
import { ArtImg, CardBack, CardTile, SkillCardBack } from '../../art/Art';
import { constantLabel, rollParts, signed, SKILL_CHECK_POPOVERS, skillCardLabel, windowLabel } from '../../labels/describe';
import { partArt, Words } from '../../art/Words';
import { DOWN_NOTICE } from '../../labels/connection';
import { isDown, type ConnectionState } from '../../live/GameSocket';
import { enumValues } from '../../wire/schema';
import type { AllyCard, AllyEncounter, AllyProjection, GameProjection, InputProjection, PicksAtOnce, PlayerPick, SkillCard, SkillCheckProjection, SkillHand } from '../../wire/types';
import { RevealingTiles, revealSkillBacks, revealSkillCards, sectionsByPlayer, useRevealHandlers, type RevealCard, type RevealSection } from '../reveal';
import { useTable, type TableContext } from '../tableContext';
import { StepIcon, type TurnStep } from './StepIcon';
import { useChanges } from '../changes';
import { activeMissionReached } from '../distance';
import { storyLines, useLastInput, usePlayback } from '../playback';
import { faceDownBy, type CheckCount, type CheckStory } from '../log/story';
import { pilesByPlayer, type PlayedCards } from '../skillCards';
import { useReference } from '../reference/ReferenceDrawer';
import { SettingsButton } from '../settings/SettingsButton';
import { TipButton } from '../TipButton';
import { PlaybackRow } from '../PlaybackBar';

const STEPS: TurnStep[] = ['RECEIVE_SKILLS', 'MOVEMENT', 'ACTION', 'CRISIS', 'ACTIVATE_CYLON_SHIPS', 'PREPARE_FOR_JUMP', 'DISCARD'];

// the turn's panel's first row, apart from the turn: it stays while the rest of the panel scrolls under it (TablePage)
export function TurnTab({ name, connection, room }: { name: string; connection: ConnectionState; room: Room | null }) {
  return (
    <div className="tab">
      <Link to="/play" className="back-home" aria-label="Back to Play" title="Back to Play">
        ←<img src="/logo.svg" alt="" className="logo" />
      </Link>
      <span className="tab-name" title={name}>
        {name || 'Game'}
      </span>
      {/* a connection that is down says why in the dialog over the table (ConnectionLost) */}
      {isDown(connection) ? (
        <small className={`connection ${connection}`}>{DOWN_NOTICE[connection].short}</small>
      ) : (
        connection !== 'open' && <small className={`connection ${connection}`}>{connection}</small>
      )}
      <span className="tab-links">
        <ReferenceButton />
        <SettingsButton room={room} />
      </span>
    </div>
  );
}

/** @param playback whether the play-by-play's controls lie under the turn's row: not in the mobile layout (TablePage) */
export function TurnPanel({ playback = false }: { playback?: boolean }) {
  const table = useTable();
  const game = table.game;
  const lastInput = useLastInput();
  if (!game) {
    return null;
  }
  const turn = game.turn;
  const otherActs = !!turn && turn.actingPlayer !== turn.currentPlayer;
  const turnName = (playerNumber: number) => table.playerName(playerNumber);
  const check = game.skillCheck;
  // the Crisis Cards kept in play lie on the board only: in its free space, or in the distance pile
  const { cards: turnCards, active } = turnStack(game, lastInput);
  const resolvedInterrupts = turn?.resolvedInterruptCards ?? [];
  const interruptWindow = turn?.interruptWindow ?? null;
  // the turn's last roll stays shown, so a window about no roll gets a frame of its own
  const rollWindow = !!interruptWindow && !!turn?.dieRoll && ROLL_WINDOWS.includes(interruptWindow.kind);
  const side = turnCards.length > 0 || !!turn?.dieRoll || !!interruptWindow || resolvedInterrupts.length > 0;
  // a game over shows the turn it ended in, then only its results (InputPanel)
  const over = !!game.outcome;
  return (
    <section className="turn" aria-label="turn" data-motion-in="turn">
      {turn && (
        <div className="turn-row">
          {/* red names the character acting now: the current one, or the other one beside him, who is then amber. The
              lines say only "T4" and the names, so the titles and the heading's name say what they are, and the titles
              name the character too where his line cuts the name short */}
          <h2
            className="turn-lines"
            aria-label={`Turn ${turn.number}: ${turnName(turn.currentPlayer)}${otherActs ? `, acting: ${turnName(turn.actingPlayer)}` : ''}`}
          >
            <span
              className={`turn-line ${otherActs ? '' : 'acting'}`.trim()}
              data-motion={`turn:${turn.number}:${turnName(turn.currentPlayer)}:${otherActs}`}
              title={`Turn ${turn.number}, ${otherActs ? 'current player' : 'current and acting player'}: ${turnName(turn.currentPlayer)}`}
            >
              <span>T{turn.number}</span>
              <strong>{turnName(turn.currentPlayer)}</strong>
            </span>
            {otherActs && (
              <span className="turn-line acting" data-motion={`acting:${turnName(turn.actingPlayer)}`} title={`acting player: ${turnName(turn.actingPlayer)}`}>
                <strong>{turnName(turn.actingPlayer)}</strong>
              </span>
            )}
          </h2>
          <Steps step={turn.step} />
        </div>
      )}
      {playback && <PlaybackRow />}
      {!over && turn && (turn.endedEarly || turn.returnsToCrisisStep) && (
        <p className="note" data-motion={`note:${turn.endedEarly}:${turn.returnsToCrisisStep}`}>
          {turn.endedEarly ? 'The turn ended early. ' : ''}
          {turn.returnsToCrisisStep ? 'The turn returns to the Crisis step.' : ''}
        </p>
      )}
      {/* the cards at full size, stacked left to right with the active one whole on top, each card naming itself, and
          under them the turn's other cards, each group in a frame named on its edge; the skill check beside them */}
      {!over && (
        <div className="turn-body">
          {side && (
            <div className="turn-side">
              {turnCards.length > 0 && (
                <div className="turn-cards" role="group" aria-label="cards of the turn" data-flight="crisis" style={{ '--cards': turnCards.length } as CSSProperties}>
                  {turnCards.map((card, index) => (
                    <div
                      key={index}
                      className={`stack-card ${index === active ? 'active' : ''}`.trim()}
                      // the further from the active card, the lower
                      style={{ '--at': index, '--z': turnCards.length - Math.abs(index - active) } as CSSProperties}
                    >
                      <CardTile art={card.art} label={card.label} size="full" />
                      {card.encounter && <EncounterMarks encounter={card.encounter} />}
                    </div>
                  ))}
                </div>
              )}
              {turn?.dieRoll && <DieRoll withWindow={rollWindow} />}
              {interruptWindow && !rollWindow && (
                <Frame name={`window:${interruptWindow.kind}`} label={`Interrupt cards ${windowLabel(interruptWindow.kind)}`}>
                  <WindowCards />
                </Frame>
              )}
              {resolvedInterrupts.length > 0 && (
                <Frame
                  name="interrupts"
                  label="Interrupt cards played this turn"
                  reveal={cardsReveal(
                    table,
                    'interrupts-resolved',
                    'Interrupt cards played this turn',
                    resolvedInterrupts.map((played) => ({ player: played.playerNumber, card: played.card })),
                  )}
                >
                  <ByPlayer cards={resolvedInterrupts.map((played) => ({ player: played.playerNumber, card: played.card }))} />
                </Frame>
              )}
            </div>
          )}
          {check && (
            <div className="turn-details" data-motion={`check:${check.type}`}>
              <SkillCheck />
            </div>
          )}
        </div>
      )}
      {!over && game.picks && <Picks picks={game.picks} />}
    </section>
  );
}

// The Skill Cards several players draw or discard at once, in the open: who decided, with the colors he draws or the
// cards he discards, and whom the game still waits for.
function Picks({ picks }: { picks: PicksAtOnce }) {
  const table = useTable();
  const players = picks.players ?? [];
  const title = `Skill Cards to ${picks.action === 'PickDiscardEvent' ? 'discard' : 'draw'}`;
  const decided = players.filter((pick) => pick.picked).length;
  const discards = players.flatMap((pick) => (pick.discards ?? []).map((card) => ({ player: pick.player, card })));
  return (
    <Frame
      name={`picks:${picks.action}`}
      label={
        <>
          {title} · <span data-motion={`decided:${decided}`}>{`${decided} of ${players.length} decided`}</span>
        </>
      }
      tone="rows picks"
      reveal={cardsReveal(table, 'picks', title, discards)}
    >
      <ul>
        {players.map((pick) => (
          <li key={pick.player} className={`pile-row ${pick.picked ? 'decided' : 'waited-for'}`}>
            <PlayerPortrait player={pick.player} />
            <span className="pick-player">
              {table.playerName(pick.player)}
              {(pick.discards ?? []).length > 0 && (
                <small data-motion="discards">{(pick.discards ?? []).map(skillCardLabel).join(', ')}</small>
              )}
            </span>
            <Picked pick={pick} />
          </li>
        ))}
      </ul>
    </Frame>
  );
}

function Picked({ pick }: { pick: PlayerPick }) {
  if (!pick.picked) {
    return (
      <span className="pick-state" data-motion="deciding">
        deciding…
      </span>
    );
  }
  if ((pick.discards ?? []).length > 0) {
    return <Tiles cards={skillTiles(pick.discards ?? [])} />;
  }
  const draws = pick.draws ?? [];
  if (draws.length === 0) {
    return (
      <span className="pick-state" data-motion="nothing">
        {pick.discards ? 'discards nothing' : 'draws nothing'}
      </span>
    );
  }
  return (
    <span className="pile-cards">
      {[...new Set(draws)].map((color) => (
        <CardBack key={color} color={color} count={draws.filter((drawn) => drawn === color).length} size="xs" />
      ))}
    </span>
  );
}

interface TurnCard {
  art: ArtRef | null;
  label: string;
  checked: boolean;
  ally?: boolean;
  encounter?: AllyEncounter;
}

// The turn's cards stacked left to right, and the one being resolved, which lies whole on top.
function turnStack(game: GameProjection, input: InputProjection | null): { cards: TurnCard[]; active: number } {
  const turn = game.turn;
  const drawn = turn?.crisisCards ?? [];
  const crisisCards = drawn.filter((card) => !onTheBoard(game, card));
  // a skill check about none of the turn's Crisis Cards lies beside them with its own card: its location, a Super Crisis
  // Card, a mission
  const check = game.skillCheck;
  const checkCard =
    check && !drawn.some((card) => card === check.type) && !onTheBoard(game, check.type)
      ? { art: skillCheckArt(check.type), label: constantLabel('SkillCheckType', check.type) }
      : null;
  // the ally a player drew and puts his token on, on top, in place of the one met; else the ally the current player met
  // at the end of his Movement step, until the step ends
  const placing = allyToPlaceOn(input, game.ionianNebula?.allies ?? []);
  const encounter = !placing && turn?.step === 'MOVEMENT' && turn.allyEncounter?.card ? turn.allyEncounter : null;
  const ally = placing ?? encounter?.card ?? null;
  const cards: TurnCard[] = [
    ...(ally
      ? [{ art: cardArt('AllyCard', ally), label: constantLabel('AllyCard', ally), checked: !!placing, ally: true, encounter: encounter ?? undefined }]
      : []),
    ...crisisCards.map((card) => ({ art: cardArt('CrisisCard', card), label: constantLabel('CrisisCard', card), checked: !placing && card === check?.type })),
    ...(checkCard ? [{ ...checkCard, checked: !placing }] : []),
  ];
  // the card being resolved: the ally being given a token, the skill check's, otherwise the turn's last, the one just drawn
  const checked = cards.findIndex((card) => card.checked);
  return { cards, active: checked >= 0 ? checked : cards.length - 1 };
}

// Whether the card of a turn's Crisis Card or skill check has flown to the board, while the check that sent it there may
// still be ending: one kept in play (the board's free space, or the distance pile), a passed distance mission.
function onTheBoard(game: GameProjection, type: string | null): boolean {
  if (type === null) {
    return false;
  }
  const mission = activeMissionReached(game);
  return (game.crisisCardsInPlay ?? []).some((kept) => kept === type) || (mission !== null && type === `${MISSION_CHECK}${mission}`);
}

/** The ally the turn panel shows as the card being resolved, which the choice about it then doesn't show again (InputPanel). */
export function activeAllyArt(game: GameProjection | null | undefined): ArtRef | null {
  if (!game || game.outcome) {
    return null;
  }
  const { cards, active } = turnStack(game, game.input);
  return cards[active]?.ally ? cards[active].art : null;
}

// The ally a player puts one of his trauma tokens on (PlaceTraumaOnAllyEvent), while he is asked: the one he just drew,
// which lies last among the allies in play, still without a token.
function allyToPlaceOn(input: InputProjection | null, allies: AllyProjection[]): AllyCard | null {
  const asked = (input?.kind === 'Decide' || input?.kind === 'WaitingFor') && input.action === 'PlaceTraumaOnAllyEvent';
  return asked ? (allies.filter((ally) => !ally.hasToken).at(-1)?.card ?? null) : null;
}

// The token the encounter revealed, flipping over on the icon of the result it picked, which is lit: the upper for a
// benevolent token, the lower for an antagonistic one; neither for a disaster, which lies between them (rule 8.3.6).
function EncounterMarks({ encounter }: { encounter: AllyEncounter }) {
  const art = encounter.token ? traumaArt(encounter.token) : null;
  const result = encounter.token === 'BENEVOLENT' ? 'upper' : encounter.token === 'ANTAGONISTIC' ? 'lower' : null;
  return (
    <>
      {result && <span className={`ally-result ${result}`} data-result={result} data-motion={`result:${result}`} aria-hidden="true" />}
      {art && <ArtImg art={art} className={`encounter-token ${result ?? 'between'}`} motion="" />}
    </>
  );
}

// the windows about a die roll (InterruptWindow's startsDieRoll and followsDieRoll, and the one before a reroll), whose
// cards lie in its frame
const ROLL_WINDOWS: string[] = ['BeforeDieRoll', 'BeforePilotedViperAttack', 'BeforeReroll', 'AfterDieRoll', 'AfterFtlControlRoll'];

// The roll, the cards that changed it, and the cards played into a window about it.
function DieRoll({ withWindow }: { withWindow: boolean }) {
  const table = useTable();
  const turn = table.game?.turn;
  const { changes, version } = useChanges();
  const roll = turn?.dieRoll;
  if (!roll) {
    return null;
  }
  const die = dieArt(roll.value);
  // what the roll is for, before it, while it tumbles and after it: what rolls it (its card on hover) or the attack
  const why = rollParts(roll, { ...table, artOf: partArt });
  return (
    <Frame
      name={`roll:${why?.map((part) => part.text).join('') ?? ''}`}
      label={
        why ? (
          <>
            Die roll · <Words parts={why} />
          </>
        ) : (
          'Die roll'
        )
      }
      tone="rows"
    >
      <div className="pile-row die-roll">
        {roll.value === null ? (
          <span className="muted" data-motion="not-rolled">
            not rolled yet
          </span>
        ) : (
          <>
            {/* a new roll tumbles once, keyed by the game message */}
            <span key={changes.rolled ? `rolled-${version}` : 'die'} className={changes.rolled ? 'die-tumble' : undefined} data-motion="">
              {die ? <ArtImg art={die} className="die-face" /> : <span className="die">{roll.value}</span>}
            </span>
            {/* nothing modifies a result "Longshot" chose or "Hotshot" set, whatever was played on the roll before */}
            {roll.modifier !== 0 && !roll.fixed && (
              <span className="modifier" data-motion={`modifier:${roll.modifier}`}>
                {signed(roll.modifier)}
              </span>
            )}
            <span className="arrow" data-motion="arrow">
              →
            </span>
            <span className="die result" data-motion={`result:${roll.result}`} title="the result">
              {roll.result}
            </span>
          </>
        )}
        {(roll.cards ?? []).length > 0 && (
          <RevealingTiles
            id="die-roll-cards"
            title="Cards that changed the roll"
            cards={(roll.cards ?? []).map((type) => ({ art: skillTypeArt(type), label: constantLabel('SkillCardType', type) }))}
          />
        )}
      </div>
      {withWindow && (
        <div className="pile-row window-row" data-motion={`window:${turn?.interruptWindow?.kind}`}>
          <small>Interrupt cards {windowLabel(turn?.interruptWindow?.kind)}</small>
          <WindowCards />
        </div>
      )}
    </Frame>
  );
}

function Steps({ step }: { step: string | null }) {
  const at = STEPS.findIndex((stepName) => stepName === step);
  const sections: RevealSection[] = [
    { title: '', cards: STEPS.map((stepName) => ({ art: null, label: constantLabel('GameStep', stepName), icon: <StepIcon step={stepName} /> })) },
  ];
  const handlers = useRevealHandlers('turn-steps', 'Steps of a turn', sections);
  return (
    <ol className="steps" {...handlers}>
      {STEPS.map((stepName, index) => (
        <li
          key={stepName}
          className={index < at ? 'done' : index === at ? 'now' : ''}
          data-motion={`step:${stepName}:${Math.sign(index - at)}`}
          aria-current={index === at ? 'step' : undefined}
        >
          <StepIcon step={stepName} />
          {/* only the step the turn is at shows its name, the others keep it for screen readers */}
          <span className="step-label">{constantLabel('GameStep', stepName)}</span>
        </li>
      ))}
    </ol>
  );
}

// The cards played into an interrupt window lie face down until it closes: the others count them. On hover all of
// them show by player, and in a sandbox their faces.
function WindowCards() {
  const table = useTable();
  const cards = table.game?.turn?.windowCards ?? [];
  const played = cards.map((card) => ({ player: card.playerNumber, card: card.card }));
  const reveal = cardsReveal(table, 'interrupt-window', `Interrupt cards ${windowLabel(table.game?.turn?.interruptWindow?.kind)}`, played, table.sandbox);
  const handlers = useRevealHandlers(reveal.id, reveal.title, reveal.sections);
  return (
    <span className="pile-cards" data-flight="window" {...handlers}>
      {cards.length === 0 ? (
        <span className="muted" data-motion="no-cards">
          no cards yet
        </span>
      ) : table.sandbox ? (
        <CardBack count={cards.length} size="xs" />
      ) : (
        <ByPlayer cards={played} />
      )}
    </span>
  );
}

interface PlayerCard {
  player: number | null;
  card: SkillCard | null;
}

// the cards in the order they came, a group per player in the order each first played
function groupByPlayer(cards: PlayerCard[]): { player: number | null; cards: (SkillCard | null)[] }[] {
  const groups: { player: number | null; cards: (SkillCard | null)[] }[] = [];
  cards.forEach(({ player, card }) => {
    const group = groups.find((candidate) => candidate.player === player);
    if (group) {
      group.cards.push(card);
    } else {
      groups.push({ player, cards: [card] });
    }
  });
  return groups;
}

// The cards of several players in one line, in the order they came: each player's portrait before his cards, more
// space between the players than between the cards, and no portrait before the cards nobody is known to have played (a
// skill check's Destiny cards). The line wraps between the players where it is out of room, never between a portrait
// and its cards. Their popover shows them all, by player.
function PlayerGroups({ groups }: { groups: { player: number | null; cards: ReactNode }[] }) {
  return (
    <span className="by-player">
      {groups.map((group) => (
        <span key={group.player ?? 'nobody'} className="player-cards">
          {group.player !== null && <PlayerPortrait player={group.player} />}
          {group.cards}
        </span>
      ))}
    </span>
  );
}

function ByPlayer({ cards }: { cards: PlayerCard[] }) {
  return <PlayerGroups groups={groupByPlayer(cards).map((group) => ({ player: group.player, cards: <Tiles cards={skillTiles(group.cards)} /> }))} />;
}

interface FrameReveal {
  id: string;
  title: string;
  sections: RevealSection[];
}

// a group's popover by player (sectionsByPlayer), each named as the table names him now
function revealByPlayer(table: TableContext, id: string, title: string, groups: { player: number | null; cards: RevealCard[]; hidden?: boolean }[], nobody = ''): FrameReveal {
  const sections = sectionsByPlayer(
    groups.map(({ player, ...group }) => ({ ...group, player: player === null ? null : { name: table.playerName(player), portrait: portraitOf(table, player) } })),
    nobody,
  );
  return { id, title, sections };
}

// played cards, which a sandbox may show where the table doesn't (hidden)
function cardsReveal(table: TableContext, id: string, title: string, cards: PlayerCard[], hidden = false, nobody = ''): FrameReveal {
  return revealByPlayer(table, id, title, groupByPlayer(cards).map((group) => ({ player: group.player, cards: revealSkillCards(group.cards), hidden })), nobody);
}

function SkillCheck() {
  const table = useTable();
  const check = table.game?.skillCheck;
  if (!check) {
    return null;
  }
  const matching = check.matchingPile ?? [];
  const nonMatching = check.nonMatchingPile ?? [];
  const abilities = check.resolvedAbilities ?? [];
  const playedBefore = check.playedBefore ?? [];
  const stage = checkStage(table.game?.input, check);
  // once the cards are divided, the piles name who put a card in face up
  const divided = matching.length > 0 || nonMatching.length > 0;
  const [matchingBy, nonMatchingBy] = pilesByPlayer([matching, nonMatching], check.shownCards ?? []);
  return (
    <div className="block skill-check" role="group" aria-label="skill check">
      <h3 className="check-title">Skill check</h3>
      {check.targetPlayer !== null && (
        <p className="check-target" data-motion={`target:${check.targetPlayer}`}>
          Targets <PlayerPortrait player={check.targetPlayer} />
          <strong>{table.playerName(check.targetPlayer)}</strong>
        </p>
      )}
      <CheckChips check={check} />
      <StrengthTrack check={check} />
      {/* the cards in the order they come into the check, each group in a frame named on its edge */}
      <div className="check-piles" data-flight="check">
        {/* while the cards are played before the check, only their frame shows, lit; then the frames they go into */}
        {(playedBefore.length > 0 || stage === 'before') && (
          <Frame
            name="before"
            label="Played before"
            awaited={stage === 'before'}
            reveal={revealByPlayer(
              table,
              'check-before',
              SKILL_CHECK_POPOVERS.before,
              playedBefore.map((played) => ({ player: played.player, ...handReveal(played.cards, check.playedBeforeRevealed, table.sandbox) })),
            )}
          >
            {playedBefore.length === 0 ? (
              <NoneYet />
            ) : (
              <PlayerGroups groups={playedBefore.map((played) => ({ player: played.player, cards: <Cards hand={played.cards} faceUp={check.playedBeforeRevealed} /> }))} />
            )}
          </Frame>
        )}
        {/* "Investigative Committee": the cards go in face up, and only the Destiny cards face down; once divided, the
            piles show them by player */}
        {stage !== 'before' && !divided && ((check.shownCards ?? []).length > 0 || (stage === 'into' && check.investigated)) && (
          <Frame
            name="face-up"
            label="Face up"
            awaited={stage === 'into'}
            reveal={revealByPlayer(
              table,
              'check-face-up',
              SKILL_CHECK_POPOVERS.faceUp,
              (check.shownCards ?? []).map((shown) => ({ player: shown.player, cards: revealSkillCards(shown.cards ?? []) })),
            )}
          >
            {(check.shownCards ?? []).length === 0 ? (
              <NoneYet />
            ) : (
              <PlayerGroups groups={(check.shownCards ?? []).map((shown) => ({ player: shown.player, cards: <Tiles cards={skillTiles(shown.cards ?? [])} /> }))} />
            )}
          </Frame>
        )}
        {/* the shuffle divides the face-down cards into the piles and leaves none (a strength before it counts the
            face-up cards, while the Destiny cards still lie face down) */}
        {stage !== 'before' && (check.strength === null || (check.cards?.count ?? 0) > 0) && (
          <FaceDownFrame hand={check.cards} awaited={stage === 'into' && !check.investigated} />
        )}
        {matching.length > 0 && (
          <Frame name="matching" label="Matching" tone="matching" reveal={pileReveal(table, 'check-matching', SKILL_CHECK_POPOVERS.matching, matchingBy)}>
            <PileCards groups={matchingBy} />
          </Frame>
        )}
        {nonMatching.length > 0 && (
          <Frame name="not-matching" label="Not matching" tone="not-matching" reveal={pileReveal(table, 'check-not-matching', SKILL_CHECK_POPOVERS.notMatching, nonMatchingBy)}>
            <PileCards groups={nonMatchingBy} />
          </Frame>
        )}
        {abilities.length > 0 && (
          <Frame
            name="abilities"
            label="Abilities resolved"
            tone="abilities"
            reveal={{ id: 'check-abilities', title: 'Abilities resolved', sections: [{ title: '', cards: abilityTiles(abilities) }] }}
          >
            <Tiles cards={abilityTiles(abilities)} />
          </Frame>
        )}
      </div>
    </div>
  );
}

// The chips of a check: the colors whose cards count positive, as the card prints them, and what changed how a color
// counts (a color that counts 0 shows only that), all in the order of SkillCardColor as the decks lie (yellow, green,
// purple, red, blue, brown), a color's own chip before what changed it; then what counts for every color, in the
// colors of the Destiny deck; then the rest, in gray, and the emergency last.
interface Chip {
  text: string;
  title?: string;
  color?: string;
  kind?: string;
}

// the deck an effect is about, which its chip takes the color of
const EFFECT_CHIPS: Record<string, { color?: string; kind: string }> = {
  ENGINEERING_COUNTS_POSITIVE: { color: 'ENGINEERING', kind: 'changed' },
  TREACHERY_COUNTS_POSITIVE: { color: 'TREACHERY', kind: 'changed' },
  ENGINEERING_DOUBLED: { color: 'ENGINEERING', kind: 'changed' },
  ONE_STRENGTH_COUNTS_POSITIVE: { kind: 'destiny' },
  ZERO_STRENGTH_ADDS_ONE: { kind: 'destiny' },
  RECKLESS: { kind: 'gray' },
  NO_SKILL_CHECK_ABILITIES: { kind: 'gray' },
};

function CheckChips({ check }: { check: SkillCheckProjection }) {
  const colors = check.colors ?? [];
  const zeroed = check.zeroStrengthColor;
  const zeroedChip = zeroed ? { text: `${constantLabel('SkillCardColor', zeroed)} counts 0`, color: zeroed, kind: 'zeroed' } : null;
  const effects: Chip[] = (check.effects ?? []).map((effect) => ({ text: constantLabel('SkillCheckEffect', effect), ...(EFFECT_CHIPS[effect] ?? { kind: 'gray' }) }));
  const order = enumValues('SkillCardColor');
  const rank = (color: string) => (order.includes(color) ? order.indexOf(color) : order.length);
  const colorChips: Chip[] = [
    ...colors.map((color) => {
      if (zeroedChip && color === zeroed) {
        return zeroedChip;
      }
      const name = constantLabel('SkillCardColor', color);
      return { text: name, title: `${name} cards count positive`, color };
    }),
    ...(check.politicsCountPositive ? [{ text: 'Politics counts positive', color: 'POLITICS', kind: 'changed' }] : []),
    ...(zeroedChip && !colors.some((color) => color === zeroed) ? [zeroedChip] : []),
    ...effects.filter((chip) => chip.color),
  ];
  const chips: Chip[] = [
    ...colorChips.sort((a, b) => rank(a.color ?? '') - rank(b.color ?? '')),
    ...effects.filter((chip) => chip.kind === 'destiny'),
    ...effects.filter((chip) => !chip.color && chip.kind !== 'destiny'),
    ...(check.emergencyDeclared ? [{ text: 'Emergency declared', kind: 'gray' }] : []),
  ];
  if (chips.length === 0) {
    return null;
  }
  return (
    <p className="check-chips" aria-label="What counts">
      {chips.map((chip) => (
        <span
          key={chip.text}
          data-motion={`chip:${chip.text}`}
          className={`check-chip ${chip.kind ?? ''}`.trim()}
          title={chip.title ?? chip.text}
          style={chip.color ? ({ '--chip': `var(--${chip.color.toLowerCase()})` } as CSSProperties) : undefined}
        >
          <span className="chip-text">{chip.text}</span>
        </span>
      ))}
    </p>
  );
}

const STANDINGS: Record<string, { tone: string; word: string }> = {
  PASS: { tone: 'pass', word: 'passes' },
  PARTIAL_PASS: { tone: 'partial', word: 'partially passes' },
  FAIL: { tone: 'fail', word: 'fails' },
};

// The strength on a track from 0, or below where it went, past the difficulty, and the strength beside it in the color
// of the result the engine says it gets (standing): red, yellow from the partial pass, green from the difficulty. The
// partial pass and the difficulty are marked over the track; under it the engine's other marks: Iron Will's no fail and
// A Second Chance's miracle, and in a row of its own the 0 where Iron Will costs 1 morale. The result, and a pass
// replaced or a fail prevented, show only in the colors and to screen readers.
function StrengthTrack({ check }: { check: SkillCheckProjection }) {
  const { difficulty } = check;
  const strength = check.strength ?? null;
  const partialPass = check.partialPass ?? null;
  const noFail = check.failPreventedFrom ?? null;
  const moraleLoss = check.moraleLostAtOrBelow ?? null;
  const miracle = check.miracleFrom ?? null;
  const standing = check.standing ?? check.result ?? null;
  const low = Math.min(0, strength ?? 0, difficulty, noFail ?? 0, moraleLoss ?? 0);
  // room past the difficulty and the miracle for their labels, and the strength's end when it is beyond
  const high = Math.max(difficulty + Math.max(2, Math.ceil(difficulty * 0.2)), (strength ?? 0) + 1, miracle === null ? 0 : miracle + 2);
  const span = high - low;
  const length = (amount: number) => `${(amount * 100) / span}%`;
  const at = (value: number) => length(value - low);
  const known = standing ? STANDINGS[standing] : undefined;
  const word = known?.word ?? (standing ? constantLabel('SkillCheckResult', standing).toLowerCase() : '');
  // the rows under the track: Iron Will's no fail in the first and its morale in the second, which A Second Chance's
  // miracle shares, ending at its tick at the other end; the miracle alone is in the first
  const moraleRow = noFail !== null ? 2 : 1;
  const miracleRow = noFail !== null || moraleLoss !== null ? moraleRow : 1;
  const below = Math.max(noFail !== null ? 1 : 0, moraleLoss !== null ? moraleRow : 0, miracle !== null ? miracleRow : 0);
  const notes = [check.passResultReplaced ? 'Its pass is replaced' : '', check.failResultPrevented ? 'Its fail is prevented' : ''].filter((note) => note);
  const result = strength === null ? 'not counted yet' : `${strength}${word ? `, ${word}${check.totalStrength === null ? ' so far' : ''}` : ''}`;
  const marks = [
    `difficulty ${difficulty}`,
    partialPass !== null ? `partial pass ${partialPass}` : '',
    noFail !== null ? `no fail from ${noFail}` : '',
    moraleLoss !== null ? `1 morale lost at ${moraleLoss} or less` : '',
    miracle !== null ? `a miracle from ${miracle}` : '',
  ].filter((mark) => mark);
  return (
    <div className={`check-strength ${known?.tone ?? 'unknown'}`}>
      <div
        className="track"
        role="meter"
        aria-label="Strength"
        aria-valuemin={low}
        aria-valuemax={high}
        aria-valuenow={strength ?? low}
        aria-valuetext={`${[result, ...notes.map((note) => note.toLowerCase())].join(', ')}; ${marks.join(', ')}`}
        style={{ '--units': span, '--below': below } as CSSProperties}
      >
        <span className="zone fail" style={{ left: 0, width: at(partialPass ?? difficulty) }} />
        {partialPass !== null && <span className="zone partial" style={{ left: at(partialPass), width: length(difficulty - partialPass) }} />}
        <span className="zone pass" style={{ left: at(difficulty), right: 0 }} />
        {strength !== null && <span className="fill" style={{ left: at(Math.min(0, strength)), width: length(Math.abs(strength)) }} />}
        {low < 0 && (
          <span className="mark zero" data-motion="mark:zero" style={{ left: at(0) }}>
            <span className="mark-label">0</span>
          </span>
        )}
        {partialPass !== null && (
          <span className="mark partial" data-motion={`mark:partial:${partialPass}`} style={{ left: at(partialPass) }}>
            <span className="mark-label">
              partial <b>{partialPass}</b>
            </span>
          </span>
        )}
        <span className="mark pass" data-motion={`mark:pass:${difficulty}`} style={{ left: at(difficulty) }}>
          <span className="mark-label">
            pass <b>{difficulty}</b>
          </span>
        </span>
        {noFail !== null && (
          <span className="mark no-fail below-1" data-motion={`mark:no-fail:${noFail}`} style={{ left: at(noFail) }} title={`No fail from ${noFail}`}>
            <span className="mark-label">no fail</span>
          </span>
        )}
        {miracle !== null && (
          <span className={`mark miracle below-${miracleRow}`} data-motion={`mark:miracle:${miracle}`} style={{ left: at(miracle) }} title={`A miracle from ${miracle}`}>
            <span className="mark-label">miracle</span>
          </span>
        )}
        {moraleLoss !== null && (
          <span className={`mark morale below-${moraleRow}`} data-motion={`mark:morale:${moraleLoss}`} style={{ left: at(moraleLoss) }} title={`1 morale lost at ${moraleLoss} or less`}>
            <span className="mark-label">−1 morale</span>
          </span>
        )}
      </div>
      <strong className="strength-figure" data-motion={`strength:${strength}`} aria-hidden="true">
        {strength ?? '?'}
      </strong>
    </div>
  );
}

function characterOf(table: TableContext, player: number): string | null {
  return (table.game?.players ?? []).find((candidate) => candidate.number === player)?.character ?? null;
}

function portraitOf(table: TableContext, player: number): ArtRef | null {
  const character = characterOf(table, player);
  return character ? characterArt(character) : null;
}

// a player's portrait in a circle, his initial before he has a character; the input's heading leads with it too
export function PlayerPortrait({ player, title }: { player: number; title?: string }) {
  const table = useTable();
  const character = characterOf(table, player);
  const portrait = portraitOf(table, player);
  const name = table.playerName(player);
  return (
    <span className="pile-player" data-motion={`player:${player}:${character}`} title={title}>
      {portrait ? <ArtImg art={portrait} preview={false} /> : <span className="initial">{name.slice(0, 1)}</span>}
    </span>
  );
}

// The stage of the check the game waits for cards in: the asked player's decision, or what the others know of it (the
// cards before the check are secret, asked by MakeSkillCheckEvent, which also offers "Change of Plans" once decided). A
// check the table still plays to where it waits begins as one without a card does.
function checkStage(input: InputProjection | null | undefined, check: SkillCheckProjection): 'before' | 'into' | null {
  const action = input?.kind === 'Decide' || input?.kind === 'WaitingFor' ? input.action : null;
  const begins = !input && check.strength === null && !check.cards?.count && !check.shownCards?.length && !check.playedBefore?.length;
  if (begins || action === 'PlayCardsBeforeSkillCheckEvent' || (input?.kind === 'Waiting' && input.topic?.event === 'MakeSkillCheckEvent' && check.result === null)) {
    return 'before';
  }
  return action === 'PlayCardsIntoSkillCheckEvent' ? 'into' : null;
}

function NoneYet() {
  return (
    <span className="muted" data-motion="none-yet">
      none yet
    </span>
  );
}

// A fieldset's legend sits on its frame, above the cards, and names the group for screen readers; awaited, it is lit
// while the game waits for cards to go into it. Hovering it shows its whole group in the popover (reveal).
function Frame({ name, label, tone = '', awaited = false, reveal, children }: {
  name: string;
  label: ReactNode;
  tone?: string;
  awaited?: boolean;
  reveal?: FrameReveal;
  children: ReactNode;
}) {
  const handlers = useRevealHandlers(reveal?.id ?? `frame-${name}`, reveal?.title ?? '', reveal?.sections ?? []);
  return (
    <fieldset className={`check-pile ${tone} ${awaited ? 'awaited' : ''}`.trim()} data-motion={`frame:${name}`} aria-current={awaited || undefined} {...handlers}>
      <legend>{label}</legend>
      {children}
    </fieldset>
  );
}

// Cards face up for who may see them in a live game, otherwise their backs. Cards revealed to everyone (faceUp) lie
// face up in a sandbox too.
function Cards({ hand, faceUp = false }: { hand: SkillHand | null; faceUp?: boolean }) {
  const table = useTable();
  if (!hand || hand.count === 0) {
    return <NoneYet />;
  }
  if (hand.cards && (faceUp || !table.sandbox)) {
    return <Tiles cards={skillTiles(hand.cards)} />;
  }
  // a face down card doesn't show its color
  return (
    <span className="hidden-cards">
      <SkillCardBack count={hand.count} size="xs" />
    </span>
  );
}

// a player's cards in the popover as the table shows them (Cards), and in a sandbox the faces of the ones it shows face
// down
function handReveal(hand: SkillHand | null, faceUp: boolean, sandbox: boolean): { cards: RevealCard[]; hidden?: boolean } {
  if (!hand || hand.count === 0) {
    return { cards: [] };
  }
  if (hand.cards && (faceUp || !sandbox)) {
    return { cards: revealSkillCards(hand.cards) };
  }
  return hand.cards && sandbox ? { cards: revealSkillCards(hand.cards), hidden: true } : { cards: revealSkillBacks(hand.count) };
}

// The face-down cards by who put them in, as the face-up ones show: each player's portrait before the backs of his
// cards, after the ones nobody played (the Destiny cards), and only the backs where nobody is known. The frame's
// popover names the players, so their portraits have no tooltip that would lie over it. The popover shows
// the backs by player, large, and a sandbox the faces, whose owners the table doesn't know.
function FaceDownFrame({ hand, awaited }: { hand: SkillHand | null; awaited: boolean }) {
  const table = useTable();
  const groups = useFaceDownBy(hand?.count ?? 0);
  const title = SKILL_CHECK_POPOVERS.faceDown;
  const shown = !!hand?.cards && !table.sandbox;
  const byPlayer = !!hand && hand.count > 0 && !shown && groups.some((group) => group.player !== null);
  const faces = revealSkillCards(hand?.cards ?? []);
  const sections = shown
    ? [{ title: '', cards: faces }]
    : [
        ...(byPlayer ? revealByPlayer(table, '', '', groups.map((group) => ({ player: group.player, cards: revealSkillBacks(group.count) })), SKILL_CHECK_POPOVERS.destiny).sections : []),
        { title: 'Cards', cards: faces, hidden: true },
      ];
  return (
    <Frame name="face-down" label="Face down" awaited={awaited} reveal={{ id: 'check-face-down', title, sections }}>
      {!byPlayer ? (
        <Cards hand={hand} />
      ) : (
        <PlayerGroups groups={groups.map((group) => ({ player: group.player, cards: <SkillCardBack count={group.count} size="xs" /> }))} />
      )}
    </Frame>
  );
}

// Who put how many of the face-down cards in, as the log tells the check the table shows, as far as it has played it.
function useFaceDownBy(count: number): CheckCount[] {
  const story = usePlayback((state) => state.story);
  const hidden = usePlayback((state) => state.hidden);
  const check = useMemo(() => {
    let last: CheckStory | null = null;
    for (const line of storyLines(story)) {
      if (line.check && !hidden.has(line.key)) {
        last = line.check;
      }
    }
    return last;
  }, [story, hidden]);
  return useMemo(() => faceDownBy(check?.faceDown ?? [], count), [check, count]);
}

// A pile's cards, the ones put in face up by player after the ones nobody is known to have played (the Destiny cards);
// when nobody is known, only the cards.
function PileCards({ groups }: { groups: PlayedCards<SkillCard>[] }) {
  if (groups.every((group) => group.player === null)) {
    return <Tiles cards={skillTiles(groups.flatMap((group) => group.cards))} />;
  }
  return <ByPlayer cards={groups.flatMap((group) => group.cards.map((card) => ({ player: group.player, card })))} />;
}

// the cards nobody is known to have put in face up went in face down: the Destiny cards and the players'
function pileReveal(table: TableContext, id: string, title: string, groups: PlayedCards<SkillCard>[]): FrameReveal {
  return revealByPlayer(table, id, title, groups.map((group) => ({ player: group.player, cards: revealSkillCards(group.cards) })), SKILL_CHECK_POPOVERS.putInFaceDown);
}

// cards face up in a frame, whose popover shows them all, so a card has no preview of its own
function Tiles({ cards }: { cards: RevealCard[] }) {
  return (
    <span className="pile-cards">
      {cards.map((card, index) => (
        <CardTile key={index} art={card.art} label={card.label} size="xs" preview={false} />
      ))}
    </span>
  );
}

function skillTiles(cards: (SkillCard | null)[]): RevealCard[] {
  return cards.map((card) => ({ art: skillCardArt(card), label: skillCardLabel(card) }));
}

function abilityTiles(types: string[]): RevealCard[] {
  return types.map((type) => ({ art: skillTypeArt(type), label: constantLabel('SkillCardType', type) }));
}

// the reference's book, lit while the reference is open, like the gear beside it
function ReferenceButton() {
  const open = useReference((state) => state.open);
  return (
    <TipButton
      name="Reference"
      hotkey="R"
      className={`tab-button reference-open cf${open ? ' open' : ''}`}
      aria-label="Reference"
      aria-expanded={open}
      onClick={() => useReference.getState().show()}
    >
      <BookIcon />
    </TipButton>
  );
}

// an open book, its two pages in the button's color
function BookIcon() {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinejoin="round" aria-hidden="true">
      <path d="M12 6.5C10 4.8 6.6 4.2 2.5 4.5v14c4.1-.3 7.5.3 9.5 2 2-1.7 5.4-2.3 9.5-2v-14c-4.1-.3-7.5.3-9.5 2z" />
      <path d="M12 6.5v14" />
    </svg>
  );
}
