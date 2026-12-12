package xyz.zlatanov.frakkintoasters.event.turn;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.character.ManipulativeEventProcessor;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;

import java.util.stream.IntStream;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;

public class EndTurnEventProcessor extends EventProcessor<EndTurnEvent> {

    @Override
    public Followup process() {
        ops.discardCrisisCards(); // the Crisis Cards drawn this turn (rule 8.8)
        if (resourceDepleted()) {
            return single(new CylonsWinEvent());
        }
        // "Manipulative": the titles Ellen Tigh took go back at the end of her turn.
        val successions = ManipulativeEventProcessor.giveTitlesBack(game, ops);
        // The current player token passes to the player on the left (rule 8.1), past an eliminated one (rule 15.4.1.1).
        val current = game.turn().currentPlayerNumber();
        val next = playersFrom(game, current).stream().filter(player -> player.number() != current).findFirst()
                .orElse(game.currentPlayer());
        ops.changeCurrentPlayer(next.number());
        return allOf(successions, single(new StartTurnEvent()));
    }

    // The only resource check (rule 16.1). A resource can reach 0 during a turn and recover before the turn ends.
    private boolean resourceDepleted() {
        return IntStream.of(galacticaBoard.fuel(), galacticaBoard.food(), galacticaBoard.morale(), galacticaBoard.population())
                .anyMatch(resource -> resource <= 0);
    }
}
