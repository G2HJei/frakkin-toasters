package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.AttackViperEvent;
import xyz.zlatanov.frakkintoasters.event.MoveCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.player.PlaceCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.track.Pursuit;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_REDUCE_MORALE;

class CombatPolicyTest extends PolicyHarness {

    private final CombatPolicy policy = new CombatPolicy();

    private BotMove move(Situation situation) {
        val proposal = policy.propose(situation).orElseThrow();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        return proposal.move();
    }

    @Test
    void aCivilianShipMovesAwayFromTheRaiders() {
        val ship = civilianShipAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_1);

        assertEquals(new BotMove.Choose(0, null),
                move(choose(1, new MoveCivilianShipEvent(ship.id(), GALACTICA_SPACE_2), new NoOpEvent(1))));
    }

    private Location placed() {
        return ((PlaceCivilianShipEvent) ((BotMove.Submit) move(decide(1, PlaceCivilianShipEvent.class))).event())
                .location();
    }

    @Test
    void aCivilianShipGoesToSpaceOneWithNoRaiderAbout() {
        assertEquals(GALACTICA_SPACE_1, placed());
    }

    // 7-8 is 3 areas from 1, the furthest.
    @Test
    void aCivilianShipGoesFurthestFromTheRaiders() {
        raiderAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_1);

        assertEquals(GALACTICA_SPACE_7_8, placed());
    }

    @Test
    void aCivilianShipKeepsAwayFromTheRaidersTheAutoAttackBrings() {
        raiderAt(CYLON_FLEET_SPACE_1);
        raiderAt(CYLON_FLEET_SPACE_1);
        while (cylonFleetBoard.pursuitTrack() != Pursuit.TWO_CIVILIAN_SHIPS) {
            cylonFleetBoard.advancePursuit();
        }

        assertEquals(GALACTICA_SPACE_7_8, placed());
    }

    @Test
    void theRaidersOfTheCylonFleetBoardDontCountFarFromTheAutoAttack() {
        raiderAt(CYLON_FLEET_SPACE_1);
        raiderAt(CYLON_FLEET_SPACE_1);

        assertEquals(GALACTICA_SPACE_1, placed());
    }

    // A raider hits a Mark II on 5 or more, a Mark VII on 6 or more.
    @Test
    void aHumanSendsTheRaiderAtTheMarkSeven() {
        val raider = raiderAt(GALACTICA_SPACE_1);
        val markTwo = viperAt(GALACTICA_SPACE_1);
        val markSeven = viperMarkVIIAt(GALACTICA_SPACE_1);

        assertEquals(new BotMove.Choose(1, null), move(choose(1, new AttackViperEvent(raider.id(), markTwo.id()),
                new AttackViperEvent(raider.id(), markSeven.id()))));
    }

    @Test
    void aRevealedCylonSendsItAtTheMarkTwo() {
        revealed(1, CYLON_REDUCE_MORALE);
        val raider = raiderAt(GALACTICA_SPACE_1);
        val markTwo = viperAt(GALACTICA_SPACE_1);
        val markSeven = viperMarkVIIAt(GALACTICA_SPACE_1);

        assertEquals(new BotMove.Choose(0, null), move(choose(1, new AttackViperEvent(raider.id(), markTwo.id()),
                new AttackViperEvent(raider.id(), markSeven.id()))));
    }
}
