import { describe, expect, it } from 'vitest';
import { recordNamed } from '../wire/schema';
import { CHOSEN_TEMPLATES, EVENT_TEMPLATES } from './templates';

// Told by what they changed, or not at all where that says it: their words never follow a name.
const TOLD_BY_FACTS = ['NukeResultEvent', 'GiveTitlesToNextInLineEvent', 'AttackOccupationForcesResultEvent', 'DetainHumanResultEvent'];

describe('the words of an event of a player', () => {
  it("go on from the player's name, which the log puts before them", () => {
    const ofPlayer = Object.keys(EVENT_TEMPLATES).filter((event) => recordNamed(event)?.components.some((component) => component.name === 'playerNumber'));
    const others = ofPlayer.filter((event) => !EVENT_TEMPLATES[event].startsWith('{playerNumber}') && !CHOSEN_TEMPLATES[event]);

    expect(others.sort()).toEqual([...TOLD_BY_FACTS].sort());
  });
});
