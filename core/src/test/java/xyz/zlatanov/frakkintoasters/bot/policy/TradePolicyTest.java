package xyz.zlatanov.frakkintoasters.bot.policy;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.board.GainResourceEvent;
import xyz.zlatanov.frakkintoasters.event.board.LoseResourceEvent;
import xyz.zlatanov.frakkintoasters.state.board.Resource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// "A Civilian Convoy" offers the Admiral 1 fuel for 1 morale.
class TradePolicyTest extends PolicyHarness {

    private static final int ADAMA = 3;

    private boolean trades() {
        final Situation situation = chooseOf(ADAMA, new Followup.AllOf(List.of(
                new Followup.Single(new LoseResourceEvent(Resource.MORALE, 1)),
                new Followup.Single(new GainResourceEvent(Resource.FUEL, 1)))), new Followup.Single(new NoOpEvent(ADAMA)));
        return new TradePolicy().propose(situation).getFirst().move().equals(new BotMove.Choose(0, null));
    }

    private void levels(int morale, int fuel) {
        galacticaBoard.decreaseMorale(galacticaBoard.morale() - morale);
        galacticaBoard.decreaseFuel(galacticaBoard.fuel() - fuel);
    }

    @Test
    void aHumanTakesTheFuelWhileMoraleIsHigher() {
        levels(7, 4);
        assertTrue(trades());
    }

    @Test
    void aHumanKeepsTheMoraleWhileItIsLower() {
        levels(3, 6);
        assertFalse(trades());
    }

    @Test
    void aHiddenCylonDoesTheOpposite() {
        hiddenCylon(ADAMA);
        levels(3, 6);
        assertTrue(trades());
    }

    @Test
    void aHiddenCylonKeepsTheFuelLow() {
        hiddenCylon(ADAMA);
        levels(7, 4);
        assertFalse(trades());
    }
}
