// What the game waits for, in words: who is asked, and what about. The topic is the event that queued the input, as the
// log shows it (`Topic` in the projection); a secret input says only that someone may play a card, and what for.
import { eventParts, partsText, stagedPart, typeLabel, unnamedSource, windowParts, type LabelContext, type Part, type WindowWords } from './describe';
import type { Decide, Followup, InputProjection, PublicOffer, Topic } from '../wire/types';

// what a topic is about, where the event's own words would read oddly as a reason to wait
const TOPICS: Record<string, string> = {
  StartGameEvent: 'Setting up the game',
  // the ban before: each queues the next
  BanCharacterEvent: 'Setting up the game',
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
  // it asks for the cards into the check, which its words ("The cards played before the skill check take effect") don't
  // say the reason for
  ResolveCardsBeforeSkillCheckEvent: 'The skill check',
  // it asks only whom it can't give the cards he picked
  DrawPickedCardsEvent: 'Too few cards are left of the colors picked: pick again',
  DamageBattlestarEvent: 'A hit on the battlestars',
  ActivateRaiderAreasEvent: 'The raiders activate one area at a time',
};

// what a choice asks, for whoever waits for it, where its topic doesn't say: only the chooser sees its options (they
// may tell what he holds), and a step's name says no more than the turn panel's steps
const CHOICES: Record<string, string> = {
  MovementStepEvent: 'Move or pass',
  ActionStepEvent: 'Take an action or pass',
  // a viper to attack or a civilian ship to destroy
  ActivateRaiderEvent: "Choose the raider's target",
};

// the topics whose pause shows where its player stands: the Movement step moves him from there
const PLACED_TOPICS = new Set(['MovementStepEvent']);

// what a secret input is about: the event that asked everyone it asks
const SECRET_TOPICS: Record<string, string> = {
  OpenInterruptWindowEvent: 'Someone may play an interrupt card or use an ability',
  ReopenInterruptWindowEvent: 'Someone may still play an interrupt card or use an ability',
  // its window asks again, whoever holds another one
  TakeBackChangeOfPlansEvent: 'Someone may play Change of Plans',
  MakeSkillCheckEvent: 'Someone may play cards before the skill check',
};

// the interrupt windows of a skill check, which take one card each
const SECRET_WINDOWS: Record<string, string> = {
  BeforeSkillCheckMade: 'Someone may play Political Prowess',
  AfterStrengthTotaled: 'Someone may play Declare Emergency',
  AfterSkillCheckPassed: 'Someone may play Change of Plans',
};

// the windows' own topics, for whom they ask
const WINDOW_WORDS: Record<string, string> = {
  OpenInterruptWindowEvent: 'Interrupt cards may be played',
  ReopenInterruptWindowEvent: 'Cards and abilities may still be played',
};

// a window about a die roll also says the roll ("… before the die roll for Food Rationing"), which everyone sees
function secretTopic(topic: Topic | null | undefined, context: LabelContext): Part[] {
  const window = (topic?.details as unknown as { window?: WindowWords | null } | null)?.window;
  const words = SECRET_WINDOWS[window?.kind ?? ''] ?? SECRET_TOPICS[topic?.event ?? ''] ?? 'Someone may play a card';
  if (!WINDOW_WORDS[topic?.event ?? ''] || !window || SECRET_WINDOWS[window.kind ?? '']) {
    return [{ text: words }];
  }
  return [{ text: `${words} ` }, ...windowParts(window, context)];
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
  if (WINDOW_WORDS[event] && details) {
    const window = details.window as WindowWords | null;
    return [{ text: `${WINDOW_WORDS[event]} ` }, ...windowParts(window, context)];
  }
  if (TOPICS[event]) {
    return [{ text: TOPICS[event] }];
  }
  return details ? eventParts(details, context) : [{ text: typeLabel(event) }];
}

export interface Pause {
  heading: string;
  // the player the heading names, whose portrait leads it; null when it names nobody, or counts several
  player: number | null;
  // what for, its names with their images; null when nothing more is known
  line: Part[] | null;
  // the Location the player stands on, beside the line where the pause is about leaving it; null elsewhere
  location: string | null;
}

export function pauseOf(input: InputProjection | null | undefined, context: LabelContext): Pause {
  switch (input?.kind) {
    case 'Decide':
      return {
        heading: `${context.playerName(input.player)} decides`,
        player: input.player,
        line: decisionLine(input.action, input.topic, context, asksForAbility(input)),
        location: locationIn(input.topic, input.player, context),
      };
    case 'Choose':
      return {
        heading: `${context.playerName(input.player)} chooses`,
        player: input.player,
        line: chooserLine(input.options, input.topic, context),
        location: locationIn(input.topic, input.player, context),
      };
    case 'WaitingFor': {
      const players = input.players ?? [];
      // several pick at once, whom the turn panel lists with what the others picked
      if (players.length !== 1) {
        return { heading: `Waiting for ${players.length} players`, player: null, line: decisionLine(input.action, input.topic, context), location: null };
      }
      const [player] = players;
      const name = context.playerName(player);
      const location = locationIn(input.topic, player, context);
      // a choice has no action
      return input.action
        ? { heading: `Waiting for ${name}`, player, line: decisionLine(input.action, input.topic, context), location }
        : { heading: `Waiting for ${name} to choose`, player, line: choiceLine(input.offers, input.topic, context), location };
    }
    case 'Waiting':
      // who holds a card stays unknown: the topic is the same for everyone asked
      return { heading: 'Waiting', player: null, line: secretTopic(input.topic, context), location: null };
    default:
      return { heading: 'The game is over', player: null, line: null, location: null };
  }
}

/**
 * The names the pause line says: the action it asks, and its topic. A title under it that says one of them again is
 * left out.
 */
export function pauseTitles(input: InputProjection | null | undefined, context: LabelContext): string[] {
  if (input?.kind !== 'Decide' && input?.kind !== 'Choose' && input?.kind !== 'WaitingFor') {
    return [];
  }
  const action = input.kind === 'Choose' ? null : input.action;
  return [action ? typeLabel(action) : null, topicLabel(input.topic, context)].filter((title): title is string => title !== null);
}

// Whether the question for a player's interrupt cards takes his ability on the roll too, which its answers say.
function asksForAbility(input: Decide): boolean {
  return (input.answers?.events ?? []).some((event) => event?.kind === 'PlayInterruptCardEvent' && event.ability !== null && event.ability !== undefined);
}

function locationIn(topic: Topic | null | undefined, player: number, context: LabelContext): string | null {
  return topic?.event && PLACED_TOPICS.has(topic.event) ? (context.locationOf?.(player) ?? null) : null;
}

// "Draw Skill Cards · Receive Skills step", the same for the player asked and whoever waits for him
function decisionLine(action: string | null, topic: Topic | null | undefined, context: LabelContext, orAbility = false): Part[] | null {
  const about = topicParts(topic, context);
  const asked = action ? [stagedPart(typeLabel(action) + (orAbility ? ' or use an ability' : ''), action)] : null;
  return asked && about ? [...asked, { text: ' · ' }, ...about] : (asked ?? about);
}

// "Politically Adroit: The Movement step ends", for whoever chooses: the ability or the Quorum Card all his options but
// the pass come from, where the topic doesn't name it
function chooserLine(options: (Followup | null)[] | null | undefined, topic: Topic | null | undefined, context: LabelContext): Part[] | null {
  const about = topicParts(topic, context);
  const sources = (options ?? []).flatMap((option) => {
    const event = option?.kind === 'Single' ? (option.event as unknown as Record<string, unknown> | null) : null;
    if (event?.kind === 'NoOpEvent') {
      return [];
    }
    const asks = event?.kind === 'PlayerDecisionEvent';
    const kind = asks ? event.action : event?.kind;
    return [typeof kind === 'string' ? unnamedSource(kind, asks ? null : event, about ?? [], context) : null];
  });
  const source = sources[0];
  if (!source || sources.some((other) => other?.text !== source.text)) {
    return about;
  }
  return about ? [source, { text: ': ' }, ...about] : [source];
}

// "May use Secret Destiny · Crisis step": the abilities and the Quorum Cards in play it offers, where the topic doesn't
// name them
function choiceLine(offers: PublicOffer[] | null | undefined, topic: Topic | null | undefined, context: LabelContext): Part[] | null {
  const asks = topic?.event ? CHOICES[topic.event] : undefined;
  const about = asks ? [{ text: asks }] : topicParts(topic, context);
  const offered = (offers ?? []).flatMap((offer) => {
    const source = offer.event ? unnamedSource(offer.event, null, about ?? [], context) : null;
    return source ? [offer.optional ? [{ text: 'May use ' }, source] : [source]] : [];
  });
  const said = about ? [...offered, about] : offered;
  return said.length > 0 ? said.flatMap((parts, index) => (index === 0 ? parts : [{ text: ' · ' }, ...parts])) : null;
}

