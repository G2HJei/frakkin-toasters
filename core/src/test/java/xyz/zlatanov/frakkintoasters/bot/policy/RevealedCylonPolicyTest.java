package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.CylonFleetEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LEE_APOLLO_ADAMA;

class RevealedCylonPolicyTest extends PolicyHarness {

    private static final int APOLLO = 4;

    private final RevealedCylonPolicy policy = new RevealedCylonPolicy();

    private BotMove move(Situation situation) {
        val proposal = policy.propose(situation).orElseThrow();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        return proposal.move();
    }

    private void revealedAt(Location location) {
        player(APOLLO).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG).reveal(CYLON_SEND_TO_BRIG);
        moveTo(location, LEE_APOLLO_ADAMA);
        game.turn().currentPlayerNumber(APOLLO);
        place(Location.GALACTICA_SPACE_1, basestar(), basestar());
    }

    // Two basestars attack Galactica: more than two Crisis Cards at "Caprica" or a look at the "Human Fleet".
    @Test
    void aRevealedCylonGoesWhereTheFleetDoesTheMostHarm() {
        revealedAt(Location.RESURRECTION_SHIP);

        assertEquals(new BotMove.Submit(new MoveEvent(APOLLO, Location.CYLON_FLEET, null)),
                move(decide(APOLLO, MoveEvent.class)));
    }

    @Test
    void theCylonFleetActivatesTheBasestars() {
        revealedAt(Location.CYLON_FLEET);

        assertEquals(new BotMove.Submit(new CylonFleetEvent(APOLLO, ShipType.BASESTAR)),
                move(decide(APOLLO, ActionEvent.class)));
    }
}
