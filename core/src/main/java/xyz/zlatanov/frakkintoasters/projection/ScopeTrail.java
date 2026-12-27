package xyz.zlatanov.frakkintoasters.projection;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.event.AttackCylonShipResultEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.EventSources;
import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardPlays;
import xyz.zlatanov.frakkintoasters.event.action.character.SacrificeEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.SendAMessageResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.PlayQuorumCardWithoutTargetEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.NukeResultEvent;
import xyz.zlatanov.frakkintoasters.event.ally.DestroyShipsInAreaEvent;
import xyz.zlatanov.frakkintoasters.event.ally.UnmannedVipersStrikeEvent;
import xyz.zlatanov.frakkintoasters.event.character.MoralCompassEvent;
import xyz.zlatanov.frakkintoasters.event.character.SecretDestinyEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveSuperCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ResolveDestinationCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.BridgeEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.ArmoryResultEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.MainBatteriesResultEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.PegasusCicResultEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.ResolveFinalFiveCardEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.TraumaDisasterEvent;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The scopes of a journal as a walk passes them: the event the current one runs, and the events that led to it.
 */
final class ScopeTrail {

    private final Map<Integer, ScopeOpened> opened = new HashMap<>();
    private       ScopeOpened               current;

    void open(ScopeOpened scope) {
        opened.put(scope.scopeId(), scope);
        current = scope;
    }

    void close() {
        current = null;
    }

    // null between two scopes
    Event event() {
        return current == null ? null : current.event();
    }

    Optional<Event> queuedBy() {
        return causes().skip(1).map(ScopeOpened::event).findFirst();
    }

    /**
     * @return what queued the current scope, past the events of the type, e.g. an execution that comes again
     */
    Optional<Event> queuedBy(Class<? extends Event> past) {
        return causes().skip(1).map(ScopeOpened::event).filter(event -> !past.isInstance(event)).findFirst();
    }

    /**
     * @return the current scope's event or the nearest one that led to it, of the type
     */
    <T> Optional<T> nearest(Class<T> type) {
        return causes().map(ScopeOpened::event).filter(type::isInstance).map(type::cast).findFirst();
    }

    boolean comesFrom(Class<? extends Event> type) {
        return nearest(type).isPresent();
    }

    /**
     * Whose doing it is that the current scope destroys Cylon ships or a centurion: empty for what a skill check, a
     * Destination Card or the Crossroads phase destroys.
     */
    Optional<Integer> attacker() {
        return causes().map(ScopeTrail::attackerIn).filter(Objects::nonNull).findFirst();
    }

    private static Integer attackerIn(ScopeOpened scope) {
        return switch (scope.event()) {
            // who acts: the pilot, or who activates an unmanned viper or Galactica's guns
            case AttackCylonShipResultEvent ignored -> scope.actor();
            case MainBatteriesResultEvent ignored -> scope.actor();
            case PegasusCicResultEvent ignored -> scope.actor();
            case ArmoryResultEvent ignored -> scope.actor();
            case SendAMessageResultEvent ignored -> scope.actor();
            case NukeResultEvent nuke -> nuke.playerNumber();
            case QuorumCardEvent card -> card.playerNumber();
            case SacrificeEvent sacrifice -> sacrifice.playerNumber();
            case DestroyShipsInAreaEvent ally -> ally.playerNumber();
            case UnmannedVipersStrikeEvent ally -> ally.playerNumber();
            case null, default -> null;
        };
    }

    /**
     * The nearest card, ability, location or token that led to the current scope: empty for what a step of the turn does, e.g.
     * the Cylon ships that activate after the Crisis Card.
     */
    Optional<Enum<?>> cause(GameView game) {
        return causes().map(ScopeOpened::event)
                .<Enum<?>>map(event -> {
                    val card = cardOf(event, game);
                    return card != null ? card : causeOf(event);
                })
                .filter(Objects::nonNull)
                .findFirst();
    }

    /**
     * The Crisis, Super Crisis or Mission Card that the current scope resolves.
     */
    Optional<Enum<?>> card(GameView game) {
        return causes().<Enum<?>>map(scope -> cardOf(scope.event(), game)).filter(Objects::nonNull).findFirst();
    }

    private static Enum<?> cardOf(Event event, GameView game) {
        return switch (event) {
            case ResolveCrisisCardEvent(var card) -> card;
            // it resolves the other section of the card itself
            case MoralCompassEvent compass -> compass.card();
            // the card it puts another one in place of, which never resolves
            case SecretDestinyEvent destiny -> destiny.card();
            case ResolveSuperCrisisCardEvent superCrisis -> superCrisis.card();
            case BridgeEvent ignored -> game.missions().active();
            case null, default -> null;
        };
    }

    private static Enum<?> causeOf(Event event) {
        return switch (event) {
            case ResolveDestinationCardEvent(var card) -> card;
            case ResolveFinalFiveCardEvent finalFive -> finalFive.card();
            case TraumaDisasterEvent ignored -> TraumaToken.DISASTER;
            case PlayQuorumCardWithoutTargetEvent(var ignored, var card) -> card;
            case QuorumCardEvent played -> Arrays.stream(QuorumCard.values())
                    .filter(card -> QuorumCardPlays.eventClass(card) == played.getClass())
                    .findFirst().orElseThrow();
            case LocationEvent action -> action.location();
            case null -> null;
            default -> EventSources.usedWith(event.getClass()).filter(CharacterAbility.class::isInstance).orElse(null);
        };
    }

    // the current scope first, then the one whose followup queued it, and so on back to the start
    private Stream<ScopeOpened> causes() {
        return Stream.iterate(current, Objects::nonNull, scope -> opened.get(scope.parentId()));
    }
}
