package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.character.CharacterMoves;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.GALACTICA;

public class MoveToGalacticaEventProcessor extends EventProcessor<MoveToGalacticaEvent> {

    // "Resolute" may evacuate a ship from elsewhere, or for a Leader who isn't Infiltrating: who isn't on New Caprica has
    // nowhere to come from, and Galactica takes no Cylon player (choices.md).
    public static Followup offer(GameView game, int playerNumber) {
        return canMove(game, game.player(playerNumber))
                ? one(new PlayerDecisionEvent<>(playerNumber, MoveToGalacticaEvent.class), new NoOpEvent(playerNumber))
                : NONE;
    }

    private static boolean canMove(GameView game, PlayerView player) {
        return player.isHuman() && game.onNewCaprica(player);
    }

    @Override
    protected boolean isValid() {
        return canMove(game, player) && event.destination() != null
                && GALACTICA.locations().contains(event.destination())
                && !event.destination().isHazardousLocation()
                && CharacterMoves.mayEnter(game, player, event.destination())
                && !CharacterMoves.cloudedBlocks(game, player, event.destination());
    }

    @Override
    public Followup process() {
        ops.player(player.number()).moveTo(event.destination());
        return NONE;
    }
}
