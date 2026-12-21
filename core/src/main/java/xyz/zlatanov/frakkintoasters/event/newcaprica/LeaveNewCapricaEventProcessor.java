package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.endgame.EndGameEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;

public class LeaveNewCapricaEventProcessor extends EventProcessor<LeaveNewCapricaEvent> {

    @Override
    protected boolean isValid() {
        return game.galacticaInOrbit();
    }

    @Override
    public Followup process() {
        ops.newCaprica().leave();
        // The ships of both stacks are destroyed, each costing its resources (rules 14.3.3, 11.7.1.3): the Locked stack
        // from the top, then the Prepared one (choices.md).
        val board = game.boards().newCaprica();
        Stream.concat(board.lockedShips().stream(), board.preparedShips().stream())
                .toList()
                .forEach(ship -> ops.ship(ship.id()).destroyFromStack());
        // Then every human player on a New Caprica location is executed (rule 14.6), clockwise from the current player,
        // without a new character, and the End Game decides who won (rule 16), the Motive Cards after all this (rule
        // 16.3.1.1).
        val followups = new ArrayList<Event>();
        playersFrom(game, game.turn().currentPlayerNumber()).stream()
                .filter(PlayerView::isHuman)
                .filter(game::onNewCaprica)
                .forEach(human -> followups.add(new ExecuteEvent(human.number(), false, false, false, true)));
        followups.add(new EndGameEvent());
        return all(followups.toArray(Event[]::new));
    }
}
