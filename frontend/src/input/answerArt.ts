// The images on an answer's button: what the answer names, the card or ability it comes from, and what it does where
// its fields don't say.
import {
  cardArt,
  characterArt,
  deckBackArt,
  deckPlaceArt,
  deckCards,
  dieArt,
  enumArt,
  isTitleName,
  locationPinArt,
  resourceIconArt,
  shipArt,
  stepIconArt,
  skillBackArt,
  skillColorBackArt,
  skillTypeArt,
  titleArt,
  titleIconArt,
  tokenArt,
  type ArtRef,
  type TitleName,
} from '../art/images';
import { recordArt, unique, type ValueArt } from '../art/refs';
import type { TableContext } from '../table/tableContext';
import { abilityCharacter, isMiracle, recordNamed, type TypeRef } from '../wire/schema';
import type { Followup } from '../wire/types';
import { decisionAction, type Answer, type Move } from './answers';
import { isServerFilled } from './eventModel';

type Found = ArtRef | null;

const title = (name: TitleName): Found => titleIconArt(name);
const back = (deck: string): Found => deckBackArt(deck);
const movement = (): Found => stepIconArt('MOVEMENT');
const action = (): Found => stepIconArt('ACTION');

const KIND_ART: Record<string, () => Found[]> = {
  MoveEvent: () => [movement()],
  LeaveBrigEvent: () => [movement()],
  ActionEvent: () => [action()],
  DrawQuorumCardEvent: () => [back('QUORUM')],
  PoliticalProwessEvent: () => [skillTypeArt('POLITICAL_PROWESS')],
  DrawMutinyCardEvent: () => [back('MUTINY')],
  DrawSkillCardsEvent: () => [skillBackArt()],
  PickDrawEvent: () => [skillBackArt()],
  DrawAndResolveRecklessCardsEvent: () => [skillBackArt()],
  DiscardRandomSkillCardsEvent: () => [skillBackArt()],
  DiscardAllSkillCardsEvent: () => [skillBackArt()],
  PlayFromDestinyDeckEvent: () => [skillBackArt()],
  DiscardFromDestinyDeckEvent: () => [skillBackArt()],
  CylonPowerDrawTreacheryEvent: () => [skillColorBackArt('TREACHERY')],
  DrawDestinationCardsEvent: () => [back('DESTINATION')],
  ChooseDestinationEvent: () => [back('DESTINATION')],
  DrawAndDestroyCivilianShipsEvent: () => [shipArt('CIVILIAN')],
  PresidentTitleActionEvent: () => [title('PRESIDENT'), back('QUORUM')],
  DefendPresidencyEvent: () => [title('PRESIDENT')],
  MakePresidentEvent: () => [title('PRESIDENT')],
  MakeAdmiralEvent: () => [title('ADMIRAL')],
  MakeCagEvent: () => [title('CAG')],
  LaunchNukeEvent: () => [tokenArt('NUKE')],
  DiscardNukeTokenEvent: () => [tokenArt('NUKE')],
  PassCagTitleEvent: () => [title('CAG')],
  CagPilotActionEvent: () => [title('CAG')],
  PlaceCivilianShipEvent: () => [shipArt('CIVILIAN')],
  DamageGalacticaEvent: () => [back('GALACTICA_DAMAGE')],
  DamagePegasusEvent: () => [back('PEGASUS_DAMAGE')],
  CylonPowerDamageGalacticaEvent: () => [back('GALACTICA_DAMAGE')],
  CylonPowerReduceMoraleEvent: () => [resourceIconArt('MORALE')],
  CylonPowerDecreaseJumpTrackEvent: () => [stepIconArt('PREPARE_FOR_JUMP')],
  CylonPowerPlaceCenturionEvent: () => [tokenArt('CENTURION')],
  HumanFleetInfiltrateEvent: () => [titleArt('INFILTRATING')],
  HumanFleetLookAtTopCrisisCardEvent: () => [back('CRISIS')],
  HumanFleetLookAtTopDestinationCardEvent: () => [back('DESTINATION')],
  CapricaDrawAndResolveCrisisCardsEvent: () => [back('CRISIS')],
  CapricaPlaySuperCrisisCardEvent: () => [back('SUPER_CRISIS')],
  ResurrectionShipEvent: () => [back('SUPER_CRISIS')],
  HubDestroyedEvent: () => [back('SUPER_CRISIS')],
  DontTrustAnyoneEvent: () => [back('SUPER_CRISIS')],
  VisionsEvent: () => [back('LOYALTY')],
  ReturnToResurrectionShipEvent: () => [titleArt('INFILTRATING'), locationPinArt('RESURRECTION_SHIP')],
  ForLoveEvent: () => [skillColorBackArt('TREACHERY')],
  ForLoveOnPaidDiscardEvent: () => [skillColorBackArt('TREACHERY')],
};

const placeArt = (event: Answer): Found[] => [
  ...(Array.isArray(event.top) && event.top.length > 0 ? [deckPlaceArt('DECK_TOP')] : []),
  ...(Array.isArray(event.bottom) && event.bottom.length > 0 ? [deckPlaceArt('DECK_BOTTOM')] : []),
];

const ACTIVATION_ART: Record<string, () => Found[]> = {
  ACTIVATE_RAIDERS: () => [shipArt('RAIDER')],
  LAUNCH_RAIDERS: () => [shipArt('BASESTAR'), shipArt('RAIDER')],
  ACTIVATE_HEAVY_RAIDERS: () => [shipArt('HEAVY_RAIDER')],
  ACTIVATE_BASESTARS: () => [shipArt('BASESTAR')],
};

const EVENT_ART: Record<string, (event: Answer) => Found[]> = {
  PlaceCrisisCardsEvent: placeArt,
  PlaceDestinationCardsEvent: placeArt,
  PlaceMissionCardsEvent: placeArt,
  PrimacyEvent: (event) => [
    event.removedBasestarId === null || event.removedBasestarId === undefined ? shipArt('BASESTAR') : null,
    ...(event.placeRaidersAndCivilianShip ? [shipArt('RAIDER'), shipArt('CIVILIAN')] : []),
  ],
  CylonFleetEvent: (event) => (event.typeToActivate ? [] : [shipArt('BASESTAR'), shipArt('RAIDER'), shipArt('HEAVY_RAIDER')]),
  ModificationsEvent: (event) => ACTIVATION_ART[String(event.activation)]?.() ?? [],
};

const BRIDGE_ABILITY_ART: Record<string, () => Found[]> = {
  CAG_PLACES_CIVILIAN_SHIP: () => [title('CAG'), shipArt('CIVILIAN')],
  JUMP_OR_PURSUIT: () => [stepIconArt('PREPARE_FOR_JUMP')],
  BASESTAR_OR_RAIDERS: () => [shipArt('BASESTAR'), shipArt('RAIDER')],
  GALACTICA_DAMAGE: () => [back('GALACTICA_DAMAGE')],
};

const PLACED_BY_KIND = new Set(['MoveEvent', 'LeaveBrigEvent']);

const ACTION_ART: Record<string, () => Found[]> = {
  ActivateViperEvent: () => [shipArt('VIPER')],
  ActivateUnmannedViperEvent: () => [shipArt('VIPER')],
  MovementAbilityEvent: () => [movement()],
  LocationEvent: () => [locationPinArt()],
  Discard1MutinyCardEvent: () => [back('MUTINY')],
  DiscardDownTo1MutinyCardEvent: () => [back('MUTINY')],
  DiscardQuorumCardsEvent: () => [back('QUORUM')],
  DiscardHeldQuorumCardEvent: () => [back('QUORUM')],
};

export function kindArt(kind: string | null | undefined): ArtRef[] {
  return present(kind ? (KIND_ART[kind]?.() ?? []) : []);
}

export function actionArt(move: Move | undefined): ArtRef[] {
  const asked = move ? decisionAction(move) : null;
  return asked ? decisionArt(asked) : [];
}

function decisionArt(asked: string): ArtRef[] {
  return present([...(ACTION_ART[asked]?.() ?? []), ...kindArt(asked), ...sourceArt(asked), ...playedCardArt(asked)]);
}

/**
 * The part a shape is still to pick shows the back of its cards, as its example isn't what will be picked, e.g. the
 * Skill Cards to play into a skill check.
 */
export function moveArt(move: Move | undefined, table: TableContext): ArtRef[] {
  if (!move) {
    return [];
  }
  const events = move.event ? [move.pick?.component ? { ...move.event, [move.pick.component]: null } : move.event] : followupEvents(move.followup);
  const shown = unique([
    ...events.flatMap((event) =>
      event.kind === 'PlayerDecisionEvent'
        ? decisionArt(String(event.action))
        : [
            ...kindArt(event.kind),
            ...present(EVENT_ART[event.kind]?.(event) ?? []),
            ...sourceArt(event.kind),
            ...playedCardArt(event.kind),
            ...locationActionArt(event.kind),
            ...recordArt(event, undefined, answerValueArt(table, event.kind)),
          ],
    ),
    ...pickArt(move),
  ]);
  return events.some(fromMiracle) ? [...shown, miracleArt()].filter((art): art is ArtRef => art !== null) : shown;
}

function pickArt(move: Move): ArtRef[] {
  switch (move.pick?.kind) {
    case 'SkillCardPick':
      return present([skillBackArt()]);
    case 'QuorumCardPick':
      return present([back('QUORUM')]);
    case 'CrisisCardPick':
      return present([back('CRISIS')]);
    default:
      return [];
  }
}

export function miracleArt(): ArtRef | null {
  return tokenArt('MIRACLE');
}

export function isMiracleArt(art: ArtRef): boolean {
  return art.key === miracleArt()?.key;
}

export function staysOnEachAnswer(art: ArtRef): boolean {
  return isMiracleArt(art) || art.key === movement()?.key;
}

export function partValueArt(value: unknown, name: string, type: TypeRef, table: TableContext): ArtRef[] {
  if (value === null || value === undefined) {
    return [];
  }
  const own = answerValueArt(table)(value, { name, type }, { kind: 'record', interfaces: [], components: [] });
  const shown = own ?? present([type.t === 'enum' ? enumArt(type.name ?? '', value as string) : null]);
  const miracle = type.t === 'enum' && type.name === 'CharacterAbility' && isMiracle(value as string) ? [miracleArt()] : [];
  return present([...shown, ...miracle]);
}

function answerValueArt(table: TableContext, kind?: string): ValueArt {
  return (value, component, record) => {
    const type = component.type;
    if (type.t === 'enum' && typeof value === 'string') {
      switch (type.name) {
        case 'Location':
          if (component.name === 'moveLocation') {
            return present([movement()]);
          }
          return kind && PLACED_BY_KIND.has(kind) ? [] : [locationPinArt(value)];
        case 'Title':
          return present([isTitleName(value) ? titleIconArt(value) : null]);
        case 'CharacterAbility':
          return present([characterArt(abilityCharacter(value))]);
        case 'DeckId':
          return present([deckBackArt(value) ?? skillColorBackArt(value) ?? (deckCards(value) === 'SkillCard' ? skillBackArt() : null)]);
        case 'SkillCardColor':
          return present([skillColorBackArt(value)]);
        case 'Resource':
          return present([resourceIconArt(value)]);
        case 'Grant':
          return present([value === 'ACTION' ? null : movement(), value === 'MOVE' ? null : action()]);
        case 'BasestarBridgeAbility':
          return present(BRIDGE_ABILITY_ART[value]?.() ?? []);
        default:
          return undefined;
      }
    }
    if ((type.t === 'int' || type.t === 'long') && typeof value === 'number') {
      // a PlayerEvent's playerNumber is who answers; a plain event's names a target
      if (isServerFilled(component) && !(component.name === 'playerNumber' && !record.interfaces.includes('PlayerEvent'))) {
        return [];
      }
      if (type.role === 'player') {
        return present([characterArt(table.game?.players?.find((player) => player?.number === value)?.character)]);
      }
      if (type.role === 'ship') {
        return present([shipArt(table.ship(value)?.type)]);
      }
      if (component.name === 'result') {
        return present([dieArt(value)]);
      }
    }
    return undefined;
  };
}

// the card or ability an event exists for, where its fields don't name it
export function sourceArt(kind: string): ArtRef[] {
  const source = recordNamed(kind)?.source;
  if (!source) {
    return [];
  }
  return present([source.enum === 'CharacterAbility' ? characterArt(abilityCharacter(source.constant)) : enumArt(source.enum, source.constant)]);
}

function playedCardArt(kind: string): ArtRef[] {
  const record = recordNamed(kind);
  return present([record?.quorumCard ? cardArt('QuorumCard', record.quorumCard) : null, record?.mutinyCard ? cardArt('MutinyCard', record.mutinyCard) : null]);
}

function locationActionArt(kind: string): ArtRef[] {
  const location = recordNamed(kind)?.location;
  return location ? [locationPinArt(location)] : [];
}

// "Meticulous" back to where any Infiltration ends spends nothing: only another Cylon location takes the token
const PLAIN_RETURNS = new Set(['RESURRECTION_SHIP', 'HUB_DESTROYED', 'MEDICAL_CENTER']);

function fromMiracle(event: Answer): boolean {
  if (event.kind === 'MeticulousEvent' && PLAIN_RETURNS.has(String(event.location))) {
    return false;
  }
  const record = recordNamed(event.kind);
  if (record?.source?.enum === 'CharacterAbility' && isMiracle(record.source.constant)) {
    return true;
  }
  return (record?.components ?? []).some((component) => component.type.t === 'enum' && component.type.name === 'CharacterAbility' && isMiracle(event[component.name] as string | null));
}

function followupEvents(followup: Followup | null | undefined): Answer[] {
  switch (followup?.kind) {
    case 'Single': {
      const event = followup.event as unknown as Answer | null;
      return event ? [event] : [];
    }
    case 'AllOf':
      return (followup.followups ?? []).flatMap(followupEvents);
    default:
      return [];
  }
}

function present(found: Found[]): ArtRef[] {
  return unique(found.filter((art): art is ArtRef => art !== null));
}

export function isNoOp(move: Move): boolean {
  return move.event?.kind === 'NoOpEvent';
}
