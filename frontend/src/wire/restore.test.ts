import { describe, expect, it } from 'vitest';
import { withEmptyValues } from './restore';
import type { ServerMessage } from './types';

const restored = (message: unknown) => withEmptyValues(message as ServerMessage) as unknown as Record<string, unknown>;

describe('withEmptyValues', () => {
  it('puts back the components the server left out, in their order', () => {
    const message = restored({
      type: 'update',
      update: {
        entries: [
          {
            kind: 'ScopeLog',
            scopeId: 3,
            parentId: 1,
            actor: 2,
            event: 'MoveEvent',
            details: { kind: 'MoveEvent', playerNumber: 2, destination: 'COMMAND' },
            facts: [{ kind: 'Shown', fact: { kind: 'PlayerFact.CharacterMoved', character: 'LAURA_ROSLIN', location: 'COMMAND' } }],
          },
        ],
      },
    });

    const scope = (message.update as { entries: Record<string, unknown>[] }).entries[0];
    expect(Object.keys(scope)).toEqual(['kind', 'scopeId', 'parentId', 'actor', 'event', 'details', 'facts', 'automatic', 'at']);
    expect(scope.automatic).toBe(false);
    expect(scope.at).toBeNull();
    expect(scope.details).toEqual({ kind: 'MoveEvent', playerNumber: 2, destination: 'COMMAND', discardCard: null });
    expect((scope.facts as Record<string, unknown>[])[0].revealed).toEqual([]);
  });

  it('puts back an empty list, a zero and a false, and keeps a null list', () => {
    const message = restored({ type: 'game', token: 't1', game: { presidentHand: { count: 3, cards: null } } });

    const game = message.game as Record<string, unknown>;
    expect(game.input).toBeNull();
    expect(game.nukes).toBe(0);
    expect(game.players).toEqual([]);
    // hidden: a null list, unlike an empty one
    expect(game.presidentHand).toEqual({ count: 3, revealed: [], cards: null });
  });

  it("puts back the zeros of a deck's cards: a Skill Card's value, a civilian ship's costs", () => {
    const message = restored({
      type: 'update',
      update: {
        entries: [
          {
            kind: 'ScopeLog',
            facts: [
              { kind: 'Shown', fact: { kind: 'DeckFact.CardsDrawn', deck: 'TACTICS', cards: [{ type: 'TRUST_INSTINCTS' }, { value: 3, type: 'STRATEGIC_PLANNING' }] } },
              { kind: 'Shown', fact: { kind: 'DeckFact.CardsDrawn', deck: 'CIVILIAN_SHIPS', cards: [{ id: 4, populationCost: 1 }] } },
            ],
          },
        ],
      },
    });

    const facts = (message.update as { entries: { facts: { fact: { cards: unknown[] } }[] }[] }).entries[0].facts;
    // in the components' order, so a card stringifies as the hand's copy of it does
    expect(JSON.stringify(facts[0].fact.cards)).toBe('[{"value":0,"type":"TRUST_INSTINCTS"},{"value":3,"type":"STRATEGIC_PLANNING"}]');
    expect(facts[1].fact.cards).toEqual([{ id: 4, fuelCost: 0, moraleCost: 0, populationCost: 1 }]);
  });

  it("puts back the value of the card on top of a sandbox's discard pile", () => {
    const message = restored({ type: 'game', token: 't1', game: { decks: [{ deck: 'TREACHERY', discarded: true, discardSize: 1, discardTop: { type: 'BAIT' }, drawPile: [{ type: 'RED_TAPE' }] }] } });

    const deck = (message.game as { decks: Record<string, unknown>[] }).decks[0];
    expect(deck.discardTop).toEqual({ value: 0, type: 'BAIT' });
    expect(deck.drawPile).toEqual([{ value: 0, type: 'RED_TAPE' }]);
  });

  it('leaves what is there alone', () => {
    const line = { id: 7, userId: 'u1', name: 'Kara', playerNumber: 3, text: 'Hi', at: '2026-12-08T10:00:00Z', admin: false, bot: false, understood: false, seatChange: null, after: null };

    expect(restored({ type: 'chat', message: { ...line } })).toEqual({ type: 'chat', message: line });
  });
});
