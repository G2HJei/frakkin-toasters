import { describe, expect, it } from 'vitest';
import { partArt, partIcon } from '../../art/Words';
import { eventParts, partsText, rollOutcomeParts, type RollLabel } from '../../labels/describe';
import { factKind, factSentences } from '../../labels/facts';
import type { FactProjection, GameProjection, LogEntry, SkillCard } from '../../wire/types';
import { tableContext } from '../tableContext';
import { faceDownBy, lineText, logStory } from './story';

const CONTEXT = { playerName: (playerNumber: number) => `Player ${playerNumber}` };

const POLITICS_2 = { type: 'CONSOLIDATE_POWER', value: 2 } as unknown as SkillCard;
const LEADERSHIP_3 = { type: 'EXECUTIVE_ORDER', value: 3 } as unknown as SkillCard;

function shown(fact: Record<string, unknown>): FactProjection {
  return { kind: 'Shown', fact, revealed: null } as unknown as FactProjection;
}

function scope(scopeId: number, event: string, at: string | null, ...facts: FactProjection[]): LogEntry {
  return { kind: 'ScopeLog', scopeId, parentId: 0, actor: 1, event, details: null, facts, automatic: false, at };
}

describe('logStory', () => {
  it('gives a step the time of the scope that began it', () => {
    const story = logStory(
      [
        scope(1, 'PrepareForJumpStepEvent', '2026-12-07T13:45:00Z', shown({ kind: 'GameFact.StepChanged', step: 'PREPARE_FOR_JUMP' }), shown({ kind: 'BoardFact.JumpPreparationIncreased' })),
        scope(2, 'DiscardStepEvent', null, shown({ kind: 'GameFact.StepChanged', step: 'DISCARD' }), shown({ kind: 'BoardFact.JumpPreparationIncreased' })),
      ],
      CONTEXT,
    );
    expect(story.flatMap((turn) => turn.steps).map((step) => [step.step, step.at])).toEqual([
      ['PREPARE_FOR_JUMP', '2026-12-07T13:45:00Z'],
      ['DISCARD', null],
    ]);
  });

  it('tells the end of a skill check in one line', () => {
    const facts = [
      shown({ kind: 'DeckFact.CardsDiscarded', deck: 'POLITICS', cards: [POLITICS_2] }),
      shown({ kind: 'DeckFact.CardsDiscarded', deck: 'LEADERSHIP', cards: [LEADERSHIP_3] }),
      shown({ kind: 'SkillCheckFact.SkillCheckEnded' }),
    ];
    const lines = logStory([scope(1, 'EndSkillCheckEvent', null, ...facts)], CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));
    expect(lines.map(lineText)).toEqual(['The skill check cards are discarded']);
    expect(lines[0].actor).toBeNull();
    expect(lines[0].told).toEqual(facts);
  });

  it('says who the starting player is by his user, as nobody has a character yet', () => {
    const passes = shown({ kind: 'GameFact.CurrentPlayerChanged', playerNumber: 3 });
    const setup = { ...scope(1, 'StartGameEvent', null, shown({ kind: 'GameFact.GameStarted', playerCount: 4, objective: 'KOBOL' }), passes), details: { kind: 'StartGameEvent' } } as unknown as LogEntry;
    const chooses = scope(2, 'SelectCharacterEvent', null, shown({ kind: 'PlayerFact.CharacterSelected', playerNumber: 3, character: 'WILLIAM_ADAMA' }));
    const endsTurn = scope(3, 'EndTurnEvent', null, shown({ kind: 'GameFact.CurrentPlayerChanged', playerNumber: 1 }));
    const lines = logStory([setup, chooses, endsTurn], CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

    const starting = lines.filter((line) => lineText(line) === 'is the starting player');
    expect(starting).toEqual([lines[1]]);
    expect(starting[0]).toMatchObject({ actor: 3, character: null, namesUser: true, told: [passes] });
    expect(lines[0].told).not.toContain(passes);
  });

  it('shows a player as a revealed Cylon from the line of his reveal on, wherever a line pictures him', () => {
    const selects = (scopeId: number, playerNumber: number, character: string) =>
      scope(scopeId, 'SelectCharacterEvent', null, shown({ kind: 'PlayerFact.CharacterSelected', playerNumber, character }));
    const moves = (scopeId: number) =>
      ({ ...scope(scopeId, 'MoveEvent', null, shown({ kind: 'PlayerFact.CharacterMoved', character: 'LAURA_ROSLIN', to: 'ARMORY' })), actor: 2, details: null }) as LogEntry;
    const waits = { kind: 'WaitRevealedLog', playerNumber: 1, waitedFor: [1, 2], at: null } as LogEntry;
    const reveals = (scopeId: number, playerNumber: number, card: string) =>
      ({
        ...scope(scopeId, 'RevealCylonEvent', null, shown({ kind: 'PlayerFact.LoyaltyCardRevealed', playerNumber, card })),
        actor: playerNumber,
        details: { kind: 'RevealCylonEvent', playerNumber, card },
      }) as unknown as LogEntry;
    const lines = logStory([selects(1, 1, 'WILLIAM_ADAMA'), selects(2, 2, 'LAURA_ROSLIN'), moves(3), waits, reveals(4, 2, 'CYLON_REDUCE_MORALE'), moves(5), waits], { ...CONTEXT, iconOf: partIcon })
      .flatMap((turn) => turn.steps.flatMap((step) => step.lines))
      .slice(2);
    const cylonsNamed = (line: (typeof lines)[number]) => line.words.filter((part) => part.cylon).map((part) => part.text);

    expect(lines.map((line) => [line.actor, line.cylon ?? false, cylonsNamed(line)])).toEqual([
      [2, false, []],
      [1, false, []],
      [2, true, []],
      [2, true, []],
      [1, false, ['Laura Roslin']],
    ]);
  });

  it('shows who put cards into a skill check as a revealed Cylon only once he was one', () => {
    const puts = (scopeId: number) =>
      scope(
        scopeId,
        'PlayCardsIntoSkillCheckEvent',
        null,
        shown({ kind: 'PlayerFact.CardsLost', playerNumber: 1, pile: 'SKILL', cards: [POLITICS_2] }),
        shown({ kind: 'SkillCheckFact.CardsPlaced', pile: 'CARDS', cards: [POLITICS_2] }),
      );
    const starts = (scopeId: number) => scope(scopeId, 'StartSkillCheckEvent', null, shown({ kind: 'SkillCheckFact.SkillCheckStarted', type: null }));
    const ends = (scopeId: number) => scope(scopeId, 'EndSkillCheckEvent', null, shown({ kind: 'SkillCheckFact.SkillCheckEnded' }));
    const reveals = scope(4, 'RevealCylonEvent', null, shown({ kind: 'PlayerFact.LoyaltyCardRevealed', playerNumber: 1, card: 'CYLON_REDUCE_MORALE' }));
    const lines = logStory([starts(1), puts(2), ends(3), reveals, starts(5), puts(6), ends(7)], CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));
    const checks = [...new Set(lines.flatMap((line) => line.check ?? []))];

    expect(checks.map((check) => check.faceDown.map((one) => [one.player, one.cylon ?? false]))).toEqual([[[1, false]], [[1, true]]]);
  });

  it('tells a ban by the user who makes it, with the character banned', () => {
    const banned = shown({ kind: 'GameFact.BanPicked', playerNumber: 2, character: 'CAVIL' });
    // the update of a secret event has no fields
    const ban = scope(1, 'BanCharacterEvent', null, banned);
    const lines = logStory([ban], CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

    expect(lines.map(lineText)).toEqual(['secretly bans Cavil']);
    expect(lines[0]).toMatchObject({ actor: 2, namesUser: true });
  });

  it('tells each ban once they are revealed, by the user who made it, and which one does not count', () => {
    const fact = (kind: string, playerNumber: number, character: string) => shown({ kind: `GameFact.${kind}`, playerNumber, character });
    const reveal = scope(1, 'RevealBansEvent', null, fact('CharacterBanned', 1, 'CAVIL'), fact('CharacterBanned', 2, 'CAVIL'), fact('BanDropped', 2, 'SAUL_TIGH'));
    const lines = logStory([reveal], CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

    expect(lines.map((line) => [line.actor, line.namesUser, lineText(line)])).toEqual([
      [1, true, 'bans Cavil'],
      [2, true, 'bans Cavil'],
      [2, true, "bans Saul Tigh, which doesn't count: everyone needs a character to choose"],
    ]);
  });

  it("tells the host's reveal of a secret pause under his name, with the players it names by their characters then", () => {
    const selects = (scopeId: number, playerNumber: number, character: string) =>
      scope(scopeId, 'SelectCharacterEvent', null, shown({ kind: 'PlayerFact.CharacterSelected', playerNumber, character }));
    const reveal = (playerNumber: number | null, waitedFor: number[]) => ({ kind: 'WaitRevealedLog', playerNumber, waitedFor, at: null }) as LogEntry;
    const lines = logStory(
      [selects(1, 1, 'WILLIAM_ADAMA'), selects(2, 2, 'LAURA_ROSLIN'), reveal(1, [1, 2]), reveal(1, [2]), reveal(1, [2]), reveal(null, [3])],
      { ...CONTEXT, iconOf: partIcon },
    )
      .flatMap((turn) => turn.steps.flatMap((step) => step.lines))
      .slice(-4);

    expect(lines.map((line) => [line.actor, line.namedAs, lineText(line)])).toEqual([
      [1, 'Host', 'revealed that the game waits for William Adama and Laura Roslin'],
      [1, 'Host', 'revealed that the game waits for Laura Roslin'],
      [1, 'Host', 'revealed that the game waits for Laura Roslin'],
      [null, undefined, 'Host revealed that the game waits for Player 3'],
    ]);
  });

  it('tells of time added to the clock, by the host in a seat or without one, and by a vote', () => {
    const added = (playerNumber: number | null, voted: boolean) => ({ kind: 'TimeAddedLog', playerNumber, voted, minutes: 30, at: null }) as LogEntry;
    const lines = logStory([added(1, false), added(null, false), added(null, true)], { ...CONTEXT, iconOf: partIcon }).flatMap((turn) =>
      turn.steps.flatMap((step) => step.lines),
    );

    expect(lines.map((line) => [line.actor, line.namedAs, lineText(line)])).toEqual([
      [1, 'Host', "added 30 minutes to everyone's time"],
      [null, undefined, "Host added 30 minutes to everyone's time"],
      [null, undefined, "The players voted to add 30 minutes to everyone's time"],
    ]);
    expect(new Set(lines.map((line) => line.key)).size).toBe(3);
  });

  it.each(['EndGameEvent', 'CylonsWinEvent'])('says at the end that the Personal Goals took a resource, whoever wins (%s)', (kind) => {
    const facts = [
      shown({ kind: 'BoardFact.ResourceDecreased', resource: 'MORALE', amount: 1 }),
      shown({ kind: 'GameFact.GameEnded', winner: 'CYLONS', winnerPlayerNumbers: [] }),
    ];
    const end = { ...scope(1, kind, null, ...facts), details: { kind } } as unknown as LogEntry;
    const lines = logStory([end], CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));
    const lost = lines.filter((line) => line.told.some((fact) => factKind(fact) === 'BoardFact.ResourceDecreased'));

    expect(lost.map((line) => [lineText(line), line.source && partsText([line.source])])).toEqual([['The fleet loses 1 morale', 'Personal Goal']]);
  });

  describe('cards put back on a deck', () => {
    const hidden = (fact: string, count: number) =>
      ({ kind: 'Hidden', fact, playerNumber: null, otherPlayerNumber: null, deck: 'CRISIS', pile: null, skillCheckPile: null, count }) as unknown as FactProjection;
    const line = (entry: LogEntry) => logStory([entry], CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines)).map(lineText)[0];
    const placed = (top: string[], bottom: string[]) => ({ ...scope(1, 'PlaceCrisisCardsEvent', null), details: { kind: 'PlaceCrisisCardsEvent', playerNumber: 1, top, bottom } }) as LogEntry;

    it('name each place and its cards to the one who placed them', () => {
      expect(line(placed(['FOOD_SHORTAGE', 'DETENTE'], ['RIOTS_NO_JUMP']))).toBe('puts Food Shortage and Détente back on top of the Crisis deck, and Riots No Jump at the bottom');
      expect(line(placed([], ['RIOTS_NO_JUMP']))).toBe('puts Riots No Jump at the bottom of the Crisis deck');
    });

    it('count them for the others, by place', () => {
      const put = (...facts: FactProjection[]) => line(scope(1, 'PlaceCrisisCardsEvent', null, ...facts));

      expect(put(hidden('DeckFact.CardsAddedOnTop', 2), hidden('DeckFact.CardsAddedToBottom', 1))).toBe('puts 2 cards back on top of the Crisis deck, and 1 at the bottom');
      expect(put(hidden('DeckFact.CardsAddedOnTop', 1))).toBe('puts 1 card back on top of the Crisis deck');
      expect(put(hidden('DeckFact.CardsAddedToBottom', 3))).toBe('puts 3 cards at the bottom of the Crisis deck');
    });
  });

  describe('a look at the top card', () => {
    const looked = [
      shown({ kind: 'DeckFact.CardsDrawn', deck: 'CRISIS', cards: ['RIOTS_NO_JUMP'] }),
      shown({ kind: 'PlayerFact.CardsSeen', playerNumber: 1, deck: 'CRISIS', cards: ['RIOTS_NO_JUMP'] }),
    ];
    const queuedBy = (event: string) =>
      logStory(
        [
          { ...scope(1, event, null, shown({ kind: 'PlayerFact.AbilityUsed', playerNumber: 1, ability: 'RECON' })), details: { kind: event, playerNumber: 1 } } as LogEntry,
          { ...scope(2, 'LookAtTopCardEvent', null, ...looked), parentId: 1, details: { kind: 'LookAtTopCardEvent', playerNumber: 1, deck: 'CRISIS' } } as LogEntry,
        ],
        CONTEXT,
      ).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

    it('joins the line that says it already, which flies its card', () => {
      const lines = queuedBy('ReconEvent');
      expect(lines.map(lineText)).toEqual(['looks at the top Crisis Card: Riots No Jump']);
      expect(lines[0].source && partsText([lines[0].source])).toBe('Recon');
      expect(lines[0].told).toEqual(expect.arrayContaining(looked));
    });

    it("has a line of its own after one that doesn't say it", () => {
      expect(queuedBy('TacticalPlotEvent').map(lineText)).toEqual(['activates Tactical Plot', 'looks at the top card of the Crisis deck: Riots No Jump']);
    });

    it("is followed by the choice the others don't see, told once by where the card went", () => {
      const lines = logStory(
        [
          { ...scope(1, 'LookAtTopCardEvent', null, shown({ kind: 'DeckFact.CardsDrawn', deck: 'DESTINATION', cards: null })), details: { kind: 'LookAtTopCardEvent', playerNumber: 2, deck: 'DESTINATION' } } as LogEntry,
          { kind: 'ChoiceLog', scopeId: 1, chooser: 2, option: null, at: null } as unknown as LogEntry,
          {
            ...scope(2, 'PlaceDestinationCardsEvent', null, { kind: 'Hidden', fact: 'DeckFact.CardsAddedOnTop', playerNumber: null, otherPlayerNumber: null, deck: 'DESTINATION', pile: null, skillCheckPile: null, count: 1 } as unknown as FactProjection),
            parentId: 1,
          } as LogEntry,
        ],
        CONTEXT,
      ).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

      expect(lines.map(lineText)).toEqual(['looks at the top card of the Destination deck', 'puts 1 card back on top of the Destination deck']);
      expect(lines.map((line) => line.actor)).toEqual([2, 2]);
    });
  });

  it('names a Misjump to everyone, whose facts tell only a face-down discard and a draw', () => {
    const hidden = (fact: string) => ({ kind: 'Hidden', fact, playerNumber: null, otherPlayerNumber: null, deck: 'DESTINATION', pile: null, skillCheckPile: null, count: 1 }) as unknown as FactProjection;
    const resolves = (scopeId: number, card: string, ...facts: FactProjection[]) =>
      ({ ...scope(scopeId, 'ResolveDestinationCardEvent', null, ...facts), details: { kind: 'ResolveDestinationCardEvent', card } }) as unknown as LogEntry;
    const lines = logStory(
      [
        { kind: 'ChoiceLog', scopeId: 1, chooser: 5, option: null, at: null } as unknown as LogEntry,
        { ...scope(2, 'ChooseDestinationEvent', null, hidden('DeckFact.CardsAddedToBottom')), parentId: 1, actor: 5 } as LogEntry,
        resolves(3, 'MISJUMP', hidden('DeckFact.CardsDiscarded'), hidden('DeckFact.CardsDrawn')),
        resolves(4, 'DEEP_SPACE', shown({ kind: 'GameFact.DestinationReached', card: 'DEEP_SPACE' })),
      ],
      { ...CONTEXT, artOf: partArt },
    ).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

    expect(lines.map(lineText)).toEqual(['chooses the destination', 'The Destination Card is Misjump, and another one is drawn', 'The fleet reaches Deep Space']);
    expect(lines.map((line) => line.actor)).toEqual([5, null, null]);
    // its image shows on hover of its name, not after the line
    expect(lines[1].words.map((part) => part.art?.key).filter(Boolean)).toEqual(['DestinationCard/MISJUMP']);
    expect(lines[1].art).toEqual([]);
  });

  describe('an ability that acts by itself', () => {
    const used = (playerNumber: number, ability: string) => shown({ kind: 'PlayerFact.AbilityUsed', playerNumber, ability });
    const selected = (playerNumber: number, character: string) => scope(100 + playerNumber, 'SelectCharacterEvent', null, shown({ kind: 'PlayerFact.CharacterSelected', playerNumber, character }));
    const event = (scopeId: number, parentId: number, details: Record<string, unknown>, ...facts: FactProjection[]) =>
      ({ ...scope(scopeId, String(details.kind), null, ...facts), parentId, details }) as unknown as LogEntry;
    const lost = shown({ kind: 'PlayerFact.CardsLost', playerNumber: 1, pile: 'SKILL', cards: [POLITICS_2] });
    const discardsHand = (scopeId: number, parentId: number) => event(scopeId, parentId, { kind: 'DiscardAllSkillCardsEvent', playerNumber: 1 }, lost);
    const told = (...entries: LogEntry[]) =>
      logStory(entries, CONTEXT)
        .flatMap((turn) => turn.steps.flatMap((step) => step.lines))
        .filter((line) => line.entry.kind === 'ScopeLog' && line.entry.scopeId < 100)
        .map((line) => [line.actor, lineText(line), line.source?.text ?? null]);

    it('is named by the discard it asks for, not by the turn that starts', () => {
      expect(told(event(1, 0, { kind: 'StartTurnEvent' }, used(1, 'ALCOHOLIC')), discardsHand(2, 1))).toEqual([[1, 'discards every Skill Card: Consolidate Power 2', 'Alcoholic']]);
    });

    it('is named by the discard "For Love" was asked about first', () => {
      const drawn = event(1, 0, { kind: 'DrawMutinyCardEvent', playerNumber: 1 }, used(1, 'MORAL_DILEMMA'));
      const asks = event(2, 1, { kind: 'ForcedDiscardEvent', discarderPlayerNumber: 1, discard: 'CHOSEN', count: 2, forLoveAsked: false });
      const goesOn = event(3, 2, { kind: 'ForcedDiscardEvent', discarderPlayerNumber: 1, discard: 'CHOSEN', count: 2, forLoveAsked: true });
      const discards = event(4, 3, { kind: 'DiscardSkillCardsEvent', playerNumber: 1, cards: [POLITICS_2], discardLimit: null }, lost);

      expect(told(drawn, asks, goesOn, discards)).toEqual([
        [1, 'draws a Mutiny Card', null],
        [1, 'discards Consolidate Power 2', 'Moral Dilemma'],
      ]);
    });

    it('is not named by a discard of another player, nor by one that something else asked for', () => {
      const reveal = event(1, 0, { kind: 'RevealCylonEvent', playerNumber: 2, card: 'CYLON_REDUCE_MORALE' }, used(3, 'LIES_AND_SECRETS'));

      expect(told(reveal, discardsHand(2, 1)).at(-1)).toEqual([1, 'discards every Skill Card: Consolidate Power 2', null]);
      expect(told(event(1, 0, { kind: 'StartTurnEvent' }, used(1, 'ALCOHOLIC')), event(2, 1, { kind: 'CrisisStepEvent' }), discardsHand(3, 2)).at(-1)).toEqual([1, 'discards every Skill Card: Consolidate Power 2', null]);
    });

    it('is named by the random discard "Headstrong" made of a choice', () => {
      const discard = (headstrong: boolean, ...facts: FactProjection[]) => told(event(1, 0, { kind: 'DiscardRandomSkillCardsEvent', playerNumber: 1, count: 1, headstrong }, ...facts, lost));

      expect(discard(true, used(1, 'HEADSTRONG'))).toEqual([[1, 'discards 1 random Skill Card: Consolidate Power 2', 'Headstrong']]);
      expect(discard(false)).toEqual([[1, 'discards 1 random Skill Card: Consolidate Power 2', null]]);
    });

    it('is named by the Mutiny Card it draws', () => {
      const chosen = event(1, 0, { kind: 'SelectCharacterEvent', playerNumber: 1, selectedCharacter: 'TOM_ZAREK_ALT' }, shown({ kind: 'PlayerFact.CharacterSelected', playerNumber: 1, character: 'TOM_ZAREK_ALT' }), used(1, 'DISREPUTABLE'));

      expect(told(chosen, event(2, 1, { kind: 'DrawMutinyCardEvent', playerNumber: 1 })).map(([, , source]) => source)).toEqual([null, 'Disreputable']);
    });

    it('is named by the move it makes', () => {
      const moved = (character: string, to: string) => shown({ kind: 'PlayerFact.CharacterMoved', character, to });
      const destroyed = shown({ kind: 'ShipFact.ShipMoved', shipId: 7, from: 'GALACTICA_SPACE', to: 'REMOVED', location: null });
      const helo = told(selected(1, 'KARL_HELO_AGATHON'), event(1, 0, { kind: 'StartTurnEvent' }, used(1, 'STRANDED'), moved('KARL_HELO_AGATHON', 'HANGAR_DECK')));
      const hotDog = told(selected(1, 'BRENDAN_HOTDOG_COSTANZA'), event(1, 0, { kind: 'AttackViperResultEvent', humanFighterId: 7 }, used(1, 'FORCED_TO_EJECT'), moved('BRENDAN_HOTDOG_COSTANZA', 'SICKBAY'), destroyed));

      expect(helo).toEqual([[1, 'moves to the Hangar Deck', 'Stranded']]);
      expect(hotDog.map(([actor, , source]) => [actor, source])).toEqual([
        [1, 'Forced to Eject'],
        [null, 'Forced to Eject'],
      ]);
    });

    it('has a line of its own where nothing else shows what it does', () => {
      const step = (ability: string) => told(event(1, 0, { kind: 'ReceiveSkillsStepEvent' }, used(1, ability)));

      expect(step('GRIEVING')).toEqual([[1, 'draws no Skill Cards', 'Grieving']]);
      expect(step('STARTS_ON_THE_BENCH')).toEqual([[1, 'draws no Skill Cards', 'Starts on the Bench']]);
      expect(step('FAMILY_COMMITMENTS')).toEqual([[1, 'draws 1 fewer Skill Card', 'Family Commitments']]);
      expect(told(event(1, 0, { kind: 'ReceiveSkillCardsEvent' }, used(1, 'INDUSTRIOUS')))).toEqual([[1, 'draws 2 more Skill Cards', 'Industrious']]);
      expect(told(event(1, 0, { kind: 'CreateLoyaltyDeckEvent' }, used(1, 'COWARD')))).toEqual([
        [null, 'The Loyalty Cards are dealt', null],
        [1, 'gets 2 Loyalty Cards', 'Coward'],
      ]);
      expect(told(event(1, 0, { kind: 'ResolveCardsBeforeSkillCheckEvent' }, used(1, 'INSPIRATIONAL_LEADER')))[0]).toEqual([
        1,
        'counts Skill Cards of strength 1 as positive',
        'Inspirational Leader',
      ]);
    });

    it('has a line of its own under its player when another player acts', () => {
      const lines = told(event(1, 0, { kind: 'AdmiralsQuartersEvent', playerNumber: 1, targetPlayer: 2 }, used(2, 'INSUBORDINATE')));

      expect(lines.slice(1)).toEqual([[2, 'lowers the difficulty by 3', 'Insubordinate']]);
      expect(lines[0][2]).toBeNull();
    });

    it('is named beside the action it changes', () => {
      expect(told(event(1, 0, { kind: 'CommunicationsEvent', playerNumber: 1, civilianShipId1: null, civilianShipId2: null }, used(1, 'EFFICIENT')))[0][2]).toBe('Efficient');
    });
  });

  it('counts the civilian ships a player looks at, also those "Efficient" has him see beyond the ones he names', () => {
    const looks = (named: (number | null)[], ...seen: number[]) =>
      logStory(
        [
          {
            ...scope(1, 'CommunicationsEvent', null, ...seen.map((shipId) => shown({ kind: 'PlayerFact.CivilianShipRevealed', playerNumber: 1, shipId }))),
            details: { kind: 'CommunicationsEvent', playerNumber: 1, civilianShipId1: named[0], civilianShipId2: named[1] },
          } as unknown as LogEntry,
        ],
        CONTEXT,
      ).flatMap((turn) => turn.steps.flatMap((step) => step.lines.map(lineText)));

    expect(looks([2001, 2002], 2001, 2002)).toEqual(['looks at 2 civilian ships from Communications']);
    expect(looks([2001, null], 2001)).toEqual(['looks at a civilian ship from Communications']);
    expect(looks([null, null], 2001, 2002, 2003)).toEqual(['looks at 3 civilian ships from Communications']);
  });

  it('says how many damage tokens a Cylon draws from which battlestar, once it is known', () => {
    const drawn = (deck: string, ...cards: string[]) => shown({ kind: 'DeckFact.CardsDrawn', deck, cards });
    const asks = { ...scope(1, 'CylonPowerDamageGalacticaEvent', null), details: { kind: 'CylonPowerDamageGalacticaEvent', playerNumber: 1 } } as unknown as LogEntry;
    const draws = (revealerPlayerNumber: number, pegasusTokens: number, ...facts: FactProjection[]) =>
      ({ ...scope(2, 'CylonPowerDamagePilesEvent', null, ...facts), details: { kind: 'CylonPowerDamagePilesEvent', playerNumber: 1, revealerPlayerNumber, pegasusTokens } }) as unknown as LogEntry;
    const told = (draw: LogEntry) => logStory([asks, draw], CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines.map(lineText)));

    expect(told(draws(1, 0, drawn('GALACTICA_DAMAGE', 'FOOD', 'FUEL', 'ARMORY', 'COMMAND', 'HANGAR_DECK')))).toEqual(['draws 5 Galactica damage tokens']);
    expect(told(draws(2, 1, drawn('GALACTICA_DAMAGE', 'FOOD', 'FUEL', 'ARMORY', 'COMMAND'), drawn('PEGASUS_DAMAGE', 'AIRLOCK')))).toEqual([
      'has Player 2 draw 4 Galactica and 1 Pegasus damage tokens',
    ]);
  });

  it('tells an action an ability makes cost a discard once, after the discard, which names the ability', () => {
    const LAUNCH_SCOUT_2 = { type: 'LAUNCH_SCOUT', value: 2 } as unknown as SkillCard;
    const IRON_WILL_0 = { type: 'IRON_WILL', value: 0 } as unknown as SkillCard;
    const launchScout = { kind: 'LaunchScoutEvent', playerNumber: 1, card: LAUNCH_SCOUT_2 };
    const discard = { kind: 'DiscardSkillCardsEvent', playerNumber: 1, cards: [IRON_WILL_0] };
    const lines = logStory(
      [
        scope(1, 'SelectCharacterEvent', null, shown({ kind: 'PlayerFact.CharacterSelected', playerNumber: 1, character: 'LOUIS_HOSHI' })),
        { ...scope(2, 'LaunchScoutEvent', null, shown({ kind: 'GameFact.ActionCostPaid', playerNumber: 1 })), details: launchScout } as LogEntry,
        { kind: 'ChoiceLog', scopeId: 2, chooser: 1, option: { kind: 'Single', event: discard }, at: null } as unknown as LogEntry,
        { ...scope(3, 'DiscardSkillCardsEvent', null, shown({ kind: 'PlayerFact.CardsLost', playerNumber: 1, cards: [IRON_WILL_0] })), parentId: 2, details: discard } as LogEntry,
        {
          ...scope(4, 'LaunchScoutEvent', null, shown({ kind: 'GameFact.ActionCostPaid', playerNumber: null }), shown({ kind: 'PlayerFact.CardsLost', playerNumber: 1, cards: [LAUNCH_SCOUT_2] })),
          parentId: 2,
          details: launchScout,
        } as LogEntry,
      ],
      CONTEXT,
    ).flatMap((turn) => turn.steps.flatMap((step) => step.lines));
    const played = lines.filter((line) => line.entry.kind === 'ScopeLog' && line.entry.scopeId > 1);

    expect(played.map(lineText)).toEqual(['discards Iron Will 0', 'plays Launch Scout 2']);
    expect(played.map((line) => line.source && partsText([line.source]))).toEqual(['Reluctant', null]);
  });

  it('has no line for a pass, nor a header for a step where nobody did anything', () => {
    const story = logStory(
      [
        scope(1, 'MovementStepEvent', null, shown({ kind: 'GameFact.StepChanged', step: 'MOVEMENT' })),
        { ...scope(2, 'NoOpEvent', null), parentId: 1 } as LogEntry,
        scope(3, 'ActionStepEvent', null, shown({ kind: 'GameFact.StepChanged', step: 'ACTION' }), shown({ kind: 'BoardFact.JumpPreparationIncreased' })),
        { ...scope(4, 'NoOpEvent', null), parentId: 3 } as LogEntry,
      ],
      CONTEXT,
    );
    expect(story.flatMap((turn) => turn.steps).map((step) => [step.step, step.lines.map((line) => line.entry)])).toEqual([['ACTION', [expect.objectContaining({ scopeId: 3 })]]]);
  });

  it('has no line for a random discard from an empty hand', () => {
    const discards = (...facts: FactProjection[]) =>
      logStory([{ ...scope(1, 'DiscardRandomSkillCardsEvent', null, ...facts), details: { kind: 'DiscardRandomSkillCardsEvent', playerNumber: 1, count: 1 } } as LogEntry], CONTEXT).flatMap((turn) =>
        turn.steps.flatMap((step) => step.lines),
      );
    const lost = { kind: 'Hidden', fact: 'PlayerFact.CardsLost', playerNumber: 1, otherPlayerNumber: null, deck: null, pile: 'SKILL', skillCheckPile: null, count: 1 } as unknown as FactProjection;

    expect(discards()).toEqual([]);
    expect(discards(lost).map(lineText)).toEqual(['discards 1 random Skill Card']);
  });

  describe('the Engine Room', () => {
    const crisisStep = (card: string) =>
      logStory(
        [scope(1, 'CrisisStepEvent', null, shown({ kind: 'DeckFact.CardsDrawn', deck: 'CRISIS', cards: [card] }), shown({ kind: 'GameFact.CrisisCardPlayed', card }), shown({ kind: 'GameFact.JumpIconGiven', card }))],
        { ...CONTEXT, iconOf: partIcon },
      ).flatMap((turn) => turn.steps.flatMap((step) => step.lines));
    const engineRoom = (card: string) => crisisStep(card).filter((line) => lineText(line).includes('Engine Room'));

    it('gives the next Crisis Card the prepare for jump icon', () => {
      const [given] = engineRoom('RIOTS_NO_JUMP');

      expect(lineText(given)).toBe('The Engine Room gives Riots No Jump the prepare for jump icon');
    });

    it('says nothing of a card that prints the icon already', () => {
      expect(crisisStep('RIOTS_JUMP').length).toBeGreaterThan(0);
      expect(engineRoom('RIOTS_JUMP')).toEqual([]);
    });
  });

  it('tells discards picked at once only as they are made', () => {
    const of = (scopeId: number, details: Record<string, unknown>, ...facts: FactProjection[]) =>
      ({ ...scope(scopeId, details.kind as string, null, ...facts), details }) as unknown as LogEntry;
    const picked = shown({ kind: 'GameFact.DiscardPicked', playerNumber: 2, cards: [POLITICS_2] });
    const lines = logStory(
      [
        of(1, { kind: 'OweDiscardEvent', playerNumber: 2, count: 1 }, shown({ kind: 'GameFact.DiscardOwed', playerNumber: 2, count: 1 })),
        of(2, { kind: 'PickOwedDiscardsEvent' }, shown({ kind: 'GameFact.DiscardsSettled' })),
        of(3, { kind: 'PickDiscardEvent', playerNumber: 2, cards: [POLITICS_2], discardLimit: 'DISCARD_EXACTLY_1' }, picked),
        of(4, { kind: 'DiscardPickedCardsEvent' }, shown({ kind: 'GameFact.DiscardsSettled' })),
        of(5, { kind: 'DiscardSkillCardsEvent', playerNumber: 2, cards: [POLITICS_2], discardLimit: null }, shown({ kind: 'PlayerFact.CardsLost', playerNumber: 2, pile: 'SKILL', cards: [POLITICS_2] })),
      ],
      CONTEXT,
    ).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

    expect(lines.map((line) => [line.actor, lineText(line)])).toEqual([[2, 'discards Consolidate Power 2']]);
  });

  it('tells a draw picked at once with others as its cards come: with the pick, or once everyone picked', () => {
    const of = (scopeId: number, details: Record<string, unknown>, ...facts: FactProjection[]) =>
      ({ ...scope(scopeId, details.kind as string, null, ...facts), details }) as unknown as LogEntry;
    const lines = logStory(
      [
        of(6, { kind: 'OweDrawEvent', playerNumber: 2, count: 2, optional: true }, shown({ kind: 'GameFact.DrawOwed', playerNumber: 2, draw: { count: 2, optional: true } })),
        of(5, { kind: 'PickDrawEvent', playerNumber: 3, selection: { TACTICS: 2 }, drawLimit: 'MAY_DRAW_2' }, shown({ kind: 'GameFact.DrawPicked', playerNumber: 3, colors: ['TACTICS', 'TACTICS'] }), shown({ kind: 'GameFact.DrawResolved', playerNumber: 3 }), {
          kind: 'Hidden',
          fact: 'PlayerFact.CardsGained',
          playerNumber: 3,
          pile: 'SKILL',
          count: 2,
        } as unknown as FactProjection),
        of(1, { kind: 'PickDrawEvent', playerNumber: 2, selection: { POLITICS: 2 }, drawLimit: 'MAY_DRAW_2' }, shown({ kind: 'GameFact.DrawPicked', playerNumber: 2, colors: ['POLITICS', 'POLITICS'] })),
        of(2, { kind: 'PickDrawEvent', playerNumber: 1, selection: {}, drawLimit: 'MAY_DRAW_2' }, shown({ kind: 'GameFact.DrawPicked', playerNumber: 1, colors: [] })),
        of(3, { kind: 'DrawPickedCardsEvent' }, shown({ kind: 'GameFact.DrawsSettled' })),
        of(4, { kind: 'DrawSkillCardsEvent', playerNumber: 2, selection: { POLITICS: 2 }, drawLimit: null }),
      ],
      CONTEXT,
    ).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

    expect(lines.map((line) => [line.actor, lineText(line)])).toEqual([
      [3, 'draws 2 Tactics cards'],
      [2, 'draws 2 Politics cards'],
    ]);
  });

  it('has no line for the end of a skill check that discards nothing', () => {
    const story = logStory([scope(1, 'EndSkillCheckEvent', null, shown({ kind: 'SkillCheckFact.SkillCheckEnded' }))], CONTEXT);
    expect(story.flatMap((turn) => turn.steps.flatMap((step) => step.lines))).toEqual([]);
  });

  describe('a skill check', () => {
    const GUTS_2 = { type: 'GUTS_AND_INITIATIVE', value: 2 } as unknown as SkillCard;
    const AT_ANY_COST_5 = { type: 'AT_ANY_COST', value: 5 } as unknown as SkillCard;
    const LAUNCH_SCOUT_2 = { type: 'LAUNCH_SCOUT', value: 2 } as unknown as SkillCard;
    const RUN_INTERFERENCE_3 = { type: 'RUN_INTERFERENCE', value: 3 } as unknown as SkillCard;
    const RED_TAPE_0 = { type: 'RED_TAPE', value: 0 } as unknown as SkillCard;
    const DECLARE_EMERGENCY_5 = { type: 'DECLARE_EMERGENCY', value: 5 } as unknown as SkillCard;
    const CHANGE_OF_PLANS_3 = { type: 'CHANGE_OF_PLANS', value: 3 } as unknown as SkillCard;
    const placed = (pile: string, ...cards: SkillCard[]) => shown({ kind: 'SkillCheckFact.CardsPlaced', pile, cards, onTop: false });
    const removed = (card: SkillCard, playerNumber: number | null = null) => shown({ kind: 'SkillCheckFact.CardRemoved', card, playerNumber });
    const played = (playerNumber: number, card: SkillCard) => shown({ kind: 'InterruptFact.InterruptCardResolved', card: { playerNumber, card, calculationsModifier: null } });
    const result = (value: string) => shown({ kind: 'SkillCheckFact.ResultDetermined', result: value });
    const started = (type: string) => shown({ kind: 'SkillCheckFact.SkillCheckStarted', type });
    // the end takes each pile at once, then discards the cards
    const ended = (matching: SkillCard[] = [], notMatching: SkillCard[] = []) => {
      const piles = ([['MATCHING', matching], ['NON_MATCHING', notMatching]] as const).filter(([, cards]) => cards.length > 0);
      const all = [...matching, ...notMatching];
      return scope(
        90,
        'EndSkillCheckEvent',
        null,
        ...piles.map(([pile, cards]) => shown({ kind: 'SkillCheckFact.CardsDrawn', pile, cards })),
        ...(all.length > 0 ? [shown({ kind: 'DeckFact.CardsDiscarded', deck: 'TACTICS', cards: all })] : []),
        shown({ kind: 'SkillCheckFact.SkillCheckEnded' }),
      );
    };
    const linesOf = (entries: LogEntry[]) => logStory(entries, CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

    // a Crisis Card's check, as the log of a game told it
    const crisis: LogEntry[] = [
      scope(10, 'ResolveCrisisCardEvent', null, started('UNIDENTIFIED_SHIP')),
      {
        ...scope(11, 'RevealCardsBeforeSkillCheckEvent', null),
        facts: [{ kind: 'Shown', fact: { kind: 'SkillCheckFact.PlayedBeforeRevealed' }, revealed: [{ player: 2, cards: [GUTS_2] }, { player: 4, cards: [AT_ANY_COST_5] }] }],
      } as unknown as LogEntry,
      scope(12, 'TiebreakCardsBeforeSkillCheckEvent', null, removed(GUTS_2, 2)),
      scope(13, 'PlayCardsIntoSkillCheckEvent', null, shown({ kind: 'SkillCheckFact.CardsShown', playerNumber: 3, cards: [LAUNCH_SCOUT_2] })),
      scope(14, 'ShuffleAndDivideCardsEvent', null, placed('MATCHING', LAUNCH_SCOUT_2, RUN_INTERFERENCE_3), placed('NON_MATCHING', RED_TAPE_0), shown({ kind: 'SkillCheckFact.CardsDivided' })),
      scope(15, 'TotalSkillCheckStrengthEvent', null, shown({ kind: 'SkillCheckFact.TotalStrengthDetermined', totalStrength: 5 })),
      scope(16, 'CloseInterruptWindowEvent', null, played(3, DECLARE_EMERGENCY_5)),
      scope(17, 'DetermineSkillCheckResultEvent', null, result('FAIL')),
      scope(18, 'ResolveSkillCheckResultEvent', null),
      scope(19, 'LoseResourceEvent', null, shown({ kind: 'BoardFact.ResourceDecreased', resource: 'MORALE', amount: 1 })),
      ended([LAUNCH_SCOUT_2, RUN_INTERFERENCE_3], [RED_TAPE_0]),
      scope(91, 'PrepareForJumpStepEvent', null, shown({ kind: 'GameFact.StepChanged', step: 'PREPARE_FOR_JUMP' }), shown({ kind: 'BoardFact.JumpPreparationIncreased' })),
    ];

    it('puts its lines in its group, from the line that says it begins to the discard of its cards', () => {
      const lines = linesOf(crisis);
      const check = lines[0].check;

      expect(check).toBeDefined();
      expect(partsText(check!.title)).toBe('Skill check: Unidentified Ship');
      expect(lines.slice(0, -1).every((line) => line.check === check)).toBe(true);
      expect(lines[lines.length - 1].check).toBeUndefined();
      expect(check!.over).toBe(true);
    });

    it('marks the line that only says it begins, which its title says, and the lines of what it did to the game', () => {
      const parts = linesOf(crisis)
        .filter((line) => line.check)
        .map((line) => [line.entry.kind === 'ScopeLog' ? line.entry.event : null, line.checkPart ?? null]);

      expect(parts).toContainEqual(['ResolveCrisisCardEvent', 'start']);
      expect(parts).toContainEqual(['LoseResourceEvent', 'effect']);
      // how it ran, its interrupt cards and the discard of its cards show only among all its lines
      expect(parts).toContainEqual(['CloseInterruptWindowEvent', null]);
      expect(parts).toContainEqual(['DetermineSkillCheckResultEvent', null]);
      expect(parts).toContainEqual(['EndSkillCheckEvent', null]);
    });

    it('comes to its cards as they lay at its result, the ones played before it as the tiebreak left them', () => {
      const check = linesOf(crisis)[0].check!;

      expect(check.before).toEqual([{ player: 4, character: null, cards: [AT_ANY_COST_5] }]);
      expect(check.faceUp).toEqual([{ player: 3, character: null, cards: [LAUNCH_SCOUT_2] }]);
      // the end takes them out of the check to discard them
      expect(check.matching).toEqual([LAUNCH_SCOUT_2, RUN_INTERFERENCE_3]);
      expect(check.notMatching).toEqual([RED_TAPE_0]);
      expect(check.interrupts).toEqual([{ player: 3, character: null, cards: [DECLARE_EMERGENCY_5] }]);
      expect(check.strength).toBe(5);
      expect(check.result).toBe('FAIL');
      expect(partsText(check.outcome!)).toBe('fails');
    });

    it('shows the piles its shuffle sorts the cards into, each card under who put it in face up, instead of words', () => {
      const shuffle = linesOf(crisis).find((line) => line.entry.kind === 'ScopeLog' && line.entry.event === 'ShuffleAndDivideCardsEvent')!;

      expect(shuffle.words).toEqual([]);
      expect(shuffle.art).toEqual([]);
      expect(shuffle.piles).toEqual([
        {
          matching: true,
          cards: [
            { player: null, character: null, cards: [RUN_INTERFERENCE_3] },
            { player: 3, character: null, cards: [LAUNCH_SCOUT_2] },
          ],
        },
        { matching: false, cards: [{ player: null, character: null, cards: [RED_TAPE_0] }] },
      ]);
      // its cards still fly into the piles with it
      expect(shuffle.told.map((fact) => (fact.kind === 'Shown' ? (fact.fact as unknown as { pile?: string }).pile : null))).toEqual(expect.arrayContaining(['MATCHING', 'NON_MATCHING']));
    });

    it('is still under way until its end comes', () => {
      const lines = linesOf(crisis.slice(0, 8));

      expect(lines[0].check!.over).toBe(false);
      expect(lines.every((line) => line.check === lines[0].check)).toBe(true);
    });

    it("tells the action that starts a location's check above its group, and names whom it is about", () => {
      const brig = {
        ...scope(20, 'BrigEvent', null, started('BRIG'), shown({ kind: 'SkillCheckFact.TargetChosen', playerNumber: 3 })),
        details: { kind: 'BrigEvent', playerNumber: 3 },
      } as LogEntry;
      const lines = linesOf([brig, scope(21, 'ShuffleAndDivideCardsEvent', null, placed('MATCHING', LAUNCH_SCOUT_2))]);

      expect(lines.map((line) => [line.entry, line.check?.key ?? null])).toEqual([
        [brig, null],
        [expect.objectContaining({ scopeId: 21 }), 'check-20-0'],
      ]);
      expect(lines[1].check!.target).toEqual({ player: 3, character: null });
    });

    it('tells the choice of the top of a Crisis Card, which starts its check, above its group', () => {
      const chosen = {
        ...scope(25, 'ChooseCrisisSectionEvent', null, started('EARTH_IN_RUINS')),
        details: { kind: 'ChooseCrisisSectionEvent', playerNumber: 1, card: 'EARTH_IN_RUINS', section: 'TOP' },
      } as LogEntry;
      const lines = linesOf([chosen, scope(26, 'ShuffleAndDivideCardsEvent', null, placed('MATCHING', LAUNCH_SCOUT_2))]);

      expect(lineText(lines[0])).toBe('chooses the top option of Earth in Ruins');
      expect(lines.map((line) => [line.entry, line.check?.key ?? null, line.checkPart ?? null])).toEqual([
        [chosen, null, null],
        [expect.objectContaining({ scopeId: 26 }), 'check-25-0', null],
      ]);
      expect(partsText(lines[1].check!.title)).toBe('Skill check: Earth in Ruins');
    });

    it('names Amoral beside the option it took for Tory Foster, and nothing beside a choice of her own', () => {
      const amoral = shown({ kind: 'PlayerFact.AbilityUsed', playerNumber: 1, ability: 'AMORAL' });
      const choice = (...facts: FactProjection[]) =>
        ({
          ...scope(25, 'ChooseCrisisSectionEvent', null, ...facts, started('EARTH_IN_RUINS')),
          details: { kind: 'ChooseCrisisSectionEvent', playerNumber: 1, card: 'EARTH_IN_RUINS', section: 'TOP' },
        }) as LogEntry;
      const told = (entry: LogEntry) => linesOf([entry]).map((line) => [lineText(line), line.source?.text ?? null]);

      expect(told(choice(amoral))).toEqual([['chooses the top option of Earth in Ruins', 'Amoral']]);
      expect(told(choice())).toEqual([['chooses the top option of Earth in Ruins', null]]);
    });

    it('shows a Change of Plans played after its pass among its interrupt cards, not among what it did', () => {
      const lines = linesOf([
        scope(30, 'ResolveCrisisCardEvent', null, started('UNIDENTIFIED_SHIP')),
        scope(31, 'DetermineSkillCheckResultEvent', null, result('PASS')),
        scope(32, 'CloseInterruptWindowEvent', null, played(2, CHANGE_OF_PLANS_3), shown({ kind: 'DeckFact.CardsDiscarded', deck: 'LEADERSHIP', cards: [CHANGE_OF_PLANS_3] }), shown({ kind: 'SkillCheckFact.PassResultReplaced' })),
        scope(33, 'ResolveSkillCheckResultEvent', null),
        ended(),
      ]);
      const check = lines[0].check!;

      expect(check.interrupts).toEqual([{ player: 2, character: null, cards: [CHANGE_OF_PLANS_3] }]);
      const window = lines.filter((line) => line.entry.kind === 'ScopeLog' && line.entry.event === 'CloseInterruptWindowEvent');
      expect(window.length).toBeGreaterThan(0);
      expect(window.every((line) => line.checkPart === undefined)).toBe(true);
      expect(partsText(check.outcome!)).toBe('passes, the pass is replaced');
      expect(check.over).toBe(true);
    });

    it('shows under its overview what it did to the game, before its result too, and not how it ran', () => {
      const hidden = (fact: string, deck: string, count: number) => ({ kind: 'Hidden', fact, playerNumber: null, otherPlayerNumber: null, deck, pile: null, skillCheckPile: null, count }) as unknown as FactProjection;
      const raider = (shipId: number) => shown({ kind: 'ShipFact.ShipMoved', shipId, from: 'CYLON_SUPPLY', to: 'GALACTICA_SPACE', location: 'GALACTICA_SPACE_7_8' });
      const lines = linesOf([
        scope(40, 'ResolveCrisisCardEvent', null, started('UNIDENTIFIED_SHIP')),
        scope(41, 'PlayCardsIntoSkillCheckEvent', null, shown({ kind: 'PlayerFact.CardsLost', playerNumber: 1, cards: [LAUNCH_SCOUT_2] }), placed('CARDS', LAUNCH_SCOUT_2)),
        scope(42, 'PlayFromDestinyDeckEvent', null, hidden('DeckFact.CardsAddedOnTop', 'DESTINY', 2), hidden('DeckFact.DeckShuffled', 'DESTINY', 12)),
        scope(43, 'ShuffleAndDivideCardsEvent', null, placed('MATCHING', LAUNCH_SCOUT_2), shown({ kind: 'SkillCheckFact.CardsDivided' })),
        scope(44, 'DrawAndResolveRecklessCardsEvent', null, hidden('DeckFact.CardsDrawn', 'TREACHERY', 1)),
        scope(45, 'ResolveSkillCheckAbilityEvent', null, shown({ kind: 'SkillCheckFact.AbilityResolved', type: 'DRADIS_CONTACT' })),
        scope(46, 'DradisContactEvent', null, raider(1015), raider(1014)),
        scope(47, 'TrustInstinctsEvent', null, hidden('DeckFact.CardsDrawn', 'DESTINY', 1), placed('NON_MATCHING', RED_TAPE_0)),
        scope(48, 'ABetterMachineEvent', null, hidden('DeckFact.CardsDrawn', 'TREACHERY', 2), hidden('DeckFact.CardsAddedOnTop', 'DESTINY', 2), hidden('DeckFact.DeckShuffled', 'DESTINY', 12)),
        { kind: 'ChoiceLog', scopeId: 49, chooser: 2, option: null, at: null } as unknown as LogEntry,
        scope(50, 'SendToBrigEvent', null, shown({ kind: 'PlayerFact.CharacterMoved', character: 'GAIUS_BALTAR', to: 'BRIG' })),
        scope(51, 'DetermineNextAdmiralEvent', null, shown({ kind: 'TitleFact.AdmiralAssigned', character: 'SAUL_TIGH' })),
        scope(52, 'TotalSkillCheckStrengthEvent', null, shown({ kind: 'SkillCheckFact.TotalStrengthDetermined', totalStrength: 2 })),
        scope(53, 'DetermineSkillCheckResultEvent', null, result('FAIL')),
        scope(54, 'ResolveSkillCheckResultEvent', null),
        scope(55, 'LoseResourceEvent', null, shown({ kind: 'BoardFact.ResourceDecreased', resource: 'MORALE', amount: 1 })),
        ended([LAUNCH_SCOUT_2], [RED_TAPE_0]),
      ]);
      const effects = lines.filter((line) => line.checkPart === 'effect');

      expect(effects.map((line) => (line.entry.kind === 'ScopeLog' ? line.entry.event : line.entry.kind))).toEqual([
        'DradisContactEvent',
        'ABetterMachineEvent',
        'SendToBrigEvent',
        'DetermineNextAdmiralEvent',
        'LoseResourceEvent',
      ]);
      expect(lineText(effects[1])).toBe('2 Treachery cards are shuffled into the Destiny deck');
    });

    it('says that an ability takes effect, whoever picked it, and names it in what it does after its card left the check', () => {
      const IRON_WILL_0 = { type: 'IRON_WILL', value: 0 } as unknown as SkillCard;
      const QUICK_THINKING_0 = { type: 'QUICK_THINKING', value: 0 } as unknown as SkillCard;
      const morale = shown({ kind: 'BoardFact.ResourceDecreased', resource: 'MORALE', amount: 1 });
      const ability = (scopeId: number, type: string) =>
        ({ ...scope(scopeId, 'ResolveSkillCheckAbilityEvent', null, shown({ kind: 'SkillCheckFact.AbilityResolved', type })), details: { kind: 'ResolveSkillCheckAbilityEvent', type } }) as unknown as LogEntry;
      const resolved = { kind: 'Single', event: { kind: 'ResolveSkillCheckAbilityEvent', type: 'IRON_WILL' } };
      const check = (...prevented: FactProjection[]) =>
        linesOf([
          scope(60, 'ResolveCrisisCardEvent', null, started('UNIDENTIFIED_SHIP')),
          scope(61, 'ShuffleAndDivideCardsEvent', null, placed('NON_MATCHING', IRON_WILL_0, QUICK_THINKING_0), shown({ kind: 'SkillCheckFact.CardsDivided' })),
          { kind: 'ChoiceLog', scopeId: 62, chooser: 2, option: resolved, at: null } as unknown as LogEntry,
          { ...ability(63, 'IRON_WILL'), parentId: 62 } as LogEntry,
          ability(64, 'QUICK_THINKING'),
          scope(65, 'QuickThinkingEvent', null, removed(IRON_WILL_0)),
          scope(66, 'DetermineSkillCheckResultEvent', null, result('FAIL'), ...prevented),
          scope(67, 'IronWillEvent', null, morale),
          scope(68, 'ResolveSkillCheckResultEvent', null),
          { ...scope(69, 'LoseResourceEvent', null, morale), parentId: 68 } as LogEntry,
          ended([], [QUICK_THINKING_0]),
        ]);
      const lines = check();

      expect(lines.filter((line) => line.entry.kind === 'ScopeLog' && line.entry.event === 'ResolveSkillCheckAbilityEvent').map((line) => [line.actor, lineText(line)])).toEqual([
        [null, 'Iron Will takes effect'],
        [null, 'Quick Thinking takes effect'],
      ]);
      expect(lines.filter((line) => line.checkPart === 'effect' && lineText(line).startsWith('The fleet')).map((line) => [lineText(line), line.source?.text])).toEqual([
        ['The fleet loses 1 morale', 'Iron Will'],
        ['The fleet loses 1 morale', 'Unidentified Ship'],
      ]);
      const prevented = check(shown({ kind: 'SkillCheckFact.FailResultPrevented' }));
      expect(prevented.map(lineText)).toContain('Iron Will prevents the fail result');
      expect(partsText(prevented[0].check!.outcome!)).toBe('fails, the fail is prevented by Iron Will');
    });

    it('says who takes a card out with "Quick Thinking", and nothing when he takes none', () => {
      const turn = scope(60, 'StartTurnEvent', null, shown({ kind: 'GameFact.TurnStarted', turn: 1 }));
      const thinks = (cardToRemove: SkillCard | null, ...facts: FactProjection[]) =>
        linesOf([turn, { ...scope(61, 'QuickThinkingEvent', null, ...facts), details: { kind: 'QuickThinkingEvent', cardToRemove } } as unknown as LogEntry])
          .filter((line) => line.entry.kind === 'ScopeLog' && line.entry.event === 'QuickThinkingEvent')
          .map((line) => [line.actor, lineText(line)]);

      expect(thinks(LAUNCH_SCOUT_2, removed(LAUNCH_SCOUT_2))).toEqual([[1, 'takes Launch Scout 2 out of the skill check with Quick Thinking']]);
      expect(thinks(null)).toEqual([]);
    });

    it('leaves "Inspirational Leader", which holds for the whole check, out of what the check did to the game', () => {
      const lines = linesOf([
        scope(60, 'ResolveCrisisCardEvent', null, started('UNIDENTIFIED_SHIP')),
        scope(61, 'ResolveCardsBeforeSkillCheckEvent', null, shown({ kind: 'PlayerFact.AbilityUsed', playerNumber: 1, ability: 'INSPIRATIONAL_LEADER' })),
      ]);

      expect(lines.map((line) => [lineText(line), line.checkPart]).at(-1)).toEqual(['counts Skill Cards of strength 1 as positive', undefined]);
    });

    it('says the Treachery cards a Reckless card draws into it are drawn for Reckless', () => {
      const drawn = { kind: 'Hidden', fact: 'DeckFact.CardsDrawn', playerNumber: null, otherPlayerNumber: null, deck: 'TREACHERY', pile: null, skillCheckPile: null, count: 1 } as unknown as FactProjection;
      const discarded = (card: SkillCard) => shown({ kind: 'DeckFact.CardsDiscarded', deck: 'TREACHERY', cards: [card] });
      const lines = linesOf([
        scope(70, 'ResolveCrisisCardEvent', null, started('UNIDENTIFIED_SHIP')),
        scope(71, 'DrawAndResolveRecklessCardsEvent', null, drawn, discarded(RED_TAPE_0), drawn, discarded({ type: 'BAIT', value: 1 } as unknown as SkillCard)),
      ]).filter((line) => line.entry.kind === 'ScopeLog' && line.entry.event === 'DrawAndResolveRecklessCardsEvent');

      expect(lines.map((line) => [lineText(line), line.source?.text])).toEqual([
        ['Red Tape 0 is drawn from the Treachery deck and discarded', 'Reckless'],
        ['Bait 1 is drawn from the Treachery deck and discarded', 'Reckless'],
      ]);
    });

    it('counts who put how many cards in face down, by the hand they leave, the Destiny cards by nobody and the shown ones apart', () => {
      const hidden = (fact: string, rest: Record<string, unknown>) =>
        ({ kind: 'Hidden', fact, playerNumber: null, otherPlayerNumber: null, deck: null, pile: null, skillCheckPile: null, count: 1, ...rest }) as unknown as FactProjection;
      const lost = (playerNumber: number, ...cards: SkillCard[]) => shown({ kind: 'PlayerFact.CardsLost', playerNumber, pile: 'SKILL', cards });
      const [line] = linesOf([
        scope(60, 'ResolveCrisisCardEvent', null, started('UNIDENTIFIED_SHIP')),
        scope(61, 'PlayFromDestinyDeckEvent', null, hidden('DeckFact.CardsDrawn', { deck: 'DESTINY', count: 2 }), hidden('SkillCheckFact.CardsPlaced', { skillCheckPile: 'CARDS', count: 2 })),
        // another player's cards, which the viewer only counts
        scope(62, 'PlayCardsIntoSkillCheckEvent', null, hidden('PlayerFact.CardsLost', { playerNumber: 2, pile: 'SKILL', count: 3 }), hidden('SkillCheckFact.CardsPlaced', { skillCheckPile: 'CARDS', count: 3 })),
        scope(63, 'PlayCardsIntoSkillCheckEvent', null, lost(1, LAUNCH_SCOUT_2), placed('CARDS', LAUNCH_SCOUT_2)),
        // "Investigative Committee": one of the two shown
        scope(64, 'PlayCardsIntoSkillCheckEvent', null, shown({ kind: 'SkillCheckFact.CardsShown', playerNumber: 3, cards: [GUTS_2] }), lost(3, GUTS_2, RED_TAPE_0), placed('CARDS', GUTS_2, RED_TAPE_0)),
      ]).filter((one) => one.check);

      expect(line.check!.faceDown).toEqual([
        { player: null, character: null, count: 2 },
        { player: 2, character: null, count: 3 },
        { player: 1, character: null, count: 1 },
        { player: 3, character: null, count: 1 },
      ]);
    });

    it('gives the face-down cards by who put them in as far as their count holds them, nobody first, the rest by nobody', () => {
      const placed = [
        { player: null, character: null, count: 2 },
        { player: 2, character: null, count: 3 },
        { player: 1, character: null, count: 1 },
        { player: 2, character: null, count: 1 },
      ];

      expect(faceDownBy(placed, 7)).toEqual([
        { player: null, character: null, count: 2 },
        { player: 2, character: null, count: 4 },
        { player: 1, character: null, count: 1 },
      ]);
      // the table shows the check before player 1's cards went in
      expect(faceDownBy(placed, 5).map((one) => [one.player, one.count])).toEqual([[null, 2], [2, 3]]);
      // the log doesn't know some of them
      expect(faceDownBy(placed.slice(1, 2), 5).map((one) => [one.player, one.count])).toEqual([[null, 2], [2, 3]]);
    });

    it('has a line for a player who puts no cards in, to whoever sees his answer or not, among the lines of how it ran', () => {
      const pass = (scopeId: number, playerNumber: number, seen: boolean) =>
        ({ ...scope(scopeId, 'PlayCardsIntoSkillCheckEvent', null), actor: playerNumber, details: seen ? { kind: 'PlayCardsIntoSkillCheckEvent', playerNumber, skillCards: [] } : null }) as LogEntry;
      const lines = linesOf([
        scope(60, 'ResolveCrisisCardEvent', null, started('UNIDENTIFIED_SHIP')),
        pass(61, 1, true),
        pass(62, 2, false),
        scope(63, 'PlayCardsIntoSkillCheckEvent', null, shown({ kind: 'PlayerFact.CardsLost', playerNumber: 1, cards: [LAUNCH_SCOUT_2] }), placed('CARDS', LAUNCH_SCOUT_2)),
      ]);
      const played = lines.filter((line) => line.entry.kind === 'ScopeLog' && line.entry.event === 'PlayCardsIntoSkillCheckEvent');

      expect(played.map((line) => [line.actor, lineText(line)])).toEqual([
        [1, 'puts no cards into the skill check'],
        [2, 'puts no cards into the skill check'],
        // his own card, which he sees, by its name
        [1, 'puts 1 card into the skill check: Launch Scout 2'],
      ]);
      expect(played.every((line) => line.check !== undefined && line.checkPart === undefined)).toBe(true);
    });
  });

  describe('the Destiny deck rebuilt once a draw empties it', () => {
    const hidden = (fact: string, deck: string | null, count: number, skillCheckPile: string | null = null) =>
      ({ kind: 'Hidden', fact, playerNumber: null, otherPlayerNumber: null, deck, pile: null, skillCheckPile, count }) as unknown as FactProjection;
    const drawn = (deck: string, count = 1) => hidden('DeckFact.CardsDrawn', deck, count);
    const onTop = (count: number) => hidden('DeckFact.CardsAddedOnTop', 'DESTINY', count);
    const shuffled = (deck: string, count: number) => hidden('DeckFact.DeckShuffled', deck, count);
    // as SkillCheckOps.createDestinyDeck records it: 2 cards of each Skill Card deck drawn at once and put on top of the
    // Destiny deck, then its shuffle
    const COLORS = ['POLITICS', 'LEADERSHIP', 'TACTICS', 'PILOTING', 'ENGINEERING', 'TREACHERY'];
    const rebuild = [...COLORS.flatMap((color) => [drawn(color, 2), onTop(2)]), shuffled('DESTINY', 12)];
    const intoCheck = hidden('SkillCheckFact.CardsPlaced', null, 2, 'CARDS');
    const linesOf = (...entries: LogEntry[]) => logStory(entries, CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));
    const destinyPlay = (...facts: FactProjection[]) => linesOf(scope(1, 'PlayFromDestinyDeckEvent', null, ...facts)).map(lineText);

    it('is one line after the Destiny cards that go into the skill check', () => {
      expect(destinyPlay(drawn('DESTINY', 2), ...rebuild, intoCheck)).toEqual(['2 Destiny cards go into the skill check', 'The Destiny deck is rebuilt']);
    });

    it('is one line also between the two Destiny cards', () => {
      expect(destinyPlay(drawn('DESTINY'), ...rebuild, drawn('DESTINY'), intoCheck)).toEqual(['2 Destiny cards go into the skill check', 'The Destiny deck is rebuilt']);
    });

    it('still tells a Skill Card deck reshuffled to build it', () => {
      const politicsRunsOut = [drawn('POLITICS'), shuffled('POLITICS', 20), drawn('POLITICS'), onTop(2), ...rebuild.slice(2)];
      expect(destinyPlay(drawn('DESTINY', 2), ...politicsRunsOut, intoCheck)).toEqual([
        '2 Destiny cards go into the skill check',
        'The Destiny deck is rebuilt',
        'The Politics deck is shuffled',
      ]);
    });

    it('takes in the shuffle of the deck a discard emptied', () => {
      const discard = [shown({ kind: 'DeckFact.CardsDiscarded', deck: 'POLITICS', cards: [POLITICS_2] }), shuffled('DESTINY', 0), ...rebuild];
      const sentences = factSentences(discard, CONTEXT).map((one) => partsText(one.parts));

      expect(sentences).toContain('The Destiny deck is rebuilt');
      expect(sentences.filter((text) => text.includes('shuffled'))).toEqual([]);
    });

    it('has no line when the setup builds it', () => {
      const lines = linesOf({ ...scope(1, 'CreateDestinyDeckEvent', null, ...rebuild), details: { kind: 'CreateDestinyDeckEvent' } } as LogEntry);

      expect(lines).toEqual([]);
    });

    it('is not Treachery cards shuffled into a deck that still holds cards', () => {
      const shuffledIn = factSentences([drawn('TREACHERY', 2), onTop(2), shuffled('DESTINY', 12)], CONTEXT).map((one) => partsText(one.parts));
      expect(shuffledIn).not.toContain('The Destiny deck is rebuilt');
    });
  });

  describe('a resource the fleet gains or loses', () => {
    const event = (scopeId: number, parentId: number, details: Record<string, unknown>, ...facts: FactProjection[]) =>
      ({ ...scope(scopeId, String(details.kind), null, ...facts), parentId, details }) as unknown as LogEntry;
    const loses = (resource: string) => shown({ kind: 'BoardFact.ResourceDecreased', resource, amount: 1 });
    const gains = (resource: string) => shown({ kind: 'BoardFact.ResourceIncreased', resource, amount: 1 });
    const causes = (...entries: LogEntry[]) =>
      logStory(entries, CONTEXT)
        .flatMap((turn) => turn.steps.flatMap((step) => step.lines))
        .filter((line) => /^The fleet (gains|loses)/.test(lineText(line)))
        .map((line) => line.source?.text ?? null);
    const loss = (scopeId: number, parentId: number) => event(scopeId, parentId, { kind: 'LoseResourceEvent', resource: 'FOOD', amount: 1 }, loses('FOOD'));

    it('says the nearest card, ability or location it came from', () => {
      const crisis = event(1, 0, { kind: 'ChooseCrisisSectionEvent', playerNumber: 1, card: 'FOOD_SHORTAGE', section: 'TOP' });

      expect(causes(crisis, event(2, 1, { kind: 'ResolveCrisisRollEvent', card: 'FOOD_SHORTAGE', section: 'TOP' }), loss(3, 2))).toEqual(['Food Shortage']);
      expect(causes(crisis, event(2, 1, { kind: 'StateOfEmergencyEvent', playerNumber: 1, card: { type: 'STATE_OF_EMERGENCY', value: 6 } }), loss(3, 2))).toEqual(['State of Emergency']);
      expect(causes(event(1, 0, { kind: 'AuthorizationOfBrutalForceEvent', playerNumber: 1, shipIds: [] }), event(2, 1, { kind: 'AuthorizationOfBrutalForceResultEvent' }), loss(3, 2))).toEqual([
        'Authorization of Brutal Force',
      ]);
      expect(causes(event(1, 0, { kind: 'FTLControlEvent', playerNumber: 1 }), event(2, 1, { kind: 'FTLControlResultEvent' }, loses('POPULATION')))).toEqual(['FTL Control']);
    });

    it('says the ship destroyed, the damage or the execution that cost it, whatever it came from', () => {
      const crisis = event(1, 0, { kind: 'ChooseCrisisSectionEvent', playerNumber: 1, card: 'FOOD_SHORTAGE', section: 'TOP' });
      const destroyed = shown({ kind: 'ShipFact.ShipMoved', shipId: 2001, from: 'GALACTICA_SPACE', to: 'REMOVED', location: null });
      const token = shown({ kind: 'DeckFact.CardsRemovedFromGame', deck: 'GALACTICA_DAMAGE', cards: ['FUEL'] });

      expect(causes(crisis, event(2, 1, { kind: 'LeaveNewCapricaEvent' }, destroyed, loses('POPULATION')))).toEqual(['Civilian ship']);
      expect(causes(crisis, event(2, 1, { kind: 'DamageGalacticaEvent' }, loses('FUEL'), token))).toEqual(['Galactica damage']);
      expect(causes(crisis, event(2, 1, { kind: 'ExecuteEvent', playerNumber: 2 }, loses('MORALE')))).toEqual(['Execution']);
    });

    it('says what a civilian ship destroyed cost on its line, or that it cost nothing', () => {
      const ship = (id: number, fuel: number, population: number) => ({ id, type: 'CIVILIAN', location: null, pilot: null, damage: [], cargo: { fuel, morale: 0, population } });
      const table = { ...tableContext({ destroyedShips: [ship(2001, 0, 0), ship(2002, 0, 1), ship(2003, 0, 0)] } as unknown as GameProjection, false, null), ...CONTEXT };
      const destroyed = (shipId: number, from = 'GALACTICA_SPACE') => shown({ kind: 'ShipFact.ShipMoved', shipId, from, to: 'REMOVED', location: null });
      const told = (...entries: LogEntry[]) =>
        logStory(entries, table)
          .flatMap((turn) => turn.steps.flatMap((step) => step.lines))
          .map((line) => [line.actor, lineText(line), line.source?.text ?? null]);
      const destroy = { kind: 'DestroyCivilianShipEvent', shipId: 2001, escortOffered: false };
      const chosen = { kind: 'ChoiceLog', scopeId: 1, chooser: 2, option: { kind: 'Single', event: destroy }, at: null } as unknown as LogEntry;

      expect(told(event(2, 1, destroy, destroyed(2001)))).toEqual([[null, 'Civilian ship is destroyed: the fleet loses nothing', null]]);
      expect(told(event(2, 1, { ...destroy, shipId: 2002 }, destroyed(2002), loses('POPULATION')))).toEqual([[null, 'Civilian ship is destroyed: the fleet loses 1 population', null]]);
      expect(told(chosen, event(2, 1, destroy, destroyed(2001)))).toEqual([[2, 'destroys Civilian ship: the fleet loses nothing', null]]);
      // one ship per scope, drawn from the deck
      expect(
        told(
          event(2, 1, { kind: 'DrawAndDestroyCivilianShipsEvent', count: 2 }, destroyed(2001, 'CIVILIAN_DECK')),
          event(3, 2, { kind: 'DrawAndDestroyCivilianShipsEvent', count: 1 }, destroyed(2002, 'CIVILIAN_DECK'), loses('POPULATION')),
        ),
      ).toEqual([
        [null, 'Civilian ship is drawn and destroyed: the fleet loses nothing', null],
        [null, 'Civilian ship is drawn and destroyed: the fleet loses 1 population', null],
      ]);
      // every ship of the New Caprica board's stacks in one scope
      expect(
        told(event(2, 1, { kind: 'LeaveNewCapricaEvent' }, destroyed(2001, 'LOCKED_CIVILIAN_SHIPS'), destroyed(2002, 'LOCKED_CIVILIAN_SHIPS'), loses('POPULATION'), destroyed(2003, 'PREPARED_CIVILIAN_SHIPS'))).slice(1),
      ).toEqual([[null, 'The fleet loses 1 population', 'Civilian ship']]);
      expect(told(event(2, 1, { kind: 'LeaveNewCapricaEvent' }, destroyed(2001, 'LOCKED_CIVILIAN_SHIPS'), destroyed(2003, 'PREPARED_CIVILIAN_SHIPS'))).slice(1)).toEqual([
        [null, 'The fleet loses nothing', 'Civilian ship'],
      ]);
    });

    it('says the card a gain came from, not the viper destroyed for it nor what an interrupt card answers', () => {
      const viper = shown({ kind: 'ShipFact.ShipMoved', shipId: 1, from: 'RESERVES', to: 'REMOVED', location: null });
      const gasGiant = event(1, 0, { kind: 'ResolveDestinationCardEvent', card: 'GAS_GIANT' });
      const morale = event(3, 2, { kind: 'GainResourceEvent', resource: 'MORALE', amount: 1 }, gains('MORALE'));

      expect(causes(event(1, 0, { kind: 'FeedThePeopleEvent', playerNumber: 1 }), event(2, 1, { kind: 'GainResourceEvent', resource: 'FOOD', amount: 1 }, gains('FOOD')))).toEqual(['Feed the People']);
      expect(causes(gasGiant, event(2, 1, { kind: 'GasGiantEvent', playerNumber: 1, viperId: 1 }, viper, gains('FUEL')))).toEqual(['Gas Giant']);
      expect(causes(event(1, 0, { kind: 'ArmoryEvent', playerNumber: 1 }), event(2, 1, { kind: 'MajorVictoryResultEvent' }), morale)).toEqual(['Major Victory']);
    });

    it('says nothing when nothing in its turn names it', () => {
      const lastTurn = event(1, 0, { kind: 'ResolveDestinationCardEvent', card: 'DEEP_SPACE' });

      expect(causes(lastTurn, event(2, 1, { kind: 'StartTurnEvent' }), loss(3, 2))).toEqual([null]);
    });
  });

  describe('lines told together', () => {
    const event = (scopeId: number, parentId: number, details: Record<string, unknown>, ...facts: FactProjection[]) =>
      ({ ...scope(scopeId, String(details.kind), null, ...facts), parentId, details }) as unknown as LogEntry;
    const at = (id: number, type: string) => ({ id, type, location: null, pilot: null, damage: [], cargo: null });
    const table = {
      ...tableContext({ galactica: { ships: [at(1001, 'BASESTAR'), at(1016, 'RAIDER'), at(1017, 'RAIDER'), at(1018, 'RAIDER'), at(2001, 'CIVILIAN'), at(7, 'VIPER')] } } as unknown as GameProjection, false, null),
      ...CONTEXT,
    };
    const linesOf = (...entries: LogEntry[]) => logStory(entries, table).flatMap((turn) => turn.steps.flatMap((step) => step.lines));
    const told = (...entries: LogEntry[]) => linesOf(...entries).map((line) => [line.actor, lineText(line)]);
    const choice = (scopeId: number, chooser: number, option: unknown = null) => ({ kind: 'ChoiceLog', scopeId, chooser, option, at: null }) as unknown as LogEntry;
    const window = (scopeId: number) => scope(scopeId, 'OpenInterruptWindowEvent', null);
    const factsIn = (entries: LogEntry[]) => entries.flatMap((entry) => (entry.kind === 'ScopeLog' ? (entry.facts ?? []) : []));

    describe('raiders that activate', () => {
      const area = event(1, 0, { kind: 'ActivateRaiderAreaEvent', area: 'GALACTICA_SPACE_4', raiderShipIds: [1016] });
      const raider = event(2, 1, { kind: 'ActivateRaiderEvent', raiderId: 1016 });
      const attack = event(3, 2, { kind: 'AttackGalacticaEvent', cylonShipId: 1016 });

      it('leaves out the area where what they do follows', () => {
        const lines = told(area, raider, attack);
        expect(lines).toHaveLength(1);
        expect(lines[0][1]).toMatch(/attacks Galactica/);
      });

      it('keeps the area a player is asked about', () => {
        expect(told(area, raider, choice(2, 2), attack).map(([, text]) => text)[0]).toBe('The raiders at Space 4 activate');
      });
    });

    describe('the Cylon fleet', () => {
      const advanced = shown({ kind: 'BoardFact.PursuitAdvanced' });
      const arrives = (shipId: number, location: string) => shown({ kind: 'ShipFact.ShipMoved', shipId, from: 'CYLON_FLEET_SPACE', to: 'GALACTICA_SPACE', location });
      const placed = event(1, 0, { kind: 'PlaceShipOnCylonFleetBoardResultEvent' }, shown({ kind: 'ShipFact.ShipMoved', shipId: 1016, from: 'CYLON_SUPPLY', to: 'CYLON_FLEET_SPACE', location: 'CYLON_FLEET_SPACE_3' }));

      it('arrives in one line, by the space of each ship', () => {
        const facts = [advanced, shown({ kind: 'BoardFact.PursuitReset' }), arrives(1001, 'GALACTICA_SPACE_1'), arrives(1016, 'GALACTICA_SPACE_4'), arrives(1017, 'GALACTICA_SPACE_4')];
        const lines = linesOf(event(1, 0, { kind: 'AdvancePursuitTrackEvent' }, ...facts));

        expect(lines.map((line) => [line.actor, lineText(line)])).toEqual([[null, 'The Cylon fleet arrives: Basestar at Space 1 and 2 raiders at Space 4']]);
        expect(lines[0].told).toEqual(facts);
      });

      it('gets a ship and comes closer in one line, but not across an interrupt window', () => {
        const pursuit = event(3, 0, { kind: 'AdvancePursuitTrackEvent' }, advanced);

        expect(told(placed, pursuit)).toEqual([[null, 'Raider goes to Cylon Fleet space 3, and the Cylon pursuit advances']]);
        expect(told(placed, window(2), pursuit)).toHaveLength(2);
      });
    });

    describe('what several players get at once', () => {
      const deal = (scopeId: number, playerNumber: number, ...cards: string[]) =>
        event(scopeId, 0, { kind: 'DealLoyaltyCardsEvent', playerNumber, count: Math.max(cards.length, 1) }, cards.length > 0
          ? shown({ kind: 'PlayerFact.CardsGained', playerNumber, pile: 'LOYALTY', cards })
          : ({ kind: 'Hidden', fact: 'PlayerFact.CardsGained', playerNumber, pile: 'LOYALTY', count: 1 } as unknown as FactProjection));

      it('says it once, with the cards the viewer sees and the count of the others', () => {
        const entries = [deal(1, 1), deal(2, 2, 'YOU_ARE_NOT_A_CYLON'), deal(3, 3)];
        const lines = linesOf(...entries);

        expect(lines.map((line) => [line.actor, lineText(line)])).toEqual([[null, 'Player 1, Player 2 (You Are Not a Cylon) and Player 3 are dealt 1 Loyalty Card each']]);
        expect(lines[0].told).toEqual(factsIn(entries));
      });

      it('tells apart the counts', () => {
        expect(told(deal(1, 1), deal(2, 2, 'YOU_ARE_NOT_A_CYLON', 'YOU_ARE_NOT_A_CYLON'))[0][1]).toBe('Player 1 is dealt 1 Loyalty Card, and Player 2 (You Are Not a Cylon and You Are Not a Cylon) 2');
      });

      it("keeps apart what an answer or a window parts, and one player's own", () => {
        const deals = (...entries: LogEntry[]) => told(...entries).filter(([, text]) => /dealt/.test(String(text)));
        expect(deals(deal(1, 1), choice(1, 2), deal(2, 2))).toHaveLength(2);
        expect(deals(deal(1, 1), window(2), deal(3, 2))).toHaveLength(2);
        expect(deals(deal(1, 1), deal(2, 1))).toHaveLength(2);
      });
    });

    describe('a jump', () => {
      const reached = (scopeId: number, parentId: number, card: string) => event(scopeId, parentId, { kind: 'ResolveDestinationCardEvent', card }, shown({ kind: 'GameFact.DestinationReached', card, distance: 2 }));

      it('says the destination chosen as the fleet reaches it', () => {
        const picks = event(2, 1, { kind: 'ChooseDestinationEvent', playerNumber: 2, chosen: 'ICY_MOON', others: ['DEEP_SPACE'] });
        const lines = told(picks, reached(3, 2, 'ICY_MOON'));

        expect(lines).toHaveLength(1);
        expect(lines[0][0]).toBe(2);
        expect(lines[0][1]).toMatch(/^takes the fleet to Icy Moon/);
        expect(told(picks, window(3), reached(4, 2, 'ICY_MOON'))).toHaveLength(2);
      });

      it('takes the ships off the board in one line, and says nothing of the track that starts over', () => {
        const back = (shipId: number, from: string, to: string) => shown({ kind: 'ShipFact.ShipMoved', shipId, from, to, location: null });
        const lines = told(
          event(1, 0, { kind: 'ReturnVipersToReservesEvent' }, back(7, 'GALACTICA_SPACE', 'RESERVES')),
          event(2, 0, { kind: 'MoveCylonShipsToFleetBoardEvent' }, back(1016, 'GALACTICA_SPACE', 'CYLON_FLEET_SPACE')),
          event(3, 0, { kind: 'ResetJumpPreparationEvent' }, shown({ kind: 'BoardFact.JumpPreparationReset' })),
        );

        expect(lines).toEqual([[null, 'The vipers return to the Reserves, and the Cylon ships move to the Cylon Fleet board']]);
      });
    });

    describe('a send', () => {
      const select = (scopeId: number, playerNumber: number, character: string) => scope(scopeId, 'SelectCharacterEvent', null, shown({ kind: 'PlayerFact.CharacterSelected', playerNumber, character }));
      const moved = (to: string) => shown({ kind: 'PlayerFact.CharacterMoved', character: 'TOM_ZAREK', to });
      const lost = event(5, 4, { kind: 'DiscardRandomSkillCardsEvent', playerNumber: 2, count: 1 }, { kind: 'Hidden', fact: 'PlayerFact.CardsLost', playerNumber: 2, pile: 'SKILL', count: 1 } as unknown as FactProjection);
      const sends = (kind: string, card: string, event_: string, to: string, ...between: LogEntry[]) => {
        const said = event(4, 0, { kind, playerNumber: 1, targetPlayerNumber: 2, ...(card ? { card } : {}) });
        return linesOf(select(1, 2, 'TOM_ZAREK'), select(2, 1, 'LAURA_ROSLIN'), said, ...between, event(6, 4, { kind: event_, targetPlayerNumber: 2, location: null }, moved(to))).slice(2);
      };

      it.each([
        ['CylonPowerSendToBrigEvent', 'SendToBrigEvent', 'BRIG', 'Brig'],
        ['CylonPowerSendToSickbayEvent', 'SendToSickbayEvent', 'SICKBAY', 'Sickbay'],
      ])('is told once: %s', (kind, sent, to, place) => {
        const lines = sends(kind, '', sent, to);

        expect(lines).toHaveLength(1);
        expect(lines[0].actor).toBe(1);
        expect(lineText(lines[0])).toContain(place);
        expect(lines[0].told).toEqual([moved(to)]);
      });

      it('is told once after what came between, whose lines the move then follows', () => {
        const lines = sends('CylonPowerSendToSickbayEvent', '', 'SendToSickbayEvent', 'SICKBAY', lost);

        expect(lines.map((line) => line.actor)).toEqual([1, 2]);
        expect(lines.flatMap((line) => line.told)).not.toContainEqual(moved('SICKBAY'));
      });

      it('says where he went when that is elsewhere than said', () => {
        expect(sends('CylonPowerSendToSickbayEvent', '', 'SendToSickbayEvent', 'MEDICAL_CENTER')).toHaveLength(2);
      });
    });

    it('says what a choice costs and brings the fleet on the line of the choice', () => {
      const change = (kind: string, resource: string) => ({ kind, resource, amount: 1 });
      const loses = change('LoseResourceEvent', 'MORALE');
      const gains = change('GainResourceEvent', 'FUEL');
      const picks = (...events: Record<string, unknown>[]) => choice(1, 2, { kind: 'AllOf', followups: events.map((one) => ({ kind: 'Single', event: one })) });
      const convoy = event(1, 0, { kind: 'ResolveDestinationCardEvent', card: 'A_CIVILIAN_CONVOY' });
      const lost = event(2, 1, loses, shown({ kind: 'BoardFact.ResourceDecreased', resource: 'MORALE', amount: 1 }));
      const gained = event(3, 1, gains, shown({ kind: 'BoardFact.ResourceIncreased', resource: 'FUEL', amount: 1 }));
      const after = (...entries: LogEntry[]) =>
        linesOf(convoy, ...entries)
          .filter((line) => line.entry !== convoy)
          .map((line) => [line.actor, lineText(line), line.source ? partsText([line.source]) : null, line.told.length]);

      expect(after(picks(loses, gains), lost, gained)).toEqual([[2, 'chooses: the fleet loses 1 morale and gains 1 fuel', 'A Civilian Convoy', 2]]);
      // nothing has come of it yet
      expect(after(picks(loses, gains))).toEqual([[2, 'chooses: The fleet loses 1 morale, then the fleet gains 1 fuel', null, 0]]);
      // another effect chosen with it has the line of the choice say them all
      expect(after(picks(loses, { kind: 'SendToSickbayEvent', targetPlayerNumber: 1 }), lost)).toHaveLength(2);
    });

    it('sums up what one cause costs the fleet, and tells apart two', () => {
      const loses = (scopeId: number, parentId: number, resource: string, amount = 1) =>
        event(scopeId, parentId, { kind: 'LoseResourceEvent', resource, amount }, shown({ kind: 'BoardFact.ResourceDecreased', resource, amount }));
      const crisis = (scopeId: number, card: string) => event(scopeId, 0, { kind: 'ChooseCrisisSectionEvent', playerNumber: 1, card, section: 'TOP' });

      expect(told(crisis(1, 'FOOD_SHORTAGE'), loses(2, 1, 'FOOD', 2), loses(3, 1, 'MORALE')).slice(1)).toEqual([[null, 'The fleet loses 2 food and 1 morale']]);
      expect(told(crisis(1, 'FOOD_SHORTAGE'), loses(2, 1, 'FOOD', 2), window(3), loses(4, 1, 'MORALE')).slice(1)).toHaveLength(2);
      expect(told(crisis(1, 'FOOD_SHORTAGE'), loses(2, 1, 'FOOD'), crisis(3, 'WITCH_HUNT'), loses(4, 3, 'MORALE'))).toHaveLength(4);
    });
  });

  it('names a card drawn as often as it was drawn', () => {
    const LEADERSHIP_1 = { type: 'EXECUTIVE_ORDER', value: 1 } as unknown as SkillCard;
    const drawn = [LEADERSHIP_1, LEADERSHIP_1, POLITICS_2];
    const draws = { ...scope(1, 'DrawSkillCardsEvent', null, shown({ kind: 'PlayerFact.CardsGained', playerNumber: 1, pile: 'SKILL', cards: drawn })), details: { kind: 'DrawSkillCardsEvent', playerNumber: 1, selection: { LEADERSHIP: 2, POLITICS: 1 }, drawLimit: null } };
    const [line] = logStory([draws as unknown as LogEntry], CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

    expect(lineText(line)).toBe('draws 2 Leadership and 1 Politics cards: Executive Order 1, Executive Order 1 and Consolidate Power 2');
  });

  describe('a hit and what comes of it', () => {
    const linesOf = (...entries: LogEntry[]) => logStory(entries, CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));
    const event = (scopeId: number, details: Record<string, unknown>, ...facts: FactProjection[]) => ({ ...scope(scopeId, String(details.kind), null, ...facts), details }) as unknown as LogEntry;
    const selected = (scopeId: number, playerNumber: number, character: string) => scope(scopeId, 'SelectCharacterEvent', null, shown({ kind: 'PlayerFact.CharacterSelected', playerNumber, character }));
    const after = (lines: ReturnType<typeof linesOf>, scopeId: number) => lines.filter((line) => line.entry.kind !== 'ScopeLog' || line.entry.scopeId >= scopeId);

    // the table as it stands once they were destroyed: back in the Cylon supply
    const inSupply = (id: number, type: string) => ({ id, type, location: null, pilot: null, damage: [], cargo: null });
    const supplied = (...ships: ReturnType<typeof inSupply>[]) => ({
      ...tableContext({ cylonSupply: { ships, centurions: 0 } } as unknown as GameProjection, false, null),
      ...CONTEXT,
    });

    it('tells a basestar the nuke destroys on a line of its own', () => {
      const nuke = (result: number, ...facts: FactProjection[]) =>
        logStory([event(1, { kind: 'NukeBasestarEvent', playerNumber: 1, basestarId: 1001, result }, ...facts)], supplied(inSupply(1001, 'BASESTAR')))
          .flatMap((turn) => turn.steps.flatMap((step) => step.lines))
          .map(lineText);
      const destroyed = shown({ kind: 'ShipFact.ShipMoved', shipId: 1001, from: 'GALACTICA_SPACE', to: 'CYLON_SUPPLY', location: null });

      expect(nuke(5, destroyed)).toEqual(['hits Basestar with the nuke', 'Basestar is destroyed']);
      // its damage tokens are lines of their own scopes
      expect(nuke(2)).toEqual(['hits Basestar with the nuke']);
    });

    it('tells the damage token that destroys a basestar before its destruction', () => {
      const facts = [
        shown({ kind: 'ShipFact.BasestarDamageAttached', shipId: 1001, card: 'CRITICAL_HIT' }),
        shown({ kind: 'ShipFact.BasestarDamageCleared', shipId: 1001 }),
        shown({ kind: 'DeckFact.CardsAddedOnTop', deck: 'BASESTAR_DAMAGE', cards: ['DISABLED_WEAPONS', 'CRITICAL_HIT'] }),
        shown({ kind: 'DeckFact.DeckShuffled', deck: 'BASESTAR_DAMAGE', order: null }),
        shown({ kind: 'ShipFact.ShipMoved', shipId: 1001, from: 'GALACTICA_SPACE', to: 'CYLON_SUPPLY', location: null }),
      ];
      const lines = logStory([event(1, { kind: 'DamageBasestarEvent', basestarId: 1001 }, ...facts)], supplied(inSupply(1001, 'BASESTAR')))
        .flatMap((turn) => turn.steps.flatMap((step) => step.lines))
        .map(lineText);

      expect(lines).toEqual(['Basestar suffers Critical Hit', 'Basestar is destroyed']);
    });

    it('tells a heavy raider that boards Galactica by its centurion alone', () => {
      const move = (shipId: number, from: string, to: string) => shown({ kind: 'ShipFact.ShipMoved', shipId, from, to, location: null });
      const table = supplied(inSupply(1020, 'HEAVY_RAIDER'), inSupply(1021, 'HEAVY_RAIDER'));
      const lines = (...entries: LogEntry[]) =>
        logStory(entries, table)
          .flatMap((turn) => turn.steps.flatMap((step) => step.lines))
          .map(lineText);
      const boarding = (scopeId: number, ...heavyRaiders: number[]) =>
        scope(scopeId, 'ActivateHeavyRaidersAndCenturionsEvent', null, ...heavyRaiders.flatMap((id) => [move(id, 'GALACTICA_SPACE', 'CYLON_SUPPLY'), move(id + 100, 'CENTURION_SUPPLY', 'BOARDING_PARTY')]));

      expect(lines(boarding(1, 1020))).toEqual(['Centurion boards Galactica']);
      expect(lines(boarding(1, 1020, 1021))).toEqual(['2 centurions board Galactica']);
      // destroyed by a viper, it is a line of its own
      expect(lines(event(1, { kind: 'AttackCylonShipResultEvent', humanFighterId: 3, cylonShipId: 1020 }, move(1020, 'GALACTICA_SPACE', 'CYLON_SUPPLY')))).toEqual(['Heavy Raider is destroyed']);
    });

    it('names a raider a viper destroyed by its type once it is back in the supply', () => {
      const activation = { launchShipType: null, launchLocation: null, humanFighterId: 3, moveLocation: null, attackCylonShipId: 1012, escortCivilianShipId: null };
      const attack = event(1, { kind: 'ActivateViperEvent', playerNumber: 1, activation });
      const destroyed = event(2, { kind: 'AttackCylonShipResultEvent', humanFighterId: 3, cylonShipId: 1012 }, shown({ kind: 'ShipFact.ShipMoved', shipId: 1012, from: 'GALACTICA_SPACE', to: 'CYLON_SUPPLY', location: null }));
      const viper = { id: 3, type: 'VIPER', location: 'GALACTICA_SPACE_2', pilot: null, damage: [], cargo: null };
      const table = {
        ...tableContext({ galactica: { ships: [viper] }, cylonSupply: { ships: [inSupply(1012, 'RAIDER')], centurions: 0 } } as unknown as GameProjection, false, null),
        ...CONTEXT,
      };
      const lines = logStory([attack, destroyed], table).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

      expect(lines.map(lineText)).toEqual(['attacks Raider with Viper', 'Raider is destroyed']);
    });

    it('names the space area a viper escorts a civilian ship from, which the table no longer shows', () => {
      const move = (shipId: number, from: string, to: string, location: string | null) => shown({ kind: 'ShipFact.ShipMoved', shipId, from, to, location });
      const activation = { launchShipType: null, launchLocation: null, humanFighterId: 3, moveLocation: null, attackCylonShipId: null, escortCivilianShipId: 2005 };
      const viper = { id: 3, type: 'VIPER', location: 'GALACTICA_SPACE_4', pilot: null, damage: [], cargo: null };
      const table = { ...tableContext({ galactica: { ships: [viper] } } as unknown as GameProjection, false, null), ...CONTEXT };
      const lines = logStory(
        [
          scope(1, 'PlaceCivilianShipsEvent', null, move(2005, 'CIVILIAN_DECK', 'GALACTICA_SPACE', 'GALACTICA_SPACE_3')),
          scope(2, 'MoveCivilianShipEvent', null, move(2005, 'GALACTICA_SPACE', 'GALACTICA_SPACE', 'GALACTICA_SPACE_4')),
          event(3, { kind: 'ActivateViperEvent', playerNumber: 1, activation }, move(2005, 'GALACTICA_SPACE', 'CIVILIAN_DECK', null)),
        ],
        table,
      ).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

      expect(after(lines, 3).map(lineText)).toEqual(['escorts Civilian ship from Space 4 with Viper']);
    });

    it('names the space area a ship moves from, and joins only ships that moved alike', () => {
      const move = (shipId: number, from: string, location: string) => shown({ kind: 'ShipFact.ShipMoved', shipId, from, to: 'GALACTICA_SPACE', location });
      const inSpace = (id: number, location: string) => ({ id, type: 'RAIDER', location, pilot: null, damage: [], cargo: null });
      const ships = [inSpace(1010, 'GALACTICA_SPACE_4'), inSpace(1011, 'GALACTICA_SPACE_4'), inSpace(1012, 'GALACTICA_SPACE_4')];
      const table = { ...tableContext({ galactica: { ships } } as unknown as GameProjection, false, null), ...CONTEXT };
      const lines = logStory(
        [
          scope(1, 'LaunchRaidersEvent', null, move(1010, 'CYLON_SUPPLY', 'GALACTICA_SPACE_3'), move(1011, 'CYLON_SUPPLY', 'GALACTICA_SPACE_3'), move(1012, 'CYLON_SUPPLY', 'GALACTICA_SPACE_2')),
          scope(2, 'ActivateRaidersEvent', null, move(1010, 'GALACTICA_SPACE', 'GALACTICA_SPACE_4'), move(1011, 'GALACTICA_SPACE', 'GALACTICA_SPACE_4'), move(1012, 'GALACTICA_SPACE', 'GALACTICA_SPACE_4')),
        ],
        table,
      ).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

      expect(after(lines, 2).map(lineText)).toEqual(['2 raiders move from Space 3 to Space 4', 'Raider moves from Space 2 to Space 4']);
    });

    it('names the space area a viper its player moves leaves', () => {
      const move = (shipId: number, from: string, location: string) => shown({ kind: 'ShipFact.ShipMoved', shipId, from, to: 'GALACTICA_SPACE', location });
      const activation = { launchShipType: null, launchLocation: null, humanFighterId: 3, moveLocation: 'GALACTICA_SPACE_1', attackCylonShipId: null, escortCivilianShipId: null };
      const viper = { id: 3, type: 'VIPER', location: 'GALACTICA_SPACE_1', pilot: null, damage: [], cargo: null };
      const table = { ...tableContext({ galactica: { ships: [viper] } } as unknown as GameProjection, false, null), ...CONTEXT };
      const lines = logStory(
        [
          scope(1, 'LaunchReservesEvent', null, move(3, 'RESERVES', 'GALACTICA_SPACE_2')),
          event(2, { kind: 'ActivateViperEvent', playerNumber: 1, activation }, move(3, 'GALACTICA_SPACE', 'GALACTICA_SPACE_1')),
        ],
        table,
      ).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

      expect(after(lines, 2).map(lineText)).toEqual(['moves Viper from Space 2 to Space 1']);
    });

    it('names the ships a placement puts on the board and where, leaving out the kinds it places none of', () => {
      // the words come from the event, not its facts: one ship's move stands for all of them
      const moved = shown({ kind: 'ShipFact.ShipMoved', shipId: 1001, from: 'CYLON_SUPPLY', to: 'GALACTICA_SPACE', location: 'GALACTICA_SPACE_7_8' });
      const placed = (basestars: number, raiders: number, civilianShips: number, cylonArea: string | null = null) =>
        ({ ...scope(1, 'PlaceShipsEvent', null, moved), details: { kind: 'PlaceShipsEvent', basestars, raiders, civilianShips, cylonArea } }) as LogEntry;
      const derelict = { ...scope(1, 'DerelictBasestarEvent', null, moved), details: { kind: 'DerelictBasestarEvent' } } as LogEntry;
      const line = (entry: LogEntry) => logStory([entry], CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines)).map(lineText);

      expect(line(placed(0, 0, 1))).toEqual(['1 civilian ship appears behind Galactica']);
      expect(line(placed(1, 3, 3))).toEqual(['1 basestar and 3 raiders appear in front of Galactica, and 3 civilian ships behind Galactica']);
      expect(line(placed(1, 0, 0))).toEqual(['1 basestar appears in front of Galactica']);
      expect(line(placed(1, 3, 0, 'GALACTICA_SPACE_4'))).toEqual(['1 basestar and 3 raiders appear at Space 4']);
      expect(line(derelict)).toEqual(['1 basestar appears in front of Galactica, and 2 civilian ships behind Galactica']);
    });

    it('names the ships Ragnar Anchorage repairs by their types', () => {
      const repaired = (shipId: number, from: string) => shown({ kind: 'ShipFact.ShipMoved', shipId, from, to: 'RESERVES', location: null });
      const reserve = (id: number, type: string) => ({ id, type, location: null, pilot: null, damage: [], cargo: null });
      const reserves = [reserve(3, 'VIPER'), reserve(4, 'VIPER'), reserve(11, 'RAPTOR')];
      const table = { ...tableContext({ galactica: { reserves } } as unknown as GameProjection, false, null), ...CONTEXT };
      const lines = logStory([scope(1, 'RagnarAnchorageEvent', null, repaired(3, 'DAMAGED'), repaired(4, 'REMOVED'), repaired(11, 'REMOVED'))], table).flatMap((turn) =>
        turn.steps.flatMap((step) => step.lines),
      );

      expect(lines.map(lineText)).toEqual(['2 vipers and Raptor are repaired at Ragnar Anchorage']);
    });

    it('names the space area a ship is attacked in', () => {
      const move = (shipId: number, from: string, location: string) => shown({ kind: 'ShipFact.ShipMoved', shipId, from, to: 'GALACTICA_SPACE', location });
      const inSpace = (id: number, type: string, location: string) => ({ id, type, location, pilot: null, damage: [], cargo: null });
      const ships = [inSpace(3, 'VIPER', 'GALACTICA_SPACE_4'), inSpace(1012, 'RAIDER', 'GALACTICA_SPACE_4'), inSpace(1001, 'BASESTAR', 'GALACTICA_SPACE_2')];
      const table = { ...tableContext({ galactica: { ships } } as unknown as GameProjection, false, null), ...CONTEXT };
      const activation = { launchShipType: null, launchLocation: null, humanFighterId: 3, moveLocation: null, attackCylonShipId: 1012, escortCivilianShipId: null };
      const lines = logStory(
        [
          scope(1, 'PlaceShipsEvent', null, move(1012, 'CYLON_SUPPLY', 'GALACTICA_SPACE_4'), move(1001, 'CYLON_SUPPLY', 'GALACTICA_SPACE_2'), move(3, 'RESERVES', 'GALACTICA_SPACE_4')),
          event(2, { kind: 'ActivateViperEvent', playerNumber: 1, activation }),
          event(3, { kind: 'AttackViperEvent', raiderId: 1012, humanFighterId: 3 }),
          event(4, { kind: 'AttackGalacticaEvent', cylonShipId: 1001 }),
          event(5, { kind: 'WeaponsControlEvent', playerNumber: 1, cylonShipId: 1001 }),
          event(6, { kind: 'PegasusCicEvent', playerNumber: 1, basestarId: 1001 }),
        ],
        table,
      ).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

      expect(after(lines, 2).map(lineText)).toEqual([
        'attacks Raider in Space 4 with Viper',
        'Raider attacks Viper in Space 4',
        'Basestar attacks Galactica from Space 2',
        'has Galactica fire at Basestar in Space 2',
        'targets Basestar in Space 2 from Pegasus CIC',
      ]);
    });

    it('names a human or civilian ship by its type once it is destroyed, damaged or back in the deck', () => {
      const moved = (scopeId: number, event: string, shipId: number, from: string, to: string) =>
        scope(scopeId, event, null, shown({ kind: 'ShipFact.ShipMoved', shipId, from, to, location: null }));
      // the table as it stands after: the raptor and the first civilian ship out of the game, the viper damaged, the
      // second civilian ship in the deck, which the table doesn't show
      const removed = (id: number, type: string) => ({ id, type, location: null, pilot: null, damage: [], cargo: null });
      const table = {
        ...tableContext(
          { galactica: { damagedVipers: [removed(3, 'VIPER')] }, destroyedShips: [removed(11, 'RAPTOR'), removed(2005, 'CIVILIAN')] } as unknown as GameProjection,
          false,
          null,
        ),
        ...CONTEXT,
      };
      const lines = logStory(
        [
          moved(1, 'DamageHumanFighterEvent', 11, 'GALACTICA_SPACE', 'REMOVED'),
          moved(2, 'DamageHumanFighterEvent', 3, 'GALACTICA_SPACE', 'DAMAGED'),
          moved(3, 'DestroyCivilianShipEvent', 2005, 'GALACTICA_SPACE', 'REMOVED'),
          moved(4, 'ShuffleCivilianShipIntoDeckEvent', 2007, 'GALACTICA_SPACE', 'CIVILIAN_DECK'),
        ],
        table,
      ).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

      expect(lines.map(lineText)).toEqual(['Raptor is destroyed', 'Viper is damaged', 'Civilian ship is destroyed', 'Civilian ship goes back into the deck']);
    });

    it('tells where a ship moves from: the area it leaves, or the Reserves', () => {
      const moved = (scopeId: number, shipId: number, from: string, to: string, location: string | null = null) =>
        scope(scopeId, 'ActivateRaidersEvent', null, shown({ kind: 'ShipFact.ShipMoved', shipId, from, to, location }));
      // the table as it stands after: the viper back in the Reserves, the raider on the Cylon Fleet board, the civilian
      // ship in the deck, which the table doesn't show
      const at = (id: number, type: string, location: string | null) => ({ id, type, location, pilot: null, damage: [], cargo: null });
      const table = {
        ...tableContext({ galactica: { reserves: [at(7, 'VIPER', null)] }, cylonFleet: { ships: [at(1016, 'RAIDER', 'CYLON_FLEET_SPACE_2')] } } as unknown as GameProjection, false, null),
        ...CONTEXT,
      };
      const lines = logStory(
        [
          moved(1, 7, 'RESERVES', 'GALACTICA_SPACE', 'GALACTICA_SPACE_5_6'),
          moved(2, 7, 'GALACTICA_SPACE', 'GALACTICA_SPACE', 'GALACTICA_SPACE_4'),
          moved(3, 7, 'GALACTICA_SPACE', 'RESERVES'),
          moved(4, 1016, 'CYLON_SUPPLY', 'GALACTICA_SPACE', 'GALACTICA_SPACE_2'),
          moved(5, 1016, 'GALACTICA_SPACE', 'CYLON_FLEET_SPACE', 'CYLON_FLEET_SPACE_2'),
          moved(6, 2006, 'CIVILIAN_DECK', 'GALACTICA_SPACE', 'GALACTICA_SPACE_3'),
          moved(7, 2006, 'GALACTICA_SPACE', 'CIVILIAN_DECK'),
        ],
        table,
      ).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

      expect(lines.map(lineText)).toEqual([
        'Viper launches from the Reserves to Space 5–6',
        'Viper moves from Space 5–6 to Space 4',
        'Viper returns from Space 4 to the Reserves',
        'Raider launches from the supply to Space 2',
        'Raider goes from Space 2 to Cylon Fleet space 2',
        'Civilian ship appears at Space 3',
        'Civilian ship goes from Space 3 back into the deck',
      ]);
    });

    it('tells where a ship is destroyed: its area, the Reserves or aboard Galactica', () => {
      const moved = (shipId: number, from: string, to: string, location: string | null = null) => shown({ kind: 'ShipFact.ShipMoved', shipId, from, to, location });
      const at = (id: number, type: string) => ({ id, type, location: null, pilot: null, damage: [], cargo: null });
      const table = {
        ...tableContext(
          { galactica: { ships: [at(1016, 'RAIDER'), at(1017, 'RAIDER'), at(1050, 'BASESTAR'), at(2006, 'CIVILIAN'), at(7, 'VIPER'), at(1080, 'CENTURION')] } } as unknown as GameProjection,
          false,
          null,
        ),
        ...CONTEXT,
      };
      const civilian = { kind: 'DestroyCivilianShipEvent', shipId: 2006, escortOffered: false };
      const lines = logStory(
        [
          scope(1, 'ActivateCylonShipsStepEvent', null, moved(1016, 'CYLON_SUPPLY', 'GALACTICA_SPACE', 'GALACTICA_SPACE_4'), moved(1017, 'CYLON_SUPPLY', 'GALACTICA_SPACE', 'GALACTICA_SPACE_4'), moved(1050, 'CYLON_SUPPLY', 'GALACTICA_SPACE', 'GALACTICA_SPACE_2')),
          scope(2, 'ShuffleCivilianShipIntoDeckEvent', null, moved(2006, 'CIVILIAN_DECK', 'GALACTICA_SPACE', 'GALACTICA_SPACE_3')),
          scope(3, 'DestroyRaidersEvent', null, moved(1016, 'GALACTICA_SPACE', 'CYLON_SUPPLY'), moved(1017, 'GALACTICA_SPACE', 'CYLON_SUPPLY')),
          event(4, { kind: 'DestroyBasestarEvent', basestarId: 1050 }, moved(1050, 'GALACTICA_SPACE', 'CYLON_SUPPLY')),
          { kind: 'ChoiceLog', scopeId: 4, chooser: 2, option: { kind: 'Single', event: civilian }, at: null } as unknown as LogEntry,
          { ...event(5, civilian, moved(2006, 'GALACTICA_SPACE', 'REMOVED')), parentId: 4 } as LogEntry,
          scope(6, 'ResolveCrisisSectionEvent', null, moved(7, 'RESERVES', 'REMOVED')),
          scope(7, 'DestroyCenturionEvent', null, moved(1080, 'BOARDING_PARTY', 'CENTURION_SUPPLY')),
        ],
        table,
      ).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

      expect(after(lines, 3).map((line) => [line.actor, lineText(line)])).toEqual([
        [null, '2 raiders are destroyed in Space 4'],
        [null, 'Basestar is destroyed in Space 2'],
        [2, 'destroys Civilian ship in Space 3'],
        [null, 'Viper is destroyed in the Reserves'],
        [null, 'Centurion is destroyed aboard Galactica'],
      ]);
      expect(lineText(lines[0])).toBe('2 raiders launch from the supply to Space 4');
    });

    it('tells the ship of a pilot sent away as it returns to the Reserves, not that nobody pilots it', () => {
      const lines = linesOf(
        scope(
          1,
          'SendToBrigEvent',
          null,
          shown({ kind: 'ShipFact.PilotChanged', shipId: 7, pilot: null }),
          shown({ kind: 'ShipFact.ShipMoved', shipId: 7, from: 'GALACTICA_SPACE', to: 'RESERVES', location: null }),
          shown({ kind: 'PlayerFact.CharacterMoved', character: 'KARA_STARBUCK_THRACE', to: 'BRIG' }),
        ),
      );

      expect(lines.map(lineText)).toEqual(['A ship returns to the Reserves', 'Kara "Starbuck" Thrace is sent to the Brig']);
    });

    it('tells a pilot who launches himself', () => {
      const launch = (shipType: string, pilot: string | null) =>
        linesOf(
          event(
            1,
            { kind: 'LaunchViperEvent', playerNumber: 1, shipType, location: 'GALACTICA_SPACE_2', pilot, unmannedViperId: null, mustLaunchInViper: pilot !== null },
            shown({ kind: 'ShipFact.ShipMoved', shipId: 7, from: 'RESERVES', to: 'GALACTICA_SPACE', location: 'GALACTICA_SPACE_2' }),
            ...(pilot ? [shown({ kind: 'ShipFact.PilotChanged', shipId: 7, pilot })] : []),
          ),
        )[0];

      expect(lineText(launch('ASSAULT_RAPTOR', 'SHARON_BOOMER_VALERII'))).toBe('launches herself in an Assault Raptor from the Reserves to Space 2');
      expect(lineText(launch('VIPER_MARK_VII', 'LEE_APOLLO_ADAMA'))).toBe('launches himself in a Viper Mk VII from the Reserves to Space 2');
      expect(lineText(launch('VIPER', null))).toBe('launches a Viper from the Reserves to Space 2');
    });

    describe('queued by what says it', () => {
      const launched = { kind: 'ShipFact.ShipMoved', shipId: 7, from: 'RESERVES', to: 'GALACTICA_SPACE', location: 'GALACTICA_SPACE_2' };
      const launch = (scopeId: number, parentId: number, pilot: string | null, shipType = 'VIPER') =>
        ({
          ...event(
            scopeId,
            { kind: 'LaunchViperEvent', playerNumber: 1, shipType, location: 'GALACTICA_SPACE_2', pilot, unmannedViperId: null, mustLaunchInViper: pilot !== null },
            shown(launched),
            ...(pilot ? [shown({ kind: 'ShipFact.PilotChanged', shipId: 7, pilot })] : []),
          ),
          parentId,
        }) as LogEntry;
      const queued = (scopeId: number, parentId: number, details: Record<string, unknown>, ...facts: FactProjection[]) => ({ ...event(scopeId, details, ...facts), parentId }) as LogEntry;
      const activation = { launchShipType: 'VIPER', launchLocation: 'GALACTICA_SPACE_2', humanFighterId: null, moveLocation: null, attackCylonShipId: null, escortCivilianShipId: null };
      const grant = (scopeId: number, grantedBy: string) => queued(scopeId, 2, { kind: 'GrantEvent', playerNumber: 1, grant: 'ACTION', grantedBy });
      const told = (...entries: LogEntry[]) => after(linesOf(selected(1, 1, 'SAMUEL_T_ANDERS'), ...entries), 2);

      it("takes the place of the Hangar Deck's line, which says less", () => {
        const lines = told(event(2, { kind: 'HangarDeckEvent', playerNumber: 1 }), launch(3, 2, 'SAMUEL_T_ANDERS', 'ASSAULT_RAPTOR'), grant(4, 'HANGAR_DECK'));

        expect(lines.map(lineText)).toEqual(['launches himself in an Assault Raptor from the Reserves to Space 2']);
        // a click lights the ship launched
        expect((lines[0].entry as { scopeId?: number }).scopeId).toBe(3);
        expect(lines[0].told.map((fact) => (fact.kind === 'Shown' ? fact.fact : null))).toContainEqual(launched);
      });

      it("takes the place of an activation's line, the CAG's pilot action's too", () => {
        const cag = told(
          event(2, { kind: 'CagPilotActionEvent', playerNumber: 1, activation }, shown({ kind: 'GameFact.TurnLimitUsed', playerNumber: 1, limit: 'CAG_PILOT_ACTION' })),
          launch(3, 2, null),
          grant(4, 'CAG_TITLE'),
        );
        expect(cag.map(lineText)).toEqual(['launches a Viper from the Reserves to Space 2']);

        for (const kind of ['ActivateViperEvent', 'ActivateUnmannedViperEvent', 'GrantedViperActivationEvent']) {
          expect(told(event(2, { kind, playerNumber: 1, activation }), launch(3, 2, null)).map(lineText)).toEqual(['launches a Viper from the Reserves to Space 2']);
        }
      });

      it('joins the line of a card or of the CAG title passed, which says it with them', () => {
        const veteran = { kind: 'CombatVeteranEvent', playerNumber: 1, card: { type: 'COMBAT_VETERAN', value: 3 }, first: activation };
        expect(told(event(2, veteran), launch(3, 2, null)).map(lineText)).toEqual(['plays Combat Veteran 3 and launches a Viper from the Reserves to Space 2']);
        expect(told(event(2, { kind: 'ProtectTheFleetEvent', playerNumber: 1, activation }), launch(3, 2, null)).map(lineText)).toEqual([
          'launches a Viper from the Reserves to Space 2 with Protect the Fleet',
        ]);

        const passed = told(
          event(2, { kind: 'PassCagTitleEvent', playerNumber: 1, activation, targetPlayerNumber: 2 }),
          queued(3, 2, { kind: 'MakeCagEvent', character: 'KARA_STARBUCK_THRACE' }, shown({ kind: 'TitleFact.CagAssigned', character: 'KARA_STARBUCK_THRACE' })),
          launch(4, 2, null),
        );
        expect(passed.map(lineText)).toEqual(['launches a Viper from the Reserves to Space 2 and passes the CAG title to Player 2', 'Kara "Starbuck" Thrace becomes CAG']);
        expect(passed[0].told.map((fact) => (fact.kind === 'Shown' ? fact.fact : null))).toContainEqual(launched);
      });

      it('has a line of its own after what came between', () => {
        const lines = told(event(2, { kind: 'HangarDeckEvent', playerNumber: 1 }), event(3, { kind: 'GainResourceEvent', resource: 'FUEL', amount: 1 }, shown({ kind: 'BoardFact.ResourceIncreased', resource: 'FUEL', amount: 1 })), launch(4, 2, 'SAMUEL_T_ANDERS'));

        expect(lines.map(lineText)).toContain('launches in a viper from the Hangar Deck');
        expect(lines.map(lineText)).toContain('launches himself in a Viper from the Reserves to Space 2');
      });

      const granted = (scopeId: number, parentId: number, playerNumber: number, grant: string, grantedBy: string) => queued(scopeId, parentId, { kind: 'GrantEvent', playerNumber, grant, grantedBy });
      const tagged = (lines: ReturnType<typeof told>) => lines.map((line) => [line.actor, lineText(line), line.source ? partsText([line.source]) : null]);
      const moves = (scopeId: number, parentId: number, playerNumber: number) => queued(scopeId, parentId, { kind: 'MoveEvent', playerNumber, destination: 'ARMORY', discardCard: null });
      const act = (scopeId: number, parentId: number, playerNumber: number) => queued(scopeId, parentId, { kind: 'ResearchLabEvent', playerNumber, skillCardColor: 'ENGINEERING' });

      it('tags what a player does with a move or an action granted with what granted it, which has no line', () => {
        const order = told(
          selected(2, 2, 'LEE_APOLLO_ADAMA'),
          event(3, { kind: 'ExecutiveOrderEvent', playerNumber: 1, card: { type: 'EXECUTIVE_ORDER', value: 1 }, targetPlayerNumber: 2 }),
          {
            kind: 'ChoiceLog',
            scopeId: 3,
            chooser: 2,
            option: { kind: 'AllOf', followups: ['MOVE', 'ACTION'].map((grant) => ({ kind: 'Single', event: { kind: 'GrantEvent', playerNumber: 2, grant, grantedBy: 'EXECUTIVE_ORDER' } })) },
            at: null,
          } as unknown as LogEntry,
          granted(4, 3, 2, 'MOVE', 'EXECUTIVE_ORDER'),
          moves(5, 4, 2),
          granted(6, 3, 2, 'ACTION', 'EXECUTIVE_ORDER'),
          act(7, 6, 2),
          // his own next action isn't the order's
          act(8, 1, 2),
        );

        expect(tagged(order).slice(1)).toEqual([
          [1, 'plays Executive Order 1 on Lee "Apollo" Adama', null],
          [2, 'moves to the Armory', 'Executive Order'],
          [2, 'draws an Engineering card at the Research Lab', 'Executive Order'],
          [2, 'draws an Engineering card at the Research Lab', null],
        ]);
      });

      it("doesn't tag the action Maintenance Engineer lets a player take, which the line above says he takes", () => {
        const engineer = told(event(2, { kind: 'MaintenanceEngineerEvent', playerNumber: 1 }), granted(3, 2, 1, 'ACTION', 'MAINTENANCE_ENGINEER'), act(4, 3, 1));

        expect(tagged(engineer)).toEqual([
          [1, 'takes another action', 'Maintenance Engineer'],
          [1, 'draws an Engineering card at the Research Lab', null],
        ]);
      });

      it('tags each viper "Command" activates, which has no line of its own', () => {
        const command = told(event(2, { kind: 'CommandEvent', playerNumber: 1 }), queued(3, 2, { kind: 'ActivateUnmannedViperEvent', playerNumber: 1, activation }), launch(4, 3, null), launch(5, 2, null));

        expect(tagged(command)).toEqual([
          [1, 'launches a Viper from the Reserves to Space 2', 'Command'],
          [1, 'launches a Viper from the Reserves to Space 2', 'Command'],
        ]);
      });

      it('has no line for a move and an action granted that the player passes', () => {
        const order = told(
          event(2, { kind: 'ExecutiveOrderEvent', playerNumber: 1, card: { type: 'EXECUTIVE_ORDER', value: 1 }, targetPlayerNumber: 2 }),
          granted(3, 2, 2, 'MOVE', 'EXECUTIVE_ORDER'),
          granted(4, 2, 2, 'ACTION', 'EXECUTIVE_ORDER'),
        );

        expect(order.map(lineText)).toEqual(['plays Executive Order 1 on Player 2']);
      });
    });

    describe('on a battlestar', () => {
      const under = (parentId: number, entry: LogEntry) => ({ ...entry, parentId }) as LogEntry;
      const attack = (value: number) => [
        event(1, { kind: 'AttackGalacticaEvent', cylonShipId: 1001 }),
        under(1, scope(2, 'OpenInterruptWindowEvent', null, shown({ kind: 'GameFact.DieRollStarted', rollFor: { kind: 'BASESTAR_ATTACK', steps: [4] }, roller: 2 }))),
        under(1, scope(3, 'RollDieEvent', null, shown({ kind: 'GameFact.DieRolled', value }))),
        under(1, scope(4, 'OpenInterruptWindowEvent', null)),
        under(1, event(5, { kind: 'AttackGalacticaResultEvent', cylonShipId: 1001 })),
      ];

      it("doesn't say again that it is hit after the roll that says so", () => {
        const lines = linesOf(...attack(4), under(5, event(6, { kind: 'DamageBattlestarEvent' }))).map(lineText);
        expect(lines.at(-1)).toBe('The die shows 4: hit');
      });

      it('says that it is hit where no roll does', () => {
        expect(linesOf(event(1, { kind: 'DamageBattlestarEvent' })).map(lineText)).toEqual(['Galactica is hit']);
        expect(linesOf(...attack(4), event(6, { kind: 'DamageBattlestarEvent' })).map(lineText)).toContain('Galactica is hit');
      });
    });

    describe('on a location', () => {
      const drawn = shown({ kind: 'DeckFact.CardsDrawn', deck: 'GALACTICA_DAMAGE', cards: ['ENGINE_ROOM'] });
      const hit = shown({ kind: 'BoardFact.LocationDamaged', location: 'ENGINE_ROOM' });
      const injured = shown({ kind: 'PlayerFact.CharacterMoved', character: 'WILLIAM_ADAMA', to: 'SICKBAY' });

      it('names the location hit and who goes to Sickbay after the choice of the battlestar that takes it', () => {
        const lines = after(
          linesOf(
            selected(1, 3, 'WILLIAM_ADAMA'),
            { kind: 'ChoiceLog', scopeId: 2, chooser: 2, option: { kind: 'Single', event: { kind: 'DamageGalacticaEvent' } }, at: null } as unknown as LogEntry,
            { ...event(3, { kind: 'DamageGalacticaEvent' }, drawn, hit, injured), parentId: 2 } as LogEntry,
          ),
          3,
        );

        expect(lines.map(lineText)).toEqual(['has Galactica take the damage: the Engine Room is hit', 'is injured and goes to Sickbay']);
        expect(lines.map((line) => line.actor)).toEqual([2, 3]);
      });

      it('says the same when nobody chose', () => {
        const lines = linesOf(event(1, { kind: 'DamageGalacticaEvent' }, drawn, hit, injured));
        expect(lines.map(lineText)).toEqual(['The Engine Room is hit', 'William Adama is injured and goes to Sickbay']);
      });

      it('tells a send on New Caprica by where it went', () => {
        const moved = (to: string) => shown({ kind: 'PlayerFact.CharacterMoved', character: 'WILLIAM_ADAMA', to });
        const brig = linesOf(event(1, { kind: 'SendToBrigEvent', targetPlayerNumber: 3, location: null }, moved('DETENTION')));
        const sickbay = linesOf(event(1, { kind: 'SendToSickbayEvent', targetPlayerNumber: 3 }, moved('MEDICAL_CENTER')));
        expect([...brig, ...sickbay].map(lineText)).toEqual(['William Adama is sent to Detention', 'William Adama goes to the Medical Center']);
      });

      describe('whose words name another place', () => {
        const moved = (character: string, to: string) => shown({ kind: 'PlayerFact.CharacterMoved', character, to });
        const SETTLED = event(10, { kind: 'NewCapricaPhaseEvent' }, shown({ kind: 'NewCapricaFact.PhaseStarted' }), moved('TOM_ZAREK', 'RESISTANCE_HQ'), moved('CAVIL', 'OCCUPATION_AUTHORITY'));
        const RETURNED = event(11, { kind: 'GalacticaReturnsEvent' }, shown({ kind: 'NewCapricaFact.GalacticaReturned' }));
        const HUB_DESTROYED = event(12, { kind: 'FlipCylonOverlayEvent' }, shown({ kind: 'BoardFact.CylonOverlayFlipped' }));
        const told = (before: LogEntry[], ...entries: LogEntry[]) => {
          const start = [selected(1, 1, 'CAVIL'), selected(2, 2, 'TOM_ZAREK'), ...before];
          return linesOf(...start, ...entries)
            .slice(linesOf(...start).length)
            .map(lineText);
        };
        const child = (scopeId: number, parentId: number, details: Record<string, unknown>, ...facts: FactProjection[]) => ({ ...event(scopeId, details, ...facts), parentId }) as LogEntry;

        it.each([
          ['in any game', [], 'RESURRECTION_SHIP', 'the Resurrection Ship'],
          ['once the hub is destroyed', [HUB_DESTROYED], 'HUB_DESTROYED', 'Hub Destroyed'],
          ['while Galactica is away', [SETTLED], 'MEDICAL_CENTER', 'the Medical Center'],
          ['after its return', [SETTLED, RETURNED], 'RESURRECTION_SHIP', 'the Resurrection Ship'],
        ])('tells where a Cylon executed or back from an Infiltration goes, %s', (_, before, to, place) => {
          const executed = [
            event(20, { kind: 'RevealCylonOnExecutionEvent', playerNumber: 2, card: 'CYLON_REDUCE_MORALE' }, shown({ kind: 'PlayerFact.LoyaltyCardRevealed', playerNumber: 2, card: 'CYLON_REDUCE_MORALE' })),
            child(21, 20, { kind: 'FinishCylonRevealEvent', playerNumber: 2, drawsSuperCrisisCard: false }, moved('TOM_ZAREK', to)),
          ];
          const ended = shown({ kind: 'PlayerFact.InfiltrationEnded', playerNumber: 1 });

          expect(told(before, ...executed)[1]).toBe(`goes to ${place}`);
          expect(told(before, event(20, { kind: 'ReturnToResurrectionShipEvent', playerNumber: 1 }, ended, moved('CAVIL', to)))).toEqual([`ends the Infiltration at ${place}`]);
          expect(told(before, event(20, { kind: 'EndInfiltrationEvent', playerNumber: 1 }, ended, moved('CAVIL', to)))).toEqual([`goes back to ${place}`]);
        });

        it('says that a Cylon who is in the "Medical Center" already stays there', () => {
          const injured = event(13, { kind: 'SendToSickbayEvent', targetPlayerNumber: 2 }, moved('TOM_ZAREK', 'MEDICAL_CENTER'));
          const gained = shown({ kind: 'PlayerFact.CardsGained', playerNumber: 2, pile: 'SUPER_CRISIS', cards: ['BOMB_ON_COLONIAL_1'] });
          const finish = event(20, { kind: 'FinishCylonRevealEvent', playerNumber: 2, drawsSuperCrisisCard: true }, gained);

          expect(told([SETTLED, injured], finish)[0]).toContain('stays at the Medical Center');
        });

        it('leaves the place to the answer where "Meticulous" asks for it', () => {
          const meticulous = { kind: 'MeticulousEvent', playerNumber: 1, location: 'SHIPYARD' };
          const lines = told(
            [SETTLED],
            event(20, { kind: 'ReturnToResurrectionShipEvent', playerNumber: 1 }),
            { kind: 'ChoiceLog', scopeId: 20, chooser: 1, option: { kind: 'Single', event: meticulous }, at: null } as unknown as LogEntry,
            child(21, 20, meticulous, shown({ kind: 'PlayerFact.InfiltrationEnded', playerNumber: 1 }), moved('CAVIL', 'SHIPYARD')),
          );
          expect(lines).toEqual(['ends the Infiltration at the Shipyard']);
        });

        it('tells once where a reveal sends someone, by where he stood then', () => {
          const sent = [
            event(20, { kind: 'CylonPowerSendToBrigEvent', playerNumber: 1, targetPlayerNumber: 2 }),
            child(21, 20, { kind: 'SendToBrigEvent', targetPlayerNumber: 2, location: null }, moved('TOM_ZAREK', 'DETENTION')),
            event(22, { kind: 'MoveFromBrigEvent', targetPlayerNumber: 2, destination: 'SHIPYARD' }, moved('TOM_ZAREK', 'SHIPYARD')),
            event(23, { kind: 'MoveEvent', playerNumber: 2, destination: 'COMMAND' }, moved('TOM_ZAREK', 'COMMAND')),
            event(24, { kind: 'CylonPowerSendToBrigEvent', playerNumber: 1, targetPlayerNumber: 2 }),
            child(25, 24, { kind: 'SendToBrigEvent', targetPlayerNumber: 2, location: null }, moved('TOM_ZAREK', 'BRIG')),
          ];
          const lines = told([SETTLED], ...sent);

          expect(lines).toHaveLength(4);
          expect(lines[0]).toBe('sends Tom Zarek to Detention');
          expect(lines[1]).toContain('leaves Detention for the Shipyard');
          expect(lines[3]).toBe('sends Tom Zarek to the Brig');
        });

        it('sends a pilot to the "Brig", though he launched from New Caprica', () => {
          const pilots = event(
            14,
            { kind: 'AlertViperPilotEvent', playerNumber: 2, viperId: 7 },
            shown({ kind: 'ShipFact.ShipMoved', shipId: 7, from: 'RESERVES', to: 'GALACTICA_SPACE', location: 'GALACTICA_SPACE_5_6' }),
            shown({ kind: 'PlayerFact.CharacterRemovedFromBoards', character: 'TOM_ZAREK' }),
            shown({ kind: 'ShipFact.PilotChanged', shipId: 7, pilot: 'TOM_ZAREK' }),
          );
          expect(told([SETTLED, RETURNED, pilots], event(20, { kind: 'AdmiralsQuartersEvent', playerNumber: 1, targetPlayer: 2 }))[0]).toContain('to the Brig');
          expect(told([SETTLED, RETURNED], event(20, { kind: 'AdmiralsQuartersEvent', playerNumber: 1, targetPlayer: 2 }))[0]).toContain('to Detention');
        });

        it('says nothing of a send that comes too late', () => {
          const romo = selected(3, 3, 'ROMO_LAMPKIN');
          const late = event(20, { kind: 'KleptomaniaBrigEvent', playerNumber: 3 });
          const at = (to: string) => event(15, { kind: 'SendToBrigEvent', targetPlayerNumber: 3, location: null }, moved('ROMO_LAMPKIN', to));
          const revealed = event(16, { kind: 'RevealCylonEvent', playerNumber: 3, card: 'CYLON_REDUCE_MORALE' }, shown({ kind: 'PlayerFact.LoyaltyCardRevealed', playerNumber: 3, card: 'CYLON_REDUCE_MORALE' }));
          const replaced = selected(17, 3, 'LAURA_ROSLIN');

          expect(told([romo, at('COMMAND')], late)).toEqual(['goes to the Brig at the end of the turn']);
          expect(told([romo, at('BRIG')], late)).toEqual([]);
          expect(told([romo, at('COMMAND'), revealed], late)).toEqual([]);
          expect(told([romo, at('COMMAND'), replaced], late)).toEqual([]);
          expect(told([], event(20, { kind: 'EndInfiltrationEvent', playerNumber: 1 }))).toEqual([]);
        });
      });

      it("doesn't tell again the place the words name", () => {
        const chosen = linesOf(event(1, { kind: 'ChooseGalacticaDamageEvent', playerNumber: 1, resolved: 'ENGINE_ROOM' }, hit, injured));
        const sacrifice = linesOf(event(1, { kind: 'SacrificeEvent', playerNumber: 1, shipIds: [1001] }, shown({ kind: 'PlayerFact.CharacterMoved', character: 'KARA_STARBUCK_THRACE', to: 'SICKBAY' })));

        expect(chosen.map(lineText)).toEqual(['chooses to damage the Engine Room', 'William Adama is injured and goes to Sickbay']);
        expect(sacrifice.map(lineText)).toEqual(['goes to Sickbay to destroy a ship']);
      });

      it('names the location a Repair card repairs, which its event leaves to where its player stands', () => {
        const repair = { kind: 'RepairEvent', playerNumber: 1, card: { type: 'REPAIR', value: 1 }, viperIds: [] };
        const lines = linesOf(event(1, repair, shown({ kind: 'BoardFact.LocationRepaired', location: 'ENGINE_ROOM' })));

        expect(lines.map(lineText)).toEqual(['plays Repair 1 and repairs the Engine Room']);
        // an answer has no facts
        expect(partsText(eventParts(repair, CONTEXT))).toBe('Player 1 plays Repair 1 and repairs a location');
      });
    });

    describe('on ships one at a time', () => {
      const queued = (scopeId: number, parentId: number, details: Record<string, unknown>) => ({ ...event(scopeId, details), parentId }) as LogEntry;
      const chose = (scopeId: number, picked: Record<string, unknown>) => ({ kind: 'ChoiceLog', scopeId, chooser: 2, option: { kind: 'Single', event: picked }, at: null }) as unknown as LogEntry;

      it('says what the effect does once, not what is left of it after each ship', () => {
        const removed = (id: number) => ({ id, type: 'VIPER', location: null, pilot: null, damage: [], cargo: null });
        const table = { ...tableContext({ galactica: { damagedVipers: [removed(3), removed(4)] } } as unknown as GameProjection, false, null), ...CONTEXT };
        const damage = (count: number) => ({ kind: 'DamageVipersEvent', count, area: 'RESERVES' });
        const viper = (shipId: number) => ({ kind: 'DamageChosenViperEvent', playerNumber: 2, humanFighterId: shipId });
        const damaged = (scopeId: number, parentId: number, shipId: number) =>
          ({ ...event(scopeId, viper(shipId), shown({ kind: 'ShipFact.ShipMoved', shipId, from: 'RESERVES', to: 'DAMAGED', location: null })), parentId }) as LogEntry;
        const lines = logStory(
          [
            queued(1, 0, damage(2)),
            chose(1, viper(3)),
            damaged(2, 1, 3),
            queued(3, 1, damage(1)),
            chose(3, viper(4)),
            damaged(4, 3, 4),
            queued(5, 3, damage(0)),
          ],
          table,
        ).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

        expect(lines.map((line) => [line.actor, lineText(line)])).toEqual([
          [null, '2 vipers are damaged'],
          [2, 'has Viper take the damage'],
          [2, 'has Viper take the damage'],
        ]);
      });

      // Anastasia "Dee" Dualla's upper result: each move is picked with the next offer, queued under the first
      it('says once that a player moves civilian ships, then each move under him by the area it leaves', () => {
        const arrange = (moved: number[]) => ({ kind: 'ArrangeCivilianShipsEvent', playerNumber: 2, movedShipIds: moved });
        const move = (civilianShipId: number, location: string) => ({ kind: 'MoveCivilianShipEvent', civilianShipId, location });
        const movesThen = (scopeId: number, civilianShipId: number, location: string, moved: number[]) =>
          ({ kind: 'ChoiceLog', scopeId, chooser: 2, option: { kind: 'AllOf', followups: [{ kind: 'Single', event: move(civilianShipId, location) }, { kind: 'Single', event: arrange(moved) }] }, at: null }) as unknown as LogEntry;
        const moved = (scopeId: number, parentId: number, civilianShipId: number, location: string) =>
          ({ ...event(scopeId, move(civilianShipId, location), shown({ kind: 'ShipFact.ShipMoved', shipId: civilianShipId, from: 'GALACTICA_SPACE', to: 'GALACTICA_SPACE', location })), parentId }) as LogEntry;
        const placed = (scopeId: number, shipId: number, location: string) =>
          scope(scopeId, 'PlaceCivilianShipEvent', null, shown({ kind: 'ShipFact.ShipMoved', shipId, from: 'CIVILIAN_DECK', to: 'GALACTICA_SPACE', location }));
        const lines = linesOf(
          placed(1, 2004, 'GALACTICA_SPACE_2'),
          placed(2, 2002, 'GALACTICA_SPACE_3'),
          { ...event(3, arrange([]), shown({ kind: 'PlayerFact.CivilianShipRevealed', playerNumber: 2, shipId: 2004 })), parentId: 0 } as LogEntry,
          movesThen(3, 2004, 'GALACTICA_SPACE_1', [2004]),
          moved(4, 3, 2004, 'GALACTICA_SPACE_1'),
          queued(5, 3, arrange([2004])),
          movesThen(5, 2002, 'GALACTICA_SPACE_4', [2004, 2002]),
          moved(6, 5, 2002, 'GALACTICA_SPACE_4'),
          queued(7, 5, arrange([2004, 2002])),
          chose(7, { kind: 'NoOpEvent', playerNumber: 2 }),
          queued(8, 7, { kind: 'NoOpEvent', playerNumber: 2 }),
        );

        expect(after(lines, 3).map((line) => [line.actor, lineText(line)])).toEqual([
          [2, 'moves civilian ships'],
          [2, 'moves Civilian ship from Space 2 to Space 1'],
          [2, 'moves Civilian ship from Space 3 to Space 4'],
        ]);
      });

      it('says how many civilian ships must be destroyed once', () => {
        const destroy = (count: number) => ({ kind: 'DestroyCivilianShipsEvent', count });
        const lines = linesOf(queued(1, 0, destroy(2)), queued(2, 1, destroy(1)));

        expect(lines.map(lineText)).toEqual(['2 civilian ships must be destroyed']);
      });
    });
  });

  describe('a miracle ability left unused', () => {
    const linesOf = (...entries: LogEntry[]) => logStory(entries, CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));
    const picked = (details: Record<string, unknown>, ...facts: FactProjection[]) => ({ ...scope(2, String(details.kind), null, ...facts), parentId: 1, details }) as unknown as LogEntry;
    const chose = (event: Record<string, unknown>) => ({ kind: 'ChoiceLog', scopeId: 1, chooser: 2, option: { kind: 'Single', event }, at: null }) as unknown as LogEntry;
    const told = (lines: ReturnType<typeof linesOf>) => lines.map((line) => [line.actor, lineText(line)]);
    const lost = shown({ kind: 'BoardFact.ResourceDecreased', resource: 'MORALE', amount: 1 });
    const destroyed = shown({ kind: 'ShipFact.ShipMoved', shipId: 2005, from: 'GALACTICA_SPACE', to: 'REMOVED', location: null });

    it.each([
      ['Secret Destiny', { kind: 'ResolveCrisisCardEvent', card: 'WATER_SABOTAGED' }, lost],
      ['Moral Compass', { kind: 'ResolveCrisisSectionEvent', card: 'WATER_SABOTAGED', section: 'BOTTOM' }, lost],
      ['Modifications', { kind: 'LaunchRaidersEvent', raidersPerBasestar: 3, icon: true }, lost],
      ['Escort', { kind: 'DestroyCivilianShipEvent', shipId: 2005, escortOffered: true }, destroyed],
    ])("tells what happens anyway when %s isn't used as when nobody could use it", (_, event, fact) => {
      const unused = told(linesOf(chose(event), picked(event, fact)));

      expect(unused).toEqual(told(linesOf(picked(event, fact))));
      expect(unused.map(([actor]) => actor)).not.toContain(2);
    });

    it('keeps the choice of the civilian ship to destroy, before Escort is offered', () => {
      const event = { kind: 'DestroyCivilianShipEvent', shipId: 2005, escortOffered: false };
      expect(told(linesOf(chose(event), picked(event, destroyed)))[0]).toEqual([2, 'destroys Civilian ship']);
    });
  });

  describe('the miracle tokens a line spends', () => {
    const linesOf = (...entries: LogEntry[]) => logStory(entries, CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));
    const event = (details: Record<string, unknown>, ...facts: FactProjection[]) => ({ ...scope(1, String(details.kind), null, ...facts), details }) as unknown as LogEntry;
    const used = (ability: string) => shown({ kind: 'PlayerFact.AbilityUsed', playerNumber: 1, ability });
    const spent = shown({ kind: 'PlayerFact.MiracleTokenLost', playerNumber: 1 });

    it('go with the line of the miracle ability that spends them', () => {
      const detector = linesOf(event({ kind: 'CylonDetectorEvent', playerNumber: 1, targetPlayerNumber: 2 }, used('CYLON_DETECTOR'), spent));
      const broadcast = linesOf(event({ kind: 'BroadcastEvent', playerNumber: 1, resource: 'MORALE' }, used('BROADCAST'), spent, spent, spent));

      expect(detector.map(lineText)).toEqual(['looks at every Loyalty Card of Player 2']);
      expect(broadcast.map(lineText)).toEqual(['raises morale']);
    });

    it('go with the line of a roll ability as its window closes', () => {
      const closed = scope(
        1,
        'CloseInterruptWindowEvent',
        null,
        shown({ kind: 'InterruptFact.RollAbilityResolved', ability: { playerNumber: 1, ability: 'LONGSHOT', card: null, value: 8 } }),
        used('LONGSHOT'),
        spent,
        shown({ kind: 'GameFact.DieRollAbilityUsed', ability: 'LONGSHOT' }),
        shown({ kind: 'InterruptFact.InterruptWindowClosed' }),
      );

      expect(linesOf(closed).map(lineText)).toEqual(['uses Longshot']);
    });

    it('go with the execution that discards them', () => {
      expect(linesOf(event({ kind: 'ExecuteEvent', playerNumber: 1 }, spent)).map(lineText)).toEqual(['is executed']);
    });
  });

  it('tells the cards drawn on both sides of the reshuffle of the pile they emptied as one draw', () => {
    const hidden = (fact: string, playerNumber: number | null, deck: string | null, pile: string | null, count: number) =>
      ({ kind: 'Hidden', fact, playerNumber, otherPlayerNumber: null, deck, pile, skillCheckPile: null, count }) as unknown as FactProjection;
    const facts = [
      hidden('DeckFact.CardsDrawn', null, 'POLITICS', null, 2),
      hidden('DeckFact.DeckShuffled', null, 'POLITICS', null, 20),
      hidden('DeckFact.CardsDrawn', null, 'POLITICS', null, 1),
      hidden('PlayerFact.CardsGained', 1, null, 'SKILL', 3),
    ];

    expect(factSentences(facts, CONTEXT).map((one) => partsText(one.parts))).toEqual(['Player 1 draws 3 Politics cards', 'The Politics deck is shuffled']);
  });

  it('says what each die roll comes to, and who rolls it', () => {
    const STRATEGIC_PLANNING_4 = { type: 'STRATEGIC_PLANNING', value: 4 } as unknown as SkillCard;
    const CALCULATIONS_3 = { type: 'CALCULATIONS', value: 3 } as unknown as SkillCard;
    const EVASIVE_MANOEUVRES_1 = { type: 'EVASIVE_MANOEUVRES', value: 1 } as unknown as SkillCard;
    const rollStarted = (scopeId: number, rollFor: Record<string, unknown> | null) => scope(scopeId, 'OpenInterruptWindowEvent', null, shown({ kind: 'GameFact.DieRollStarted', rollFor }));
    // the acting player rolls: the scope is his
    const rolled = (scopeId: number, value: number) => ({ ...scope(scopeId, 'RollDieEvent', null, shown({ kind: 'GameFact.DieRolled', value })), actor: 2 }) as LogEntry;
    const played = (scopeId: number, card: SkillCard, modifier: number) =>
      scope(
        scopeId,
        'CloseInterruptWindowEvent',
        null,
        shown({ kind: 'InterruptFact.InterruptCardResolved', card: { playerNumber: 3, card, calculationsModifier: null } }),
        shown({ kind: 'DeckFact.CardsDiscarded', deck: 'TACTICS', cards: [card] }),
        shown({ kind: 'GameFact.DieRollCardPlayed', card: (card as unknown as { type: string }).type, modifier }),
      );
    const foodRationing = { kind: 'OTHER', steps: [6], source: 'FOOD_RATIONING' };
    const lines = logStory(
      [
        scope(1, 'SelectCharacterEvent', null, shown({ kind: 'PlayerFact.CharacterSelected', playerNumber: 2, character: 'KARA_THRACE' })),
        // a card before the die and one after it
        rollStarted(2, foodRationing),
        played(3, STRATEGIC_PLANNING_4, 2),
        rolled(4, 5),
        rollStarted(5, foodRationing),
        rolled(6, 5),
        played(7, CALCULATIONS_3, 1),
        // a viper is damaged from a 5 and destroyed on an 8
        rollStarted(8, { kind: 'RAIDER_ATTACK', steps: [5, 8], source: null }),
        rolled(9, 8),
        // a journal from before the sources: the roll says nothing more
        rollStarted(10, { kind: 'OTHER', steps: [] }),
        rolled(11, 2),
        // a card that rerolls: the new die says what the roll comes to
        rollStarted(12, { kind: 'RAIDER_ATTACK', steps: [5, 8], source: null }),
        rolled(13, 6),
        played(14, EVASIVE_MANOEUVRES_1, -2),
        rolled(15, 6),
      ],
      CONTEXT,
    )
      .flatMap((turn) => turn.steps.flatMap((step) => step.lines))
      .filter((line) => line.entry.kind === 'ScopeLog' && line.entry.event !== 'SelectCharacterEvent');

    expect(lines.map((line) => [lineText(line), line.actor, line.character])).toEqual([
      ['plays Strategic Planning 4 for +2', 3, null],
      ['The die shows 5, and is modified to 7: success', null, 'KARA_THRACE'],
      ['The die shows 5: fail', null, 'KARA_THRACE'],
      ['plays Calculations 3 for +1', 3, null],
      ['The roll is modified to 6: success', null, 'KARA_THRACE'],
      ['The die shows 8: destroyed', null, 'KARA_THRACE'],
      ['The die shows 2', null, 'KARA_THRACE'],
      ['The die shows 6: damaged', null, 'KARA_THRACE'],
      ['plays Evasive Maneuvers 1 for −2', 3, null],
      ['The die shows 6, and is modified to 4: miss', null, 'KARA_THRACE'],
    ]);
  });

  it("leads a roll's line with who rolls it, not with who acts", () => {
    const chosen = (scopeId: number, playerNumber: number, character: string) =>
      scope(scopeId, 'SelectCharacterEvent', null, shown({ kind: 'PlayerFact.CharacterSelected', playerNumber, character }));
    const started = (scopeId: number, roller: number | null) =>
      scope(scopeId, 'OpenInterruptWindowEvent', null, shown({ kind: 'GameFact.DieRollStarted', rollFor: { kind: 'ATTACK_ON_RAIDER', steps: [3], source: null }, roller }));
    // player 2 acts in every one of these scopes
    const rolled = (scopeId: number) => ({ ...scope(scopeId, 'RollDieEvent', null, shown({ kind: 'GameFact.DieRolled', value: 5 })), actor: 2 }) as LogEntry;
    const closed = (scopeId: number, ...facts: FactProjection[]) => ({ ...scope(scopeId, 'CloseInterruptWindowEvent', null, ...facts), actor: 2 }) as LogEntry;
    const bestOfTheBest = { type: 'BEST_OF_THE_BEST', value: 5 } as unknown as SkillCard;
    const hotshot = { playerNumber: 1, ability: 'HOTSHOT', card: { type: 'REPAIR', value: 2 }, result: null };
    const lines = logStory(
      [
        chosen(1, 1, 'LOUANNE_KAT_KATRAINE'),
        chosen(2, 2, 'KARA_STARBUCK_THRACE'),
        chosen(3, 3, 'WILLIAM_ADAMA'),
        // the current player rolls for the Cylon ships
        started(4, 1),
        rolled(5),
        // her "Hotshot" sets the face as the window closes
        started(6, 1),
        closed(7, shown({ kind: 'InterruptFact.RollAbilityResolved', ability: hotshot }), shown({ kind: 'PlayerFact.AbilityUsed', playerNumber: 1, ability: 'HOTSHOT' }), shown({ kind: 'GameFact.DieRollReplaced', value: 4, fixed: true })),
        // whoever plays "Best of the Best" takes the roll, and her "Hotshot" with it
        started(8, 1),
        closed(
          9,
          shown({ kind: 'GameFact.DieRollerChanged', playerNumber: 3 }),
          shown({ kind: 'InterruptFact.InterruptCardResolved', card: { playerNumber: 3, card: bestOfTheBest, calculationsModifier: null } }),
          shown({ kind: 'GameFact.DieRollCardPlayed', card: 'BEST_OF_THE_BEST', modifier: 0 }),
          shown({ kind: 'InterruptFact.RollAbilityWithdrawn', ability: hotshot }),
        ),
        rolled(10),
        // a journal from before the rolls named their player
        started(11, null),
        rolled(12),
      ],
      CONTEXT,
    )
      .flatMap((turn) => turn.steps.flatMap((step) => step.lines))
      .filter((line) => line.entry.kind === 'ScopeLog' && line.entry.event !== 'SelectCharacterEvent');

    expect(lines.map((line) => [lineText(line), line.actor, line.character])).toEqual([
      ['The die shows 5: hit', null, 'LOUANNE_KAT_KATRAINE'],
      ['uses Hotshot', 1, 'LOUANNE_KAT_KATRAINE'],
      ['The roll counts as 4: hit', null, 'LOUANNE_KAT_KATRAINE'],
      ['plays Best of the Best 5', 3, 'WILLIAM_ADAMA'],
      ['uses Hotshot with Repair 2, which goes back to the hand', 1, 'LOUANNE_KAT_KATRAINE'],
      ['The die shows 5', null, 'WILLIAM_ADAMA'],
      ['The die shows 5: hit', null, 'KARA_STARBUCK_THRACE'],
    ]);
  });

  it("names what a roll's result does, for the fleet's good or bad", () => {
    const outcome = (roll: RollLabel) => {
      const parts = rollOutcomeParts(roll);
      return parts && [partsText(parts), parts.find((part) => part.tone)?.tone];
    };
    expect(outcome({ source: 'BOMB_THREAT', steps: [5], outcome: 0 })).toEqual(['fail', 'bad']);
    expect(outcome({ source: 'ARMORY', steps: [7], outcome: 1 })).toEqual(['success', 'good']);
    // the Cylons' location: a low roll damages Galactica
    expect(outcome({ source: 'BASESTAR_BRIDGE_GALACTICA_DAMAGE', steps: [3], outcome: 0 })).toEqual(['hit', 'bad']);
    expect(outcome({ kind: 'RAIDER_ATTACK', steps: [8], outcome: 0 })).toEqual(['miss', 'good']);
    expect(outcome({ kind: 'ATTACK_ON_RAIDER', steps: [3], outcome: 1 })).toEqual(['hit', 'good']);
    // with a basestar in the area, and without
    expect(outcome({ source: 'NUKE', steps: [3, 7, 8], outcome: 2 })).toEqual(['basestar and 3 raiders destroyed', 'good']);
    expect(outcome({ source: 'NUKE', steps: [7, 8], outcome: 0 })).toEqual(['no effect', undefined]);
    expect(outcome({ kind: 'CYLON_FLEET_PLACEMENT', steps: [2, 3, 4, 5, 7], outcome: 4 })).toEqual(['Cylon Fleet space 5–6', undefined]);
    // "Best of the Best" makes the result a count, one outcome says nothing, and an unknown source neither
    expect(outcome({ kind: 'ATTACK_ON_RAIDER', steps: null, outcome: null })).toBeNull();
    expect(outcome({ source: 'BASESTAR_BRIDGE_GALACTICA_DAMAGE', steps: [], outcome: 0 })).toBeNull();
    expect(outcome({ kind: 'OTHER', steps: [6], outcome: 1 })).toBeNull();
  });

  it('signs a change of the roll or the difficulty, a rise too', () => {
    const words = (fact: FactProjection) => factSentences([fact], CONTEXT).map((one) => partsText(one.parts));
    expect(words(shown({ kind: 'GameFact.DieRollCardPlayed', card: 'CALCULATIONS', modifier: 1 }))).toEqual(['Calculations changes the roll by +1']);
    expect(words(shown({ kind: 'GameFact.DieRollCardPlayed', card: 'CALCULATIONS', modifier: -1 }))).toEqual(['Calculations changes the roll by −1']);
    expect(words(shown({ kind: 'SkillCheckFact.DifficultyAdjusted', delta: 3 }))).toEqual(['The difficulty changes by +3']);
  });

  describe("the Ionian Nebula's trauma, allies and Trial", () => {
    const words = (...facts: FactProjection[]) => factSentences(facts, CONTEXT).map((one) => partsText(one.parts));
    const hidden = (fact: string, extra: Record<string, unknown>) =>
      ({ kind: 'Hidden', fact, playerNumber: null, otherPlayerNumber: null, deck: null, pile: null, skillCheckPile: null, count: 1, location: null, ...extra }) as unknown as FactProjection;

    it("names a token's kind to its player and only the draw to the others", () => {
      expect(words(shown({ kind: 'TraumaFact.TokenDrawn', playerNumber: 1, token: 'BENEVOLENT', from: null }))).toEqual(['Player 1 draws a benevolent trauma token']);
      expect(words(hidden('TraumaFact.TokenDrawn', { playerNumber: 1 }))).toEqual(['Player 1 draws a trauma token']);
      expect(words(hidden('TraumaFact.TokenDrawn', { playerNumber: 1, location: 'SICKBAY' }))).toEqual(['Player 1 takes the trauma token on Sickbay']);
      expect(words(hidden('TraumaFact.TokensDiscarded', { playerNumber: 2, count: 2 }))).toEqual(['Player 2 discards 2 trauma tokens: 2 face down']);
      expect(words(shown({ kind: 'TraumaFact.TokensDiscarded', playerNumber: 2, tokens: ['ANTAGONISTIC', 'BENEVOLENT'] }))).toEqual(['Player 2 discards 2 trauma tokens: benevolent and antagonistic']);
    });

    it('tells an encounter with the token it revealed, and a Crossroads Card with the token played on it', () => {
      // who placed the token: a player, fate for a pool token, nobody where none was left in the pool
      expect(words(shown({ kind: 'AllyFact.AllyEncountered', playerNumber: 1, card: 'SAUL_TIGH', token: 'ANTAGONISTIC', placedBy: 2 }))).toEqual([
        'Player 1 encounters Saul Tigh and reveals an antagonistic token, placed by Player 2',
      ]);
      expect(words(shown({ kind: 'AllyFact.AllyEncountered', playerNumber: 1, card: 'SAUL_TIGH', token: 'BENEVOLENT', placedBy: null }))).toEqual([
        'Player 1 encounters Saul Tigh and reveals a benevolent token, placed by fate',
      ]);
      expect(words(shown({ kind: 'AllyFact.AllyEncountered', playerNumber: 1, card: 'SAUL_TIGH', token: null, placedBy: null }))).toEqual(['Player 1 encounters Saul Tigh']);
      expect(words(shown({ kind: 'CrossroadsFact.CardRevealed', playerNumber: 3, card: 'THE_OPERA_HOUSE', token: null }))).toEqual(['Player 3 reveals The Opera House']);
      expect(words(hidden('CrossroadsFact.CardDealt', { playerNumber: 2 }))).toEqual(['Player 2 is dealt a Crossroads Card']);
    });

    it('tells who is eliminated', () => {
      expect(words(shown({ kind: 'PlayerFact.Eliminated', playerNumber: 4 }))).toEqual(['Player 4 is out of the game']);
    });

    it('names only the ally a draw places and its location, and pictures neither the location, the deck nor the allies set aside', () => {
      const drawn = hidden('DeckFact.CardsDrawn', { deck: 'ALLY' });
      const entry = {
        ...scope(
          1,
          'DrawAllyEvent',
          null,
          drawn,
          shown({ kind: 'AllyFact.AllySkipped', card: 'TOM_ZAREK', reason: 'CHARACTER_IN_PLAY' }),
          drawn,
          shown({ kind: 'AllyFact.AllyPlaced', card: 'SAUL_TIGH', location: 'COMMAND', drawnBy: 1 }),
        ),
        details: { kind: 'DrawAllyEvent', playerNumber: 1, ownToken: true },
      } as unknown as LogEntry;
      const lines = logStory([entry], CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));
      expect(lines.map((line) => [lineText(line), line.art.map((art) => art.key)])).toEqual([['draws a new ally: Saul Tigh at Command', []]]);
    });

    it('tells where each of the first allies joins the board', () => {
      const placed = (card: string, location: string) => shown({ kind: 'AllyFact.AllyPlaced', card, location, drawnBy: null });
      const deal = scope(1, 'DealStartingAlliesEvent', null, placed('SAUL_TIGH', 'COMMAND'), placed('TOM_ZAREK', 'ADMINISTRATION'), placed('ELLEN_TIGH', 'ARMORY'));
      const entry = { ...deal, details: { kind: 'DealStartingAlliesEvent' } } as unknown as LogEntry;
      const lines = logStory([entry], CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));
      expect(lines.map(lineText)).toEqual(['The first allies join the board: Saul Tigh at Command, Tom Zarek at the Administration and Ellen Tigh at the Armory']);
    });

    // each line with its pictures in brackets, as the log shows them
    const pictured = (entries: LogEntry[]) =>
      logStory(entries, { ...CONTEXT, iconOf: partIcon })
        .flatMap((turn) => turn.steps.flatMap((one) => one.lines))
        .map((line) => `${line.actor ?? '-'}: ${line.words.map((part) => `${part.icon?.count ? `${part.icon.count}×` : ''}${part.icon ? `[${part.icon.key.replace(/^.*\//, '')}]` : ''}${part.text}`).join('')}${line.art.map((art) => ` <${art.key}>`).join('')}`);
    const scoped = (scopeId: number, parentId: number, details: Record<string, unknown>, ...facts: FactProjection[]) =>
      ({ ...scope(scopeId, String(details.kind), null, ...facts), parentId, details }) as unknown as LogEntry;
    const own = (token: string, from: string | null = null) => shown({ kind: 'TraumaFact.TokenDrawn', playerNumber: 2, token, from });
    const faceDown = (location: string | null = null) => hidden('TraumaFact.TokenDrawn', { playerNumber: 2, location });
    const disaster = shown({ kind: 'TraumaFact.TokenRevealed', playerNumber: 2, token: 'DISASTER' });
    const disasterBack = shown({ kind: 'TraumaFact.TokensDiscarded', playerNumber: 2, tokens: ['DISASTER'] });

    it('tells an encounter by its fact: the ally, the token it reveals and who placed it', () => {
      const encounter = (token: string | null, placedBy: number | null) =>
        pictured([
          scoped(
            1,
            0,
            { kind: 'EncounterAllyEvent', playerNumber: 2, card: 'ANASTASIA_DEE_DUALLA' },
            shown({ kind: 'AllyFact.AllyEncountered', playerNumber: 2, card: 'ANASTASIA_DEE_DUALLA', token, placedBy }),
            shown({ kind: 'AllyFact.AllyRemoved', card: 'ANASTASIA_DEE_DUALLA', reason: 'ENCOUNTERED' }),
          ),
        ]);
      expect(encounter('ANTAGONISTIC', null)).toEqual(['2: encounters [ANASTASIA_DEE_DUALLA]Anastasia "Dee" Dualla and reveals [ANTAGONISTIC]an antagonistic token, placed by fate']);
      expect(encounter('BENEVOLENT', 3)).toEqual(['2: encounters [ANASTASIA_DEE_DUALLA]Anastasia "Dee" Dualla and reveals [BENEVOLENT]a benevolent token, placed by Player 3']);
      expect(encounter(null, null)).toEqual(['2: encounters [ANASTASIA_DEE_DUALLA]Anastasia "Dee" Dualla']);
    });

    it("tells each of a player's own starting tokens, and only the count of the others'", () => {
      const draws = { kind: 'DrawStartingTraumaEvent', playerNumber: 2 };
      expect(pictured([scoped(1, 0, draws, own('BENEVOLENT'), own('ANTAGONISTIC'), own('BENEVOLENT'))])).toEqual(['2: draws 3 starting trauma tokens: [BENEVOLENT][BENEVOLENT][ANTAGONISTIC]']);
      expect(pictured([scoped(1, 0, draws, faceDown(), faceDown(), faceDown())])).toEqual(['2: draws 3 starting trauma tokens: 3×[TRAUMA]']);
    });

    it('tells the starting tokens of several players in one line, with those the viewer sees', () => {
      const draws = (playerNumber: number) => ({ kind: 'DrawStartingTraumaEvent', playerNumber });
      const lines = logStory([scoped(1, 0, draws(1), faceDown(), faceDown(), faceDown()), scoped(2, 0, draws(2), own('BENEVOLENT'), own('ANTAGONISTIC'), own('BENEVOLENT'))], CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

      expect(lines.map(lineText)).toEqual(['Player 1 and Player 2 (benevolent, benevolent and antagonistic) draw 3 starting trauma tokens each']);
    });

    it('tells a disaster among the starting tokens apart, and the tokens drawn after it', () => {
      const draws = { kind: 'DrawStartingTraumaEvent', playerNumber: 2 };
      expect(pictured([scoped(1, 0, draws, own('BENEVOLENT'), own('DISASTER'), disaster, own('ANTAGONISTIC'), own('ANTAGONISTIC'), disasterBack)])).toEqual([
        '2: draws 1 starting trauma token: [BENEVOLENT]',
        '2: draws [DISASTER]a disaster, which goes back to the pool',
        '2: draws 2 more starting trauma tokens: [ANTAGONISTIC][ANTAGONISTIC]',
      ]);
      expect(pictured([scoped(1, 0, draws, faceDown(), disaster, faceDown(), faceDown(), faceDown(), disasterBack)])).toEqual([
        '2: draws [DISASTER]a disaster, which goes back to the pool',
        '2: draws 3 starting trauma tokens: 3×[TRAUMA]',
      ]);
    });

    // a Cylon's draw goes on after a disaster with the tokens it had left and 2 more (rule 4.5.3): 5 tokens of a draw of 3
    it("tells a Cylon's draw after a disaster by the tokens each part of it took", () => {
      const story = (left: number, drawn: () => FactProjection) =>
        pictured([
          scoped(1, 0, { kind: 'DrawTraumaEvent', playerNumber: 2, count: 3 }, ...Array.from({ length: 3 - left }, drawn), disaster),
          scoped(2, 1, { kind: 'TraumaDisasterEvent', playerNumber: 2, left }),
          scoped(3, 2, { kind: 'DrawTraumaEvent', playerNumber: 2, count: left + 2 }, ...Array.from({ length: left + 2 }, drawn), disasterBack),
        ]);

      expect(story(2, faceDown)).toEqual(['2: draws [DISASTER]a disaster', '2: draws 4 more trauma tokens, the 2 left and 2 for the disaster: 4×[TRAUMA]']);
      expect(story(1, faceDown)).toEqual([
        '2: draws 1 of 3 trauma tokens: [TRAUMA]',
        '2: draws [DISASTER]a disaster',
        '2: draws 3 more trauma tokens, the 1 left and 2 for the disaster: 3×[TRAUMA]',
      ]);
      expect(story(0, () => own('BENEVOLENT'))).toEqual([
        '2: draws 2 of 3 trauma tokens: [BENEVOLENT][BENEVOLENT]',
        '2: draws [DISASTER]a disaster',
        '2: draws 2 more trauma tokens for the disaster: [BENEVOLENT][BENEVOLENT]',
      ]);
    });

    it('tells a draw the empty pool ends by what it took', () => {
      const draws = { kind: 'DrawTraumaEvent', playerNumber: 2, count: 3 };
      expect(pictured([scoped(1, 0, draws, faceDown(), faceDown())])).toEqual(['2: draws 2 of 3 trauma tokens: 2×[TRAUMA]']);
      expect(pictured([scoped(1, 0, draws)])).toEqual(['2: draws no trauma tokens, the pool is empty']);
    });

    it('shows the token taken on a location, and not the one placed there', () => {
      const takes = { kind: 'TakeLocationTraumaEvent', playerNumber: 2, location: 'BRIG' };
      const placed = shown({ kind: 'TraumaFact.TokenPlacedOnLocation', location: 'BRIG', token: 'ANTAGONISTIC' });
      expect(pictured([scoped(1, 0, takes, own('BENEVOLENT', 'BRIG'), placed)])).toEqual(['2: takes the trauma token on the Brig: [BENEVOLENT]']);
      expect(pictured([scoped(1, 0, takes, faceDown('BRIG'), hidden('TraumaFact.TokenPlacedOnLocation', { location: 'BRIG' }))])).toEqual(['2: takes the trauma token on the Brig: [TRAUMA]']);
      expect(pictured([scoped(1, 0, takes, faceDown('BRIG'), disaster), scoped(2, 1, { kind: 'TraumaDisasterEvent', playerNumber: 2, left: 0 }, disasterBack)])).toEqual([
        '2: takes the trauma token on the Brig, [DISASTER]a disaster',
      ]);
    });

    it('counts the tokens a player discards, his own by their faces', () => {
      const mine = shown({ kind: 'TraumaFact.TokensDiscarded', playerNumber: 2, tokens: ['BENEVOLENT', 'BENEVOLENT'] });
      const theirs = hidden('TraumaFact.TokensDiscarded', { playerNumber: 2, count: 2 });
      const discards = { kind: 'DiscardTraumaEvent', playerNumber: 2, tokens: ['BENEVOLENT', 'BENEVOLENT'], discardLimit: null };
      expect(pictured([scoped(1, 0, discards, mine)])).toEqual(['2: discards 2 trauma tokens: [BENEVOLENT][BENEVOLENT]']);
      expect(pictured([scope(1, 'DiscardTraumaEvent', null, theirs)])).toEqual(['2: discards 2 trauma tokens: 2×[TRAUMA]']);
      expect(pictured([scoped(1, 0, { kind: 'DiscardRandomTraumaEvent', playerNumber: 2, count: 1 }, hidden('TraumaFact.TokensDiscarded', { playerNumber: 2, count: 1 }))])).toEqual([
        '2: discards 1 trauma token at random: [TRAUMA]',
      ]);
      expect(pictured([scoped(1, 0, { kind: 'ExecuteEvent', playerNumber: 2 }, theirs)])).toEqual(['2: is executed', '2: discards 2 trauma tokens: 2×[TRAUMA]']);
    });

    it('shows the back of a token put on an ally or played face down', () => {
      const put = { ...scope(1, 'PlaceTraumaOnAllyEvent', null, hidden('TraumaFact.TokenPlacedOnAlly', { playerNumber: 2, location: 'COMMAND' })), actor: 2 } as LogEntry;
      const plays = { ...scope(2, 'PlayCrossroadsTokenEvent', null, hidden('CrossroadsFact.TokenPlayed', { playerNumber: 2 })), actor: 2 } as LogEntry;
      expect(pictured([put, plays])).toEqual(['2: puts [TRAUMA]a trauma token on the new ally', '2: plays [TRAUMA]a trauma token face down']);
    });

    it('tells the Trial by what each player shows and discards', () => {
      const tokens = (kind: string, playerNumber: number, ...of: string[]) => shown({ kind: `CrossroadsFact.${kind}`, playerNumber, tokens: of });
      const trial = scoped(
        1,
        0,
        { kind: 'TrialEvent' },
        shown({ kind: 'CrossroadsFact.TrialCleared' }),
        tokens('TrialTokensShown', 1, 'ANTAGONISTIC', 'BENEVOLENT', 'ANTAGONISTIC', 'BENEVOLENT'),
        tokens('TrialTokensShown', 3, 'ANTAGONISTIC', 'ANTAGONISTIC', 'ANTAGONISTIC'),
        tokens('TrialTokensShown', 4, 'ANTAGONISTIC', 'BENEVOLENT', 'ANTAGONISTIC', 'ANTAGONISTIC'),
        tokens('TrialTokensDiscarded', 1, 'BENEVOLENT', 'BENEVOLENT'),
        tokens('TrialTokensDiscarded', 4, 'BENEVOLENT'),
        tokens('TrialTokensDiscarded', 1, 'ANTAGONISTIC', 'ANTAGONISTIC'),
      );
      expect(pictured([trial])).toEqual([
        '-: The Trial',
        '1: shows 4 trauma tokens: [BENEVOLENT][BENEVOLENT][ANTAGONISTIC][ANTAGONISTIC], and discards them all',
        '3: shows 3 trauma tokens: [ANTAGONISTIC][ANTAGONISTIC][ANTAGONISTIC]',
        '4: shows 4 trauma tokens: [BENEVOLENT][ANTAGONISTIC][ANTAGONISTIC][ANTAGONISTIC], and discards 1: [BENEVOLENT]',
      ]);
    });
  });

  describe("the New Caprica board's tokens and stacks", () => {
    const words = (...facts: FactProjection[]) => factSentences(facts, CONTEXT).map((one) => partsText(one.parts));
    const hidden = (fact: string) =>
      ({ kind: 'Hidden', fact, playerNumber: 1, otherPlayerNumber: null, deck: null, pile: null, skillCheckPile: null, count: 1, location: null }) as unknown as FactProjection;
    const ship = { id: 2001, fuelCost: 1, moraleCost: 0, populationCost: 1 };
    const linesOf = (...entries: LogEntry[]) => logStory(entries, CONTEXT).flatMap((turn) => turn.steps.flatMap((step) => step.lines));

    // only the Cylon at the "Shipyard" knows the ship he saw and where it went
    it('tells the others that a Cylon looked at a ship, not which one nor where he put it', () => {
      expect(words(shown({ kind: 'NewCapricaFact.LockedShipSeen', playerNumber: 1, ship }), shown({ kind: 'NewCapricaFact.LockedShipPutBack', playerNumber: 1, onTop: false }))).toEqual([
        'Player 1 looks at the top Locked Civilian Ship: a civilian ship carrying 1 fuel and 1 population',
        'Player 1 puts it at the bottom of the Locked Civilian Ships',
      ]);
      expect(words(hidden('NewCapricaFact.LockedShipSeen'), hidden('NewCapricaFact.LockedShipPutBack'))).toEqual([
        'Player 1 looks at the top Locked Civilian Ship',
        'Player 1 puts it back onto the Locked Civilian Ships',
      ]);
      expect(lineText(linesOf(scope(1, 'PlaceLockedShipEvent', null, hidden('NewCapricaFact.LockedShipPutBack')))[0])).toBe('puts the ship back onto the Locked Civilian Ships');
    });

    it('tells an activation of the occupation forces token by token', () => {
      expect(words(
        shown({ kind: 'NewCapricaFact.OccupationForceLeft', from: 'SHIPYARD' }),
        shown({ kind: 'NewCapricaFact.OccupationForceMoved', from: 'OCCUPATION_AUTHORITY', to: 'BREEDERS_CANYON' }),
        shown({ kind: 'NewCapricaFact.OccupationForceDestroyed', location: 'SHIPYARD' }),
      )).toEqual([
        'An occupation force leaves the Shipyard and destroys a civilian ship',
        "An occupation force moves from Occupation Authority to Breeder's Canyon",
        'An occupation force on the Shipyard is destroyed',
      ]);
    });

    it("tells Galactica's return and its leaving", () => {
      expect(words(shown({ kind: 'NewCapricaFact.GalacticaReturned' }), shown({ kind: 'NewCapricaFact.GalacticaLeft' }))).toEqual([
        'Galactica jumps back into orbit over New Caprica',
        'Galactica leaves New Caprica, and what stays behind is lost',
      ]);
    });

    it("words the detention's three outcomes", () => {
      const outcome = (result: number, outcome: number) => partsText(rollOutcomeParts({ source: 'DETAIN_HUMAN', steps: [4, 8], kind: 'OTHER', value: result, result, outcome }) ?? []);
      expect([outcome(3, 0), outcome(4, 1), outcome(8, 2)]).toEqual(['sent to Detention', 'sent to the Medical Center', 'no effect']);
    });
  });
});

describe('the cards a line names', () => {
  const linesOf = (...entries: LogEntry[]) => logStory(entries, { ...CONTEXT, artOf: partArt }).flatMap((turn) => turn.steps.flatMap((step) => step.lines));
  const hidden = (fact: string, rest: Record<string, unknown>) =>
    ({ kind: 'Hidden', fact, playerNumber: null, otherPlayerNumber: null, deck: null, pile: null, skillCheckPile: null, count: 1, ...rest }) as unknown as FactProjection;
  const event = (scopeId: number, details: Record<string, unknown>, ...facts: FactProjection[]) => ({ ...scope(scopeId, String(details.kind), null, ...facts), details }) as unknown as LogEntry;

  it('are those the viewer sees, after the words that count them', () => {
    const draws = { kind: 'DrawSkillCardsEvent', playerNumber: 1, selection: { POLITICS: 1 } };
    const [own, theirs] = linesOf(
      event(1, draws, shown({ kind: 'DeckFact.CardsDrawn', deck: 'POLITICS', cards: [POLITICS_2] }), shown({ kind: 'PlayerFact.CardsGained', playerNumber: 1, pile: 'SKILL', cards: [POLITICS_2] })),
      event(2, { kind: 'DrawMutinyCardEvent', playerNumber: 1 }, hidden('DeckFact.CardsDrawn', { deck: 'MUTINY' }), hidden('PlayerFact.CardsGained', { playerNumber: 1, pile: 'MUTINY' })),
    );

    expect([own, theirs].map(lineText)).toEqual(['draws 1 Politics card: Consolidate Power 2', 'draws a Mutiny Card']);
  });

});
