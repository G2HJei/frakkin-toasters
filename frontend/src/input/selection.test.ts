import { beforeEach, describe, expect, it } from 'vitest';
import type { Move } from './answers';
import { useSelection } from './selection';

const picker = { option: null, followup: null, event: { kind: 'SacrificeEvent', playerNumber: 1, shipIds: [7] }, submits: true, pick: null } as Move;

describe('the selection', () => {
  beforeEach(() => useSelection.getState().clear());

  it("holds an open picker's ships apart from the picks, until the picker closes", () => {
    const selection = useSelection.getState;
    selection().pick({ type: 'kind', kind: 'SacrificeEvent' });
    selection().startPick(picker);
    selection().pickShip(7);
    selection().pickShip(8);
    selection().pickShip(7);
    selection().unpickShip(8);
    expect(selection().pickedShips).toEqual([7]);
    expect(selection().picked).toEqual([{ type: 'kind', kind: 'SacrificeEvent' }]);

    // a stack's ships go into the open picker
    selection().chooseInStack([9, 10], { x: 0, y: 0 });
    expect(selection().picking).toBe(picker);
    selection().pickShip(9);
    expect(selection().stack).toBeNull();
    expect(selection().pickedShips).toEqual([7, 9]);

    selection().back();
    expect(selection().picking).toBeNull();
    expect(selection().pickedShips).toEqual([]);
    selection().startPick(picker);
    expect(selection().pickedShips).toEqual([]);
  });
});
