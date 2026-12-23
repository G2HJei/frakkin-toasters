package xyz.zlatanov.frakkintoasters.faq;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.JumpingTheFleetEvent;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ArrestOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.PlayQuorumCardWithoutTargetEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ChooseDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerSendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerSendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.ResolveFinalFiveCardEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class DestinationQuorumAndLoyaltyCardsTest extends FaqHarness {

    @BeforeEach
    void setUpGame() {
        newGame(4);
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, LOUANNE_KAT_KATRAINE, RESEARCH_LAB);
        seat(3, CHIEF_GALEN_TYROL, HANGAR_DECK);
        seat(4, TOM_ZAREK, ADMIRALS_QUARTERS);
        president(4);
        admiral(1);
        cag(2);
        destiny(card(1, REPAIR), card(1, REPAIR));
    }

    // "Can a Cylon with the "send someone on Galactica to the Brig" reveal power use this on a player on New Caprica or
    // Pegasus?" "No, the card says someone on Galactica, and those locations are not on Galactica." (Corey)
    @Test
    void theBrigPowerReachesOnlyGalactica() {
        afterGalacticasReturn(LoyaltyCard.CYLON_SEND_TO_BRIG);

        assertEquals(Set.of(single(new CylonPowerSendToBrigEvent(1, 4)), single(new NoOpEvent(1))), options());
        choose(1, new CylonPowerSendToBrigEvent(1, 4));
        assertAt(BRIG, CHIEF_GALEN_TYROL);
    }

    @Test
    void theSickbayPowerReachesOnlyGalactica() {
        afterGalacticasReturn(LoyaltyCard.CYLON_SEND_TO_SICKBAY);

        assertEquals(Set.of(single(new CylonPowerSendToSickbayEvent(1, 4)), single(new NoOpEvent(1))), options());
    }

    // "Can one play a Quorum card with no legal target?" "Yes. However, when you play a Quorum card, you must choose a legal
    // target if able." (Corey)
    @Test
    void aQuorumCardWithoutALegalTargetMayBePlayed() {
        quorum(EXECUTE_PRISONER, ARREST_ORDER);

        assertRefused(4, new PlayQuorumCardWithoutTargetEvent(4, ARREST_ORDER));
        run(new PlayQuorumCardWithoutTargetEvent(4, EXECUTE_PRISONER));

        assertEquals(List.of(ARREST_ORDER), game().presidentHand().cards());
        assertEquals(EXECUTE_PRISONER, game().decks().deck(QUORUM).lastDiscarded());

        setUp(ops -> ops.player(1).sendTo(BRIG));
        quorum(EXECUTE_PRISONER);
        assertInvalid(new PlayQuorumCardWithoutTargetEvent(4, EXECUTE_PRISONER));
    }

    // It is an action like any other of the hand.
    @Test
    void theActionStepOffersACardWithoutALegalTarget() {
        quorum(EXECUTE_PRISONER);

        run(new PlayerDecisionEvent<>(4, ActionEvent.class));
        submit(4, new PlayQuorumCardWithoutTargetEvent(4, EXECUTE_PRISONER));

        assertTrue(game().presidentHand().isEmpty());
    }

    private void jumpToLionsHeadNebula() {
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, LOUANNE_KAT_KATRAINE, RESEARCH_LAB);
        seat(3, CHIEF_GALEN_TYROL, HANGAR_DECK);
        seat(4, TOM_ZAREK, ADMIRALS_QUARTERS);
        admiral(1);
        president(4);
        setUp(ops -> {
            game().players().forEach(player -> ops.trauma().discard(player.number(), List.copyOf(player.trauma()))); // nor the Trial
            ops.sandbox().reachDestination(DestinationCard.DEEP_SPACE);
            ops.sandbox().reachDestination(DestinationCard.DEEP_SPACE);
            ops.sandbox().reachDestination(DestinationCard.DEEP_SPACE);
        });
        stack(DESTINATION, DestinationCard.LIONS_HEAD_NEBULA, DestinationCard.ICY_MOON);

        run(new JumpingTheFleetEvent(false));
        choose(1, new ChooseDestinationEvent(1, DestinationCard.LIONS_HEAD_NEBULA, List.of(DestinationCard.ICY_MOON)));
        takeFirstOptions();
    }

    private void takeFirstOptions() {
        while (!idle()) {
            if (pending() instanceof PendingInput.AwaitingChoice(var player, var options)) {
                choose(player, options.stream().min((a, b) -> a.toString().compareTo(b.toString())).orElseThrow());
            } else {
                pass();
            }
        }
    }

    private void failCylonScreenings() {
        check(SkillCheckType.CYLON_SCREENINGS);
        passAll();
    }

    private int resources() {
        return galactica().fuel() + galactica().food() + galactica().morale() + galactica().population();
    }

    private void chooseFirst(LoyaltyCard card) {
        choose(asked(), options().stream()
                .filter(option -> option instanceof Followup.AllOf(var followups)
                        && followups.getFirst().equals(single(new ResolveFinalFiveCardEvent(3, card, 2))))
                .findFirst().orElseThrow());
    }

    // The revealer is on Galactica, as player 4; player 2 is on New Caprica and player 3 on Pegasus.
    private void afterGalacticasReturn(LoyaltyCard power) {
        newCaprica(WILLIAM_ADAMA);
        setUp(ops -> {
            ops.newCaprica().returnGalactica();
            ops.player(1).moveTo(COMMAND);
            ops.player(2).moveTo(SHIPYARD);
            ops.player(3).moveTo(PEGASUS_CIC);
            ops.player(4).moveTo(HANGAR_DECK);
        });
        deal(1, power);

        run(new RevealCylonEvent(1, power));
    }

    // "Can the "Send a Character to Sickbay" reveal power be used on someone already in Sickbay?" "Yes." (Corey)
    @Test
    void theSickbayPowerMakesAPatientDiscard() {
        setUp(ops -> ops.player(4).sendTo(SICKBAY));
        hand(4, card(1, REPAIR), card(2, REPAIR));
        deal(1, LoyaltyCard.CYLON_SEND_TO_SICKBAY);

        run(new RevealCylonEvent(1, LoyaltyCard.CYLON_SEND_TO_SICKBAY));
        choose(1, new CylonPowerSendToSickbayEvent(1, 4));
        submit(4, new DiscardSkillCardsEvent(4, List.of(card(1, REPAIR), card(2, REPAIR))));

        assertAt(SICKBAY, TOM_ZAREK);
        assertTrue(player(4).skillCards().isEmpty());
    }

    // "Players on New Caprica go to detention, otherwise to the Brig." (Corey)
    @Test
    void arrestOrderFollowsTheTargetAfterGalacticasReturn() {
        newCaprica(WILLIAM_ADAMA);
        setUp(ops -> {
            ops.newCaprica().returnGalactica();
            ops.player(1).moveTo(COMMAND);
            ops.player(2).moveTo(SHIPYARD);
            ops.player(3).moveTo(HANGAR_DECK);
        });
        president(1);
        quorum(ARREST_ORDER, ARREST_ORDER);

        run(new ArrestOrderEvent(1, 2));
        assertAt(DETENTION, LOUANNE_KAT_KATRAINE);

        setUp(ops -> ops.player(1).moveTo(SHIPYARD));
        rolls(8); // the President's, for a card played on New Caprica
        run(new ArrestOrderEvent(1, 3));
        assertAt(BRIG, SAUL_TIGH);
    }
}
