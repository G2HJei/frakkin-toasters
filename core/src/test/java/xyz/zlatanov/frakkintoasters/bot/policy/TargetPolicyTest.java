package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AssignVicePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.GiveLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.ChooseCharacterForBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.LookAtLoyaltyCardEvent;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;

class TargetPolicyTest extends PolicyHarness {

    private static final int GAETA  = 1;
    private static final int ROSLIN = 2;
    private static final int ADAMA  = 3;
    private static final int APOLLO = 4;

    private final TargetPolicy policy = new TargetPolicy();

    private Event chosen(Situation situation) {
        val proposal = policy.propose(situation).getFirst();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        val option = ((BotMove.Choose) proposal.move()).option();
        return ((Followup.Single) situation.choose().options().get(option)).event();
    }

    private Situation brig(int chooser, int... targets) {
        val options = new Event[targets.length];
        for (int i = 0; i < targets.length; i++) {
            options[i] = new ChooseCharacterForBrigEvent(chooser, targets[i]);
        }
        return choose(chooser, options);
    }

    private static int target(Event event) {
        return ((ChooseCharacterForBrigEvent) event).targetPlayerNumber();
    }

    @Test
    void aHumanSendsTheCylonHeSawToTheBrig() {
        hiddenCylon(APOLLO);
        looksAt(GAETA, APOLLO);

        assertEquals(APOLLO, target(chosen(brig(GAETA, ROSLIN, ADAMA, APOLLO))));
    }

    @Test
    void aHumanNeverSendsAPlayerHeKnowsToBeHumanToTheBrig() {
        looksAt(GAETA, ROSLIN);

        assertEquals(APOLLO, target(chosen(brig(GAETA, ROSLIN, APOLLO))));
    }

    // Roslin is as human as Gaeta knows himself to be, but his own trip there costs him the actions he spends getting
    // out.
    @Test
    void aHumanDoesntSendHimselfToTheBrig() {
        looksAt(GAETA, ROSLIN);

        assertEquals(ROSLIN, target(chosen(brig(GAETA, GAETA, ROSLIN))));
    }

    @Test
    void aCylonNeverSendsTheCylonHeKnowsOfToTheBrig() {
        hiddenCylon(GAETA);
        hiddenCylon(APOLLO);
        looksAt(GAETA, APOLLO);

        assertNotEquals(APOLLO, target(chosen(brig(GAETA, ROSLIN, ADAMA, APOLLO))));
    }

    @Test
    void aHumanGivesATitleToAPlayerHeKnowsToBeHuman() {
        looksAt(ROSLIN, ADAMA);
        val situation = choose(ROSLIN, new AssignVicePresidentEvent(ROSLIN, GAETA),
                new AssignVicePresidentEvent(ROSLIN, ADAMA), new AssignVicePresidentEvent(ROSLIN, APOLLO));

        assertEquals(new AssignVicePresidentEvent(ROSLIN, ADAMA), chosen(situation));
    }

    @Test
    void aRevealedCylonGivesHisLoyaltyCardsToATitleHolder() {
        player(APOLLO).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG).reveal(CYLON_SEND_TO_BRIG);
        val situation = choose(APOLLO, new GiveLoyaltyCardsEvent(APOLLO, GAETA),
                new GiveLoyaltyCardsEvent(APOLLO, ROSLIN), new GiveLoyaltyCardsEvent(APOLLO, ADAMA));

        val recipient = ((GiveLoyaltyCardsEvent) chosen(situation)).recipientPlayerNumber();

        assertTrue(List.of(ROSLIN, ADAMA).contains(recipient), "to the President or the Admiral: " + recipient);
    }

    @Test
    void aLookGoesToATitleHolderNotSeenYet() {
        val situation = choose(GAETA, new LookAtLoyaltyCardEvent(GAETA, ROSLIN),
                new LookAtLoyaltyCardEvent(GAETA, APOLLO));
        assertEquals(new LookAtLoyaltyCardEvent(GAETA, ROSLIN), chosen(situation));

        looksAt(GAETA, ROSLIN);
        val again = choose(GAETA, new LookAtLoyaltyCardEvent(GAETA, ROSLIN),
                new LookAtLoyaltyCardEvent(GAETA, APOLLO));
        assertEquals(new LookAtLoyaltyCardEvent(GAETA, APOLLO), chosen(again));
    }

    // Where he may send nobody, a human sends only a player he would accuse; a Cylon always sends one.
    @Test
    void nobodyHasToGoToTheBrig() {
        assertInstanceOf(NoOpEvent.class, chosen(choose(GAETA, new ChooseCharacterForBrigEvent(GAETA, ROSLIN),
                new NoOpEvent(GAETA))));

        hiddenCylon(GAETA);
        assertEquals(ROSLIN, target(chosen(choose(GAETA, new ChooseCharacterForBrigEvent(GAETA, ROSLIN),
                new NoOpEvent(GAETA)))));
    }
}
