package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.board.LoseResourceEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.FUEL;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.MORALE;

public class CrashLandingFailEventProcessor extends EventProcessor<CrashLandingFailEvent> {

    // "The Admiral may spend 1 fuel." The NoOpEvent is him not spending it, and makes the choice his.
    @Override
    public Followup process() {
        val admiral = game.playerNumber(game.admiral());
        val currentPlayer = game.turn().currentPlayerNumber();
        // A revealed Cylon resolving the card at "Caprica" ignores being sent to "Sickbay" (rule 6.1.2.1).
        val doesNotSpendFuel = game.currentPlayer().isHuman()
                ? all(new NoOpEvent(admiral), new LoseResourceEvent(MORALE, 1), new SendToSickbayEvent(currentPlayer))
                : all(new NoOpEvent(admiral), new LoseResourceEvent(MORALE, 1));
        return one(single(new LoseResourceEvent(FUEL, 1)), doesNotSpendFuel);
    }
}
