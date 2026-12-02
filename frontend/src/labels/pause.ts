// What the game waits for, in words: who is asked, and what about. The topic is the event that queued the input, as the
// log shows it (`Topic` in the projection); a secret input says only that someone may play a card, and what for.
import { eventParts, partsText, typeLabel, unnamedSource, windowLabel, type LabelContext, type Part } from './describe';
import type { InputProjection, Topic } from '../wire/types';

// what a topic is about, where the event's own words would read oddly as a reason to wait
const TOPICS: Record<string, string> = {
  StartGameEvent: 'Setting up the game',
  ReceiveStartingSkillsEvent: 'Starting Skill Cards',
  ReceiveSkillsStepEvent: 'Receive Skills step',
  MovementStepEvent: 'Movement step',
  ActionStepEvent: 'Action step',
  CrisisStepEvent: 'Crisis step',
  ActivateCylonShipsStepEvent: 'Activate Cylon Ships step',
  PrepareForJumpStepEvent: 'Prepare for Jump step',
  DiscardStepEvent: 'Discard step',
  MakeSkillCheckEvent: 'The skill check',
  RevealCardsBeforeSkillCheckEvent: 'The skill check',
  DamageBattlestarEvent: 'A hit on the battlestars',
  ActivateRaiderAreasEvent: 'The raiders activate one area at a time',
};

// what a secret input is about: the event that asked everyone it asks
const SECRET_TOPICS: Record<string, string> = {
  OpenInterruptWindowEvent: 'Someone may play an interrupt card or use an ability',
  MakeSkillCheckEvent: 'Someone may play cards before the skill check',
};

// the interrupt windows of a skill check, which take one card each
const SECRET_WINDOWS: Record<string, string> = {
  BeforeSkillCheckMade: 'Someone may play Political Prowess',
  AfterStrengthTotaled: 'Someone may play Declare Emergency',
  AfterSkillCheckPassed: 'Someone may play Change of Plans',
};

function secretTopic(topic: Topic | null | undefined): string {
  const window = (topic?.details as unknown as { window?: { kind?: string } | null } | null)?.window;
  return SECRET_WINDOWS[window?.kind ?? ''] ?? SECRET_TOPICS[topic?.event ?? ''] ?? 'Someone may play a card';
}

/**
 * The topic in parts, led by the card or ability it comes from when its own words don't name it: "Forward Thinker: Lee
 * Adama may activate his location". Null without a topic.
 */
export function topicParts(topic: Topic | null | undefined, context: LabelContext): Part[] | null {
  if (!topic?.event) {
    return null;
  }
  const details = topic.details as unknown as Record<string, unknown> | null;
  const words = ownWords(topic.event, details, context);
  const source = unnamedSource(topic.event, details, words, context);
  return source ? [source, { text: ': ' }, ...words] : words;
}

export function topicLabel(topic: Topic | null | undefined, context: LabelContext): string | null {
  const parts = topicParts(topic, context);
  return parts ? partsText(parts) : null;
}

function ownWords(event: string, details: Record<string, unknown> | null, context: LabelContext): Part[] {
  if (event === 'OpenInterruptWindowEvent' && details) {
    const window = details.window as { kind?: string } | null;
    return [{ text: `Interrupt cards may be played ${windowLabel(window?.kind)}` }];
  }
  if (TOPICS[event]) {
    return [{ text: TOPICS[event] }];
  }
  return details ? eventParts(details, context) : [{ text: typeLabel(event) }];
}

export interface Pause {
  heading: string;
  // the player the heading names, whose portrait leads it; null when it names nobody
  player: number | null;
  // what for, its names with their images; null when nothing more is known
  line: Part[] | null;
}

export function pauseOf(input: InputProjection | null | undefined, context: LabelContext): Pause {
  switch (input?.kind) {
    case 'Decide': {
      const topic = topicParts(input.topic, context);
      const action = input.action ? [{ text: typeLabel(input.action) }] : null;
      const line = action && topic ? [...action, { text: ' · ' }, ...topic] : (action ?? topic);
      return { heading: `${context.playerName(input.player)} decides`, player: input.player, line };
    }
    case 'Choose':
      return { heading: `${context.playerName(input.player)} chooses`, player: input.player, line: topicParts(input.topic, context) };
    case 'WaitingFor':
      return { heading: `Waiting for ${context.playerName(input.player)}`, player: input.player, line: topicParts(input.topic, context) };
    case 'Waiting':
      // who holds a card stays unknown: the topic is the same for everyone asked
      return { heading: 'Waiting', player: null, line: [{ text: secretTopic(input.topic) }] };
    default:
      return { heading: 'The game is over', player: null, line: null };
  }
}

export function pauseLineText(pause: Pause): string | null {
  return pause.line ? partsText(pause.line) : null;
}
