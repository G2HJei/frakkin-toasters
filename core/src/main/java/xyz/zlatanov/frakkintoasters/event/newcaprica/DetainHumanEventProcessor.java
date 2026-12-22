package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.event.newcaprica.DetainHumanResultEventProcessor.ROLL_FOR;

public class DetainHumanEventProcessor extends EventProcessor<DetainHumanEvent> {

    public static boolean canDetain(GameView game, PlayerView player) {
        return game.players().stream().anyMatch(target -> canDetain(game, player, target));
    }

    private static boolean canDetain(GameView game, PlayerView player, PlayerView target) {
        val location = game.locate(player.character());
        return !player.isHuman() && target.isHuman() && location.isPresent()
                && game.boards().newCaprica().occupationForces(location.get()) > 0
                && game.locate(target.character()).equals(location);
    }

    @Override
    protected boolean isValid() {
        return isPlayer(event.targetPlayerNumber()) && canDetain(game, player, game.player(event.targetPlayerNumber()));
    }

    @Override
    public Followup process() {
        return rollDie(player.number(), ROLL_FOR, new DetainHumanResultEvent(player.number(), event.targetPlayerNumber()));
    }
}
