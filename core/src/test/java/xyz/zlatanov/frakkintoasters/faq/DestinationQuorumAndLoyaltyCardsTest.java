package xyz.zlatanov.frakkintoasters.faq;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ArrestOrderEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerSendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerSendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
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
