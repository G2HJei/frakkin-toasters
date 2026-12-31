import type { FactProjection, LogEntry } from '../wire/types';

type Details = { kind: string } & Record<string, unknown>;

/** An event of a journal with its facts and the events below it, for the tests of the log. */
export interface Scope {
  actor: number;
  details: Details;
  facts: FactProjection[];
  below: Scope[];
}

export function scopeOf(actor: number, details: Details, facts: FactProjection[] = [], below: Scope[] = []): Scope {
  return { actor, details, facts, below };
}

export function shown(fact: Details): FactProjection {
  return { kind: 'Shown', fact, revealed: null } as unknown as FactProjection;
}

/** The entries of a log, numbered as the engine numbers its scopes: each before those below it. */
export function journal(...scopes: Scope[]): LogEntry[] {
  const entries: LogEntry[] = [];
  const add = ({ actor, details, facts, below }: Scope, parentId: number) => {
    const scopeId = entries.length + 1;
    entries.push({ kind: 'ScopeLog', scopeId, parentId, actor, event: details.kind, details, facts, automatic: false, at: null } as unknown as LogEntry);
    below.forEach((one) => add(one, scopeId));
  };
  scopes.forEach((one) => add(one, 0));
  return entries;
}

/** A die with the cards played on it, below what it is for. Each card is [who plays it, its type, its strength, what it adds]. */
export type PlayedCard = [player: number, type: string, value: number, modifier: number];

export function rolls(actor: number, rollFor: Record<string, unknown>, face: number, before: PlayedCard[] = [], after: PlayedCard[] = []): Scope[] {
  const plays = (cards: PlayedCard[]) =>
    cards.map(([playerNumber, type, value, modifier]) => {
      const card = { type, value };
      return scopeOf(actor, { kind: 'CloseInterruptWindowEvent' }, [
        shown({ kind: 'InterruptFact.InterruptCardResolved', card: { playerNumber, card, calculationsModifier: null } }),
        shown({ kind: 'DeckFact.CardsDiscarded', deck: 'TACTICS', cards: [card] }),
        shown({ kind: 'GameFact.DieRollCardPlayed', card: type, modifier }),
      ]);
    });
  return [
    scopeOf(actor, { kind: 'OpenInterruptWindowEvent' }, [shown({ kind: 'GameFact.DieRollStarted', rollFor, roller: actor })], plays(before)),
    scopeOf(actor, { kind: 'RollDieEvent' }, [shown({ kind: 'GameFact.DieRolled', value: face })]),
    scopeOf(actor, { kind: 'OpenInterruptWindowEvent' }, [], plays(after)),
  ];
}
