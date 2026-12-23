package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.character.RemoteActions;
import xyz.zlatanov.frakkintoasters.event.character.CharacterMoves;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.event.player.MoveFromBrigEventProcessor.isValidDestination;
import static xyz.zlatanov.frakkintoasters.state.board.Location.DETENTION;

public class MoveFromDetentionEventProcessor extends EventProcessor<MoveFromDetentionEvent> {

    public static boolean inDetention(GameView game, PlayerView player) {
        return game.locate(player.character()).equals(Optional.of(DETENTION));
    }

    @Override
    protected boolean isValid() {
        return (inDetention(game, player) || RemoteActions.actsAt(game, player.number(), DETENTION))
                && isValidDestination(DETENTION, event.destination())
                && !CharacterMoves.cloudedBlocks(game, player, event.destination());
    }

    @Override
    public Followup process() {
        ops.player(player.number()).sendTo(event.destination()); // out of a viper too, through "Resolute"
        return Followup.NONE;
    }
}
