package xyz.zlatanov.frakkintoasters.event;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.EventCatalog;
import xyz.zlatanov.frakkintoasters.event.action.CharacterActionEvent;
import xyz.zlatanov.frakkintoasters.event.action.CharacterActions;
import xyz.zlatanov.frakkintoasters.event.action.CharacterMovementEvent;
import xyz.zlatanov.frakkintoasters.event.action.CharacterMovements;
import xyz.zlatanov.frakkintoasters.event.action.GrantEvent.GrantedBy;
import xyz.zlatanov.frakkintoasters.event.action.character.EndRemoteActionEvent;
import xyz.zlatanov.frakkintoasters.event.character.ForLoveEvent;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.character.OfferForwardThinkerEvent;
import xyz.zlatanov.frakkintoasters.event.ally.OfferAllyEncounterEvent;
import xyz.zlatanov.frakkintoasters.event.ally.OfferMoveAnywhereEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.OfferUnmannedViperActivationEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.OfferTraumaDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.OfferEvacuationEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.OfferOccupationForceDestructionEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.OfferPrepareOrEvacuateEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.UseArbitratorEvent;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.FORWARD_THINKER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.FOR_LOVE;

/**
 * Every event that exists for one character ability, and every offer, names its {@link Source}, so the table can say
 * why a player is asked.
 */
class EventSourcesTest {

    private static final String CHARACTER = "xyz.zlatanov.frakkintoasters.event.character";
    private static final String ACTION_CHARACTER = "xyz.zlatanov.frakkintoasters.event.action.character";

    // the events whose fields name their source, or that serve more than one
    private static final Set<Class<?>> WITHOUT_SOURCE = Set.of(
            EndRemoteActionEvent.class, // "Organized" and "Resolute"
            OfferUnmannedViperActivationEvent.class, // Crisis Cards and "Command"
            OfferAllyEncounterEvent.class, // the end of the Movement step under the Ionian Nebula
            OfferMoveAnywhereEvent.class, // Dr. Sherman Cottle and Simon O'Neill
            OfferTraumaDiscardEvent.class, // "Strange Music", a Crossroads Card
            OfferPrepareOrEvacuateEvent.class, // New Caprica Crisis Cards
            OfferOccupationForceDestructionEvent.class, // New Caprica Crisis Cards
            OfferEvacuationEvent.class); // the evacuation icon of the New Caprica Crisis Cards

    @Test
    void readsTheSourceOfAnEventAndOfAnEnumConstant() {
        assertEquals(Optional.of(FORWARD_THINKER), EventSources.of(OfferForwardThinkerEvent.class));
        assertEquals(Optional.of(SkillCardType.EXECUTIVE_ORDER), EventSources.of(GrantedBy.EXECUTIVE_ORDER));
        assertEquals(Optional.empty(), EventSources.of(EndRemoteActionEvent.class));
        assertEquals(Optional.of(QuorumCard.ASSIGN_ARBITRATOR), EventSources.of(UseArbitratorEvent.class));
    }

    @Test
    void onlyAnEventThatNamesItsPlayerUsesItsSource() {
        assertEquals(Optional.of(FOR_LOVE), EventSources.usedWith(ForLoveEvent.class));
        assertEquals(Optional.of(FOR_LOVE), EventSources.of(ForcedDiscardEvent.class));
        assertEquals(Optional.empty(), EventSources.usedWith(ForcedDiscardEvent.class));
    }

    @Test
    void everyAbilityEventAndOfferNamesItsSource() {
        val missing = records().stream()
                .filter(type -> type.getPackageName().equals(CHARACTER) || type.getPackageName().equals(ACTION_CHARACTER)
                        || type.getSimpleName().startsWith("Offer"))
                .filter(type -> !WITHOUT_SOURCE.contains(type))
                .filter(type -> EventSources.of(type).isEmpty())
                .toList();

        assertEquals(List.of(), missing);
    }

    @Test
    void everySourceNamesExactlyOneComponent() {
        // throws on an annotation that names none or two
        records().forEach(EventSources::of);
    }

    @Test
    void anActionOrMovementAbilityIsTheSourceOfItsEvent() {
        for (val type : records()) {
            if (CharacterActionEvent.class.isAssignableFrom(type)) {
                assertEquals(type, CharacterActions.eventClass(ability(type)), type.getSimpleName());
            }
            if (CharacterMovementEvent.class.isAssignableFrom(type)) {
                assertEquals(type, CharacterMovements.eventClass(ability(type)), type.getSimpleName());
            }
        }
    }

    @Test
    void everyGrantNamesWhatGrantedIt() {
        assertTrue(Arrays.stream(GrantedBy.values()).allMatch(grantedBy -> EventSources.of(grantedBy).isPresent()));
    }

    private static List<Class<? extends Event>> records() {
        return EventCatalog.types().stream().filter(Class::isRecord).toList();
    }

    private static CharacterAbility ability(Class<?> type) {
        return (CharacterAbility) EventSources.of(type).orElseThrow();
    }
}
