package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.OfferOccupationForceDestructionEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.lose;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.MORALE;

public class ResistanceBombingsPassEventProcessor extends EventProcessor<ResistanceBombingsPassEvent> {

    /**
     * @return the Admiral's pick: a Cylon player to execute, wherever he is, the occupation forces while any stand on
     * the board, or neither (choices.md). {@link Followup#NONE} when only neither is left
     */
    public static Followup offer(GameView game) {
        val admiral = game.playerNumber(game.admiral());
        val options = new ArrayList<Event>();
        playersFrom(game, admiral).stream()
                .filter(player -> canBeTarget(game, player))
                .forEach(player -> options.add(new ResistanceBombingsPassEvent(admiral, player.number())));
        if (game.boards().newCaprica().occupationForcesInPlay() > 0) {
            options.add(new ResistanceBombingsPassEvent(admiral, null));
        }
        if (options.isEmpty()) {
            return NONE;
        }
        options.add(new NoOpEvent(admiral)); // "may"
        return one(options.toArray(Event[]::new));
    }

    // A revealed Cylon, and a Cylon Leader who isn't Infiltrating, whom the cards treat as one (rule 6.2). He can't
    // ignore this execution (rule A2.3.11.1).
    private static boolean canBeTarget(GameView game, PlayerView player) {
        return player.character() != null && !player.isHuman();
    }

    @Override
    protected boolean isValid() {
        if (game.playerNumber(game.admiral()) != event.playerNumber()) {
            return false;
        }
        return event.targetPlayerNumber() == null
                ? game.boards().newCaprica().occupationForcesInPlay() > 0
                : isPlayer(event.targetPlayerNumber()) && canBeTarget(game, game.player(event.targetPlayerNumber()));
    }

    @Override
    public Followup process() {
        if (event.targetPlayerNumber() == null) {
            // the second is picked from the tokens the first left
            return all(lose(MORALE, 1), new OfferOccupationForceDestructionEvent(player.number()),
                    new OfferOccupationForceDestructionEvent(player.number()));
        }
        return all(lose(MORALE, 1), new ExecuteEvent(event.targetPlayerNumber(), false, false, true));
    }
}
