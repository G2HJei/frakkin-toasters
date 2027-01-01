import { beforeEach, describe, expect, it } from 'vitest';
import type { Move } from './answers';
import { useSelection } from './selection';

const picker = { option: null, followup: null, event: { kind: 'SacrificeEvent', playerNumber: 1, shipIds: [7] }, submits: true, pick: null } as Move;

describe('the selection', () => {
  beforeEach(() => useSelection.getState().clear());

  it("holds the elements of an open picker apart from the picks, until the picker closes", () => {
    const selection = useSelection.getState;
    selection().pick({ type: 'kind', kind: 'SacrificeEvent' });
    selection().startPick(picker);
    selection().fill(0);
    selection().fill(1);
    selection().fill(0);
    selection().unfill(1);
    expect(selection().filled).toEqual([0]);
    expect(selection().picked).toEqual([{ type: 'kind', kind: 'SacrificeEvent' }]);

    // a stack's ships go into the open picker
    selection().chooseInStack([9, 10], { x: 0, y: 0 });
    expect(selection().picking).toBe(picker);
    selection().fill(2);
    expect(selection().stack).toBeNull();
    expect(selection().filled).toEqual([0, 2]);

    selection().back();
    expect(selection().picking).toBeNull();
    expect(selection().filled).toEqual([]);
    selection().startPick(picker);
    expect(selection().filled).toEqual([]);
  });
});
