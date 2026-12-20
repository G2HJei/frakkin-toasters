package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.state.board.Location.DETENTION;
import static xyz.zlatanov.frakkintoasters.state.board.Location.MEDICAL_CENTER;

public class SendHumanOnNewCapricaEventProcessor extends EventProcessor<SendHumanOnNewCapricaEvent> {

    /**
     * @return the chooser's pick among the human players on New Caprica who can go there, clockwise from him, himself
     * too; {@link Followup#NONE} when there is none (choices.md)
     */
    public static Followup offer(GameView game, int chooser, Location location) {
        val options = playersFrom(game, chooser).stream()
                .filter(player -> canBeSent(game, player.number(), location))
                .map(player -> (Event) new SendHumanOnNewCapricaEvent(chooser, player.number(), location))
                .toArray(Event[]::new);
        return options.length == 0 ? NONE : one(options);
    }

    // An isHuman() player on a New Caprica location (an unrevealed Cylon too), who isn't there already. Nobody leaves
    // "Detention" for the "Medical Center" (FAQ).
    public static boolean canBeSent(GameView game, int playerNumber, Location location) {
        val target = game.player(playerNumber);
        val at = game.locate(target.character());
        return target.isHuman() && game.onNewCaprica(target) && !game.imprisoned(target)
                && (location == DETENTION || location == MEDICAL_CENTER) && !at.equals(Optional.of(location));
    }

    @Override
    protected boolean isValid() {
        return isPlayer(event.targetPlayerNumber()) && canBeSent(game, event.targetPlayerNumber(), event.location());
    }

    @Override
    public Followup process() {
        return event.location() == DETENTION
                ? single(new SendToBrigEvent(event.targetPlayerNumber(), DETENTION))
                : single(new SendToSickbayEvent(event.targetPlayerNumber()));
    }
}
