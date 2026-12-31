import { describe, expect, it } from 'vitest';
import type { GameProjection, PlayerProjection, SkillCard } from '../../wire/types';
import { lineText, TALK, type LineKind, type Moment } from './lines';
import { completionOf, linesNow, type Typing } from './typeAhead';

const card = (type: string, value: number) => ({ type, value }) as SkillCard;
const holding = (...types: string[]) => ({ count: types.length, cards: types.map((type) => card(type, 2)) });

const CHECK = { result: null, strength: null, colors: ['LEADERSHIP'], playedBeforeRevealed: false };
const BEFORE: LineKind[] = ['SOLO', 'SAVE', 'PLEDGE', 'OFFER'];

function typing(fits: LineKind[], { me = {}, moment = {}, ...changes }: { me?: object; moment?: Partial<Moment>; skillCheck?: object | null; turn?: object; bots?: string[]; picked?: SkillCard[] } = {}): Typing {
  const { bots = ['LAURA_ROSLIN'], picked = [], ...shown } = changes;
  const player = { number: 1, character: 'SAUL_TIGH', skillCards: holding('JURY_RIGGED', 'EXECUTIVE_ORDER'), ...me } as unknown as PlayerProjection;
  const game = {
    turn: { step: 'ACTION', actingPlayer: 2, currentPlayer: 2 },
    skillCheck: null,
    players: [player, { number: 2, character: 'LAURA_ROSLIN' }, { number: 3, character: 'KARA_STARBUCK_THRACE' }, { number: 4, character: 'TORY_FOSTER', revealedCylon: true }],
    galactica: { locations: [{ location: 'COMMAND' }, { location: 'ARMORY' }] },
    ...shown,
  } as unknown as GameProjection;
  return { game, me: player, moment: { fits, playable: [], asked: null, seen: null, ...moment }, bots, picked };
}

const check = (changes: Parameters<typeof typing>[1] = {}) => typing(BEFORE, { skillCheck: CHECK, ...changes, moment: { playable: TALK.soloCards, ...changes.moment } });
const others = typing(['ORDER']);
const own = typing(['ROLL', 'ORDER'], { turn: { step: 'ACTION', actingPlayer: 1, currentPlayer: 1 } });

describe('completionOf', () => {
  it.each([
    ['hi 1', "I'll add 1 high"],
    ['1 hi', "I'll add 1 high"],
    ['1h2m', "I'll add 1 high, 2 mid"],
    ['hi 1 mid 2', "I'll add 1 high, 2 mid"],
    ["I'll play 1 high", "I'll add 1 high"],
    ['low', "I'll add 1 low"],
    ['2 medium and 1 low', "I'll add 2 mid, 1 low"],
    // the next kind, until he names another
    ['1 hi 2', "I'll add 1 high, 2 mid"],
    ['add 1', "I'll add 1 high"],
  ])('counts the cards in "%s"', (draft, line) => {
    expect(completionOf(draft, check())).toBe(line);
  });

  it.each(['hi', 'hi all', '1', 'hi 1 hi 2', 'hi 0', 'hi 11', '1 2 hi', 'hi 1 sec', 'can you add 1 high?', "I'll add 1 high"])('counts none in "%s"', (draft) => {
    expect(completionOf(draft, typing(['PLEDGE'], { skillCheck: CHECK, bots: [] }))).toBeNull();
  });

  it('names the cards he plays once he is asked for them', () => {
    expect(completionOf('hi 1', typing(['PLAYING', 'SOLO', 'SAVE'], { skillCheck: CHECK }))).toBe("I'm playing 1 high");
  });

  it('starts from the cards he picked', () => {
    const picked = [card('EXECUTIVE_ORDER', 5), card('EXECUTIVE_ORDER', 1), card('JURY_RIGGED', 2)];

    expect(completionOf("i'll add", check({ picked }))).toBe("I'll add 1 high, 1 low");
  });

  it.each([
    ['solo', 'I can solo pass this'],
    ['solo jury', 'I can solo pass this if somebody plays Jury Rigged'],
    ['save', "Let's save our cards: we can't pass this"],
    ['save little', "Let's save our cards: failing this costs little"],
    ['we can', 'We can pass this'],
    ['pass', 'We can pass this'],
    ['jury', "I'll play Jury Rigged"],
    // he holds none, so he asks for it
    ['guts', 'Can somebody play Guts and Initiative?'],
    ['anyone play guts', 'Can somebody play Guts and Initiative?'],
    ['roslin add', 'Laura Roslin, can you add more?'],
    ['wont add', "I won't add more"],
  ])('completes "%s" at a skill check', (draft, line) => {
    expect(completionOf(draft, check())).toBe(line);
  });

  it.each([
    ['order', 'Give me an Executive Order'],
    ['xo escort', "Give me an Executive Order: I'll escort the civilian ships"],
    ['give me an executive order: arm', "Give me an Executive Order: I'll use Armory"],
    ['roslin cyl', 'Laura Roslin is a Cylon'],
    ['roslin is h', 'Laura Roslin is human'],
    ['starbuk is a', 'Kara "Starbuck" Thrace is a Cylon'],
    ['suspect rosiln', 'I suspect Laura Roslin'],
    ['roslin who', 'Laura Roslin, who do you suspect?'],
    ['who do', 'Who do you suspect?'],
    ["I'm h", "I'm human"],
  ])('completes "%s" in the turn of another', (draft, line) => {
    expect(completionOf(draft, others)).toBe(line);
  });

  it('completes in his own turn what he says of his roll and his "Executive Order"', () => {
    expect(completionOf('strategic', own)).toBe('Can somebody play Strategic Planning on my roll?');
    expect(completionOf('give roslin', own)).toBe("I'll give Laura Roslin an Executive Order");
    expect(completionOf('wont give', own)).toBe("I won't give an Executive Order");
    expect(completionOf('give me an ex', own)).toBe('Give me an Executive Order');
    expect(completionOf('give roslin', { ...own, me: { ...own.me, skillCards: holding('JURY_RIGGED') } })).toBeNull();
  });

  it('refuses the card he was asked for', () => {
    expect(completionOf('wont play', check({ moment: { asked: 'JURY_RIGGED' } }))).toBe("I won't play Jury Rigged");
    expect(completionOf('wont play', check())).toBeNull();
  });

  it('says first of a player what his Loyalty Card showed', () => {
    const saw = (cylon: boolean) => typing(['CLAIM'], { moment: { seen: { character: 'LAURA_ROSLIN', cylon } } });

    expect(completionOf('roslin', saw(true))).toBe('Laura Roslin is a Cylon');
    expect(completionOf('roslin', saw(false))).toBe('Laura Roslin is human');
  });

  it.each(['hi 1', 'solo', 'save', 'jury', 'we can', 'roslin add', 'tory cyl', 'strategic'])('has nothing for "%s" where no skill check and no roll is on', (draft) => {
    expect(completionOf(draft, others)).toBeNull();
  });

  // each would say something he didn't type
  it.each(['', 'i', 'the', 'good hunting', 'so say we all', 'roslin is not a cylon', 'is roslin a cylon', 'can we pass this?', 'we can pass this?', "i can't add", 'we can pass this easily', "I won't play Jury Rigged"])(
    'leaves "%s" alone',
    (draft) => {
      expect(completionOf(draft, check())).toBeNull();
    },
  );

  it('has nothing left to complete of a whole line', () => {
    for (const now of [check({ picked: [card('EXECUTIVE_ORDER', 5)] }), others, own]) {
      linesNow(now).forEach((line) => expect(completionOf(lineText(line), now)).toBeNull());
    }
  });

  it('asks nobody where no bot answers', () => {
    expect(completionOf('who do', typing(['ORDER'], { bots: [] }))).toBeNull();
  });
});
