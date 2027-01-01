// Why the fleet gains or loses a resource, for the tag of the log's line: the change says only how much, and the line that
// says why may be far above it, folded away, or about a card that left the skill check since.
import { eventSource, LOSS_CAUSES, sourcePart, type LabelContext, type Part } from '../../labels/describe';
import { factKind } from '../../labels/facts';
import { recordNamed, type SourceRef } from '../../wire/schema';
import type { ScopeLog } from '../../wire/types';

const CHECK_RESULT = new Set(['ResolveSkillCheckResultEvent', 'ResolveSkillCheckFailRestEvent', 'ResolveConsequencesEvent']);

// Played in an interrupt window, whose scopes lead up to the attack it answers.
const INTERRUPT_RESULTS: Record<string, SourceRef> = {
  MajorVictoryResultEvent: { enum: 'SkillCardType', constant: 'MAJOR_VICTORY' },
};

/**
 * @param lost      whether the fleet loses the resource
 * @param scopes    the scopes of the log so far by their ids, where the parents are found
 * @param checkType the skill check under way
 * @returns the card, ability or location of the nearest scope that names one, or for a loss what its own scope did to
 *          cost it; null when nothing up to the start of the turn says why
 */
export function resourceCause(entry: ScopeLog, lost: boolean, scopes: ReadonlyMap<number, ScopeLog>, checkType: string | null, context: LabelContext): Part | null {
  const own = lost ? ownCause(entry) : null;
  if (own) {
    return { text: own };
  }
  for (let scope: ScopeLog | undefined = entry; scope && scope.event !== 'StartTurnEvent'; scope = scopes.get(scope.parentId)) {
    const source = namedCause(scope, checkType);
    if (source) {
      return sourcePart(source, context);
    }
  }
  return null;
}

// Whatever card or attack it came from, the line above says what was destroyed, hit or executed.
function ownCause(entry: ScopeLog): string | null {
  switch (entry.event) {
    case 'ExecuteEvent':
      return LOSS_CAUSES.execution;
    case 'EliminatePlayerEvent':
      return LOSS_CAUSES.elimination;
    case 'EndGameEvent':
    case 'CylonsWinEvent':
      return LOSS_CAUSES.personalGoal;
  }
  for (const fact of entry.facts ?? []) {
    const shown = fact.kind === 'Shown' ? (fact.fact as unknown as { to?: string | null; deck?: string | null }) : null;
    if (factKind(fact) === 'ShipFact.ShipMoved' && shown?.to === 'REMOVED') {
      return LOSS_CAUSES.civilianShip;
    }
    // a fuel or a food token leaves the game (rule 11.7.2.1)
    if (factKind(fact) === 'DeckFact.CardsRemovedFromGame' && shown?.deck === 'GALACTICA_DAMAGE') {
      return LOSS_CAUSES.damage;
    }
  }
  return null;
}

function namedCause(scope: ScopeLog, checkType: string | null): SourceRef | null {
  const kind = scope.event ?? '';
  if (CHECK_RESULT.has(kind)) {
    return checkType ? { enum: 'SkillCheckType', constant: checkType } : null;
  }
  if (INTERRUPT_RESULTS[kind]) {
    return INTERRUPT_RESULTS[kind];
  }
  const details = scope.details as unknown as Record<string, unknown> | null;
  const record = recordNamed(kind);
  const source = eventSource(kind, details);
  if (source) {
    return source;
  }
  if (record?.quorumCard) {
    return { enum: 'QuorumCard', constant: record.quorumCard };
  }
  if (record?.mutinyCard) {
    return { enum: 'MutinyCard', constant: record.mutinyCard };
  }
  if (record?.location) {
    return { enum: 'Location', constant: record.location };
  }
  return playedCard(record?.components.find((component) => component.name === 'card')?.type.name, details?.card);
}

// the card an event resolves or plays, a Skill Card by its type
function playedCard(type: string | undefined, card: unknown): SourceRef | null {
  if (type && typeof card === 'string') {
    return { enum: type, constant: card };
  }
  const skillCard = card && typeof card === 'object' ? (card as { type?: string | null }).type : null;
  return skillCard ? { enum: 'SkillCardType', constant: skillCard } : null;
}
