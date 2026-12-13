import { deckBackArt, skillBackArt } from '../../art/images';
import { SvgArt } from '../../art/Art';
import { SvgGlyph } from '../../art/Glyph';
import type { GameProjection } from '../../wire/types';
import { useCrossroads, useCrossroadsShown } from '../crossroads/crossroadsStore';
import { needsMainBoard } from '../crossroads/crossroadsView';
import { useTable } from '../tableContext';
import { deckRows, useDecks } from './decks';
import { BOARD_BUTTONS, BOARD_WIDTH, SLOTS, type Box } from './layout';
import { cutBox } from './shapes';

/**
 * The buttons over the board's top left corner, at the board's scale, whichever board its column shows: the decks
 * button, and under the Ionian Nebula the Crossroads switch right of it (frontend-table.md, "The Crossroads"). They
 * stay where they are as the column switches, so a card still flies out of the decks button and the keys stay on the
 * switch.
 */
export function BoardButtons() {
  const { game } = useTable();
  const crossroads = useCrossroadsShown();
  if (!game) {
    return null;
  }
  return (
    <svg
      className="board-buttons"
      viewBox={`0 0 ${BOARD_BUTTONS.width} ${BOARD_BUTTONS.height}`}
      style={{ width: `${(100 * BOARD_BUTTONS.width) / BOARD_WIDTH}%` }}
    >
      <DecksButton game={game} />
      <CrossroadsSwitch game={game} shown={crossroads} />
    </svg>
  );
}

// cut on every corner, like the table's gear
const BUTTON_CUT = 13;
// the backs of three decks fanned out about a point under the button, each turned this far from the next: the outer
// ones' corners stay inside the button's cut outline
const DECK_BACK: [number, number] = [50, 72];
const DECK_FAN = 15;
const DECK_FAN_BACKS = [skillBackArt(), deckBackArt('LOYALTY'), deckBackArt('DESTINATION')];

/**
 * The decks button at the top of the objective's column, which opens the decks dialog: the decks lie only there. It
 * stands in for each deck of the dialog as a card's place, so a card drawn flies out of it and a discarded one into it.
 * It shows the backs of the Skill, Loyalty and Destination Cards.
 */
function DecksButton({ game }: { game: GameProjection }) {
  const slot = SLOTS.decks;
  const open = useDecks((state) => state.open);
  const toggle = () => useDecks.getState().toggle();
  return (
    <g
      className={open ? 'decks-button open' : 'decks-button'}
      role="button"
      tabIndex={0}
      aria-label="Decks"
      aria-haspopup="dialog"
      aria-expanded={open}
      onClick={toggle}
      onKeyDown={(event) => {
        if (event.key === 'Enter' || event.key === ' ') {
          event.preventDefault();
          toggle();
        }
      }}
    >
      <title>Decks</title>
      <polygon points={cutBox(slot.x, slot.y, slot.width, slot.height, BUTTON_CUT)} />
      <DeckFan slot={slot} />
      {deckRows(game)
        .flat()
        .map((deck) => (
          <rect key={deck.deck} className="flight-stand-in" data-flight={`draw-${deck.deck}`} x={slot.x} y={slot.y} width={slot.width} height={slot.height} />
        ))}
    </g>
  );
}

function DeckFan({ slot }: { slot: Box }) {
  const [width, height] = DECK_BACK;
  const top = slot.y + 12;
  const pivot = { x: slot.x + slot.width / 2, y: top + height + 40 };
  // the middle one last, on top
  const order = [0, 2, 1];
  return (
    <g className="deck-fan" aria-hidden="true">
      {order.map((index) => {
        const art = DECK_FAN_BACKS[index];
        return art ? (
          <image
            key={art.key}
            href={art.url}
            x={pivot.x - width / 2}
            y={top}
            width={width}
            height={height}
            preserveAspectRatio="none"
            transform={`rotate(${(index - 1) * DECK_FAN} ${pivot.x} ${pivot.y})`}
            data-art={art.key}
          />
        ) : null;
      })}
    </g>
  );
}

const CROSSROADS_BACK: [number, number] = [40, 62];
const FLIP_GLYPH = 34;

/**
 * Switches the board's column between the board and the Crossroads board, from the phase's start to the game's end:
 * pressed while the Crossroads board shows, and lit while an answer of the viewer's waits on the one that doesn't (an
 * answer in the phase, or one the main board takes: "Scanned"'s raiders, ...).
 */
function CrossroadsSwitch({ game, shown }: { game: GameProjection; shown: boolean }) {
  const crossroads = game.ionianNebula?.crossroads;
  if (!crossroads?.step) {
    return null;
  }
  const slot = SLOTS.crossroads;
  const asked = crossroads.step !== 'OVER' && (game.input?.kind === 'Decide' || game.input?.kind === 'Choose');
  const mainBoard = needsMainBoard(game.input);
  const lit = shown ? mainBoard : asked && !mainBoard;
  const back = deckBackArt('CROSSROADS');
  const toggle = () => useCrossroads.getState().toggle();
  const [width, height] = CROSSROADS_BACK;
  return (
    <g
      className={['crossroads-switch', shown ? 'on' : '', lit ? 'lit' : ''].filter(Boolean).join(' ')}
      role="button"
      tabIndex={0}
      aria-label="Crossroads"
      aria-pressed={shown}
      onClick={toggle}
      onKeyDown={(event) => {
        if (event.key === 'Enter' || event.key === ' ') {
          event.preventDefault();
          toggle();
        }
      }}
    >
      <title>{shown ? 'Back to the board' : 'Show the Crossroads board'}</title>
      <polygon points={cutBox(slot.x, slot.y, slot.width, slot.height, BUTTON_CUT)} />
      {back && <SvgArt art={back} x={slot.x + 20} y={slot.y + 10} width={width} height={height} className="card" preview={false} />}
      <SvgGlyph name="FLIP" x={slot.x + 82} y={slot.y + 10 + (height - FLIP_GLYPH) / 2} size={FLIP_GLYPH} />
      <text x={slot.x + slot.width / 2} y={slot.y + slot.height - 10} textAnchor="middle">
        Crossroads
      </text>
    </g>
  );
}
