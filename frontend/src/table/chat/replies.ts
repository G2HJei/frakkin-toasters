// What a player can answer to the bots' lines, and what he can ask them now (agents/bots.md, "Talk").
import { answeredIntoCheck } from '../../input/SkipCheckCards';
import type { ChatLine, GameProjection, LogEntry, PlayerProjection } from '../../wire/types';
import { cardAskedBy, holds, isAfter, lineText, said, speaks, startOf, takesCards, type TalkLine } from './lines';
import type { TableContext } from '../tableContext';

export type Question = 'ADD' | 'SAVE' | 'PLAY' | 'SUSPECT';

interface Answers {
  lines: TalkLine[];
  // whether one of his lines after it settles it, so nothing is left to answer
  settledBy(text: string): boolean;
}

/**
 * The answers under the bots' lines, by the line's id: while the moment for them lasts and he hasn't given one. An
 * accusation may be answered in a later turn too, as the others go on counting it. The same answer to several lines
 * stands under the last of them.
 */
export function repliesTo(game: GameProjection, me: PlayerProjection, log: LogEntry[], messages: ChatLine[]): Map<number, TalkLine[]> {
  const start = startOf(log);
  const lines = messages.filter((line) => said(line) && isAfter(line, 0));
  const own = lines.filter((line) => line.playerNumber === me.number);
  const thisTurn = (line: ChatLine) => isAfter(line, start.turn);
  const check = game.skillCheck;
  const checkOn = check ? takesCards(check) && !answeredIntoCheck(log).has(me.number) : game.turn?.step === 'CRISIS' && start.checkComes;
  const ownAction = game.turn?.currentPlayer === me.number && game.turn.actingPlayer === me.number && (game.turn.step === 'MOVEMENT' || game.turn.step === 'ACTION');
  const orders = new Set((game.players ?? []).flatMap(({ character }) => (character ? [lineText({ template: 'GIVE_ORDER', character })] : [])));

  const answersTo = (line: ChatLine, speaker: string): Answers | null => {
    const text = line.text ?? '';
    if (text.startsWith(lineText({ template: 'ORDER' }))) {
      const refusal: TalkLine = { template: 'WONT_GIVE_ORDER' };
      const decided = own.some((mine) => thisTurn(mine) && (orders.has(mine.text ?? '') || mine.text === lineText(refusal)));
      return ownAction && thisTurn(line) && holds(me, 'EXECUTIVE_ORDER') && !decided
        ? { lines: [{ template: 'GIVE_ORDER', character: speaker }, refusal], settledBy: () => false }
        : null;
    }
    const card = cardAskedBy(text);
    if (card) {
      const onRoll = text === lineText({ template: 'ROLL' });
      const open = onRoll ? thisTurn(line) && (game.turn?.step === 'MOVEMENT' || game.turn?.step === 'ACTION') : checkOn && !check?.playedBeforeRevealed && isAfter(line, start.talk);
      const offer: TalkLine = { template: 'OFFER', card };
      const offered = lines.some((later) => later.id > line.id && later.text === lineText(offer));
      return open && holds(me, card) && !offered ? { lines: [offer], settledBy: () => false } : null;
    }
    if (me.character && (text === lineText({ template: 'CYLON', character: me.character }) || text === lineText({ template: 'SUSPECT', character: me.character }))) {
      const answers: TalkLine[] = [{ template: 'DENIAL' }, { template: 'CYLON', character: speaker }];
      return { lines: answers, settledBy: (mine) => answers.some((answer) => lineText(answer) === mine) };
    }
    if (text === lineText({ template: 'SAVE_CANT_PASS' }) || text === lineText({ template: 'SAVE_COSTS_LITTLE' })) {
      const answer: TalkLine = { template: 'CAN_PASS' };
      return checkOn && isAfter(line, start.talk) ? { lines: [answer], settledBy: (mine) => mine === lineText(answer) } : null;
    }
    return null;
  };

  const replies = new Map<number, TalkLine[]>();
  const given = new Set<string>();
  for (const line of lines.filter((one) => one.bot && one.playerNumber !== me.number).reverse()) {
    const speaker = (game.players ?? []).find((player) => player.number === line.playerNumber);
    const answers = speaker && speaks(speaker) ? answersTo(line, speaker.character as string) : null;
    if (!answers || own.some((mine) => mine.id > line.id && answers.settledBy(mine.text ?? ''))) {
      continue;
    }
    const left = answers.lines.filter((answer) => !given.has(lineText(answer)));
    if (left.length > 0) {
      replies.set(line.id, left);
      left.forEach((answer) => given.add(lineText(answer)));
    }
  }
  return replies;
}

/** The bots who answer a question: a revealed Cylon, an eliminated player and a Cylon Leader's bot say nothing. */
export function botsToAsk(game: GameProjection, me: PlayerProjection, seatState: TableContext['seatState']): PlayerProjection[] {
  return (game.players ?? []).filter((player) => player.number !== me.number && seatState(player.number) === 'bot' && speaks(player));
}

/** Those about a skill check only while one can still be helped. */
export function questionsNow(game: GameProjection): Question[] {
  const check = game.skillCheck;
  if (!check || !takesCards(check)) {
    return ['SUSPECT'];
  }
  return check.playedBeforeRevealed ? ['ADD', 'SAVE', 'SUSPECT'] : ['ADD', 'SAVE', 'PLAY', 'SUSPECT'];
}
