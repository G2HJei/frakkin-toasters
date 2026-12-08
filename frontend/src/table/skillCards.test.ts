import { describe, expect, it } from 'vitest';
import { pilesByPlayer } from './skillCards';

const card = (type: string, value: number) => ({ type, value });

describe('pilesByPlayer', () => {
  it("puts a pile's cards under the players who put them in face up, and the rest first under nobody", () => {
    const destiny = card('LAUNCH_SCOUT', 2);
    const laura = card('EXECUTIVE_ORDER', 3);
    const saul = card('MAXIMUM_FIREPOWER', 4);
    const shown = [
      { player: 2, cards: [saul] },
      { player: 1, cards: [laura] },
    ];

    expect(pilesByPlayer([[laura, destiny, saul]], shown)).toEqual([
      [
        { player: null, cards: [destiny] },
        { player: 2, cards: [saul] },
        { player: 1, cards: [laura] },
      ],
    ]);
  });

  it('tells a card put in face up once, though another like it came from the Destiny deck', () => {
    const scout = card('LAUNCH_SCOUT', 2);

    expect(pilesByPlayer([[scout, scout], [scout]], [{ player: 3, cards: [scout] }])).toEqual([
      [
        { player: null, cards: [scout] },
        { player: 3, cards: [scout] },
      ],
      [{ player: null, cards: [scout] }],
    ]);
  });

  it('leaves every card under nobody when none went in face up', () => {
    const scout = card('LAUNCH_SCOUT', 2);

    expect(pilesByPlayer([[scout], []], [])).toEqual([[{ player: null, cards: [scout] }], []]);
  });
});
