package xyz.zlatanov.frakkintoasters.event.ally;

import org.junit.jupiter.api.BeforeEach;
import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.action.quorum.EnactProductionQuotasEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.PlayQuorumCardWithoutTargetEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;

// Aaron Doral's upper result: Kara "Starbuck" Thrace, who isn't the President, keeps one of the top 3 and plays it.
class TakeQuorumCardEventProcessorTest extends EventTestHarness<TakeQuorumCardEvent> {

    @BeforeEach
    void setUp() {
        player(1).character(KARA_STARBUCK_THRACE);
        quorumDeck.addOnTop(List.of(ENACT_PRODUCTION_QUOTAS, FOOD_RATIONING, INSPIRATIONAL_SPEECH));
    }

    @Test
    void theKeptCardIsHersToPlayAndTheOthersGoToTheBottom() {
        execute(new TakeQuorumCardEvent(1, ENACT_PRODUCTION_QUOTAS, List.of(INSPIRATIONAL_SPEECH, FOOD_RATIONING)));

        assertEquals(List.of(ENACT_PRODUCTION_QUOTAS), player(1).quorumCards().cards());
        val deck = quorumDeck.cards();
        assertEquals(List.of(INSPIRATIONAL_SPEECH, FOOD_RATIONING), deck.subList(deck.size() - 2, deck.size()));
        assertFollowup(new PlayerDecisionEvent<>(1, EnactProductionQuotasEvent.class));
    }

    @Test
    void aCardWithoutALegalTargetIsPlayedToo() {
        quorumDeck.addOnTop(EXECUTE_PRISONER);

        execute(new TakeQuorumCardEvent(1, EXECUTE_PRISONER, List.of(FOOD_RATIONING, ENACT_PRODUCTION_QUOTAS)));

        assertFollowup(new PlayQuorumCardWithoutTargetEvent(1, EXECUTE_PRISONER));
    }

    @Test
    void theCardsMustBeTheTopThree() {
        assertInvalid(new TakeQuorumCardEvent(1, ENACT_PRODUCTION_QUOTAS, List.of(INSPIRATIONAL_SPEECH, ARREST_ORDER)));
    }

    @Test
    void everyCardLookedAtGoesSomewhere() {
        assertInvalid(new TakeQuorumCardEvent(1, ENACT_PRODUCTION_QUOTAS, List.of(INSPIRATIONAL_SPEECH)));
    }
}
