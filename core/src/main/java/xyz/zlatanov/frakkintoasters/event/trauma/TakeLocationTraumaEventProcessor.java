package xyz.zlatanov.frakkintoasters.event.trauma;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEventProcessor.hasTrauma;
import static xyz.zlatanov.frakkintoasters.state.board.Location.BRIG;
import static xyz.zlatanov.frakkintoasters.state.board.Location.SICKBAY;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.DISASTER;

public class TakeLocationTraumaEventProcessor extends EventProcessor<TakeLocationTraumaEvent> {

    /**
     * @return the location whose token the player takes as his turn starts, none when he isn't in one that holds one
     */
    public static Optional<Location> tokenToTake(GameView game, PlayerView player) {
        if (!hasTrauma(game, player.number())) {
            return Optional.empty();
        }
        return game.locate(player.character())
                .filter(location -> location == SICKBAY || location == BRIG)
                .filter(location -> game.trauma().on(location) != null);
    }

    @Override
    protected boolean isValid() {
        return tokenToTake(game, player).filter(event.location()::equals).isPresent();
    }

    // An unseen pool token takes its place on the location where he started his turn (rule 8.2.1; choices.md), and the
    // token resolves as drawn from the pool (rule 4.5.3).
    @Override
    public Followup process() {
        val trauma = ops.trauma();
        val token = trauma.takeFrom(player.number(), event.location());
        trauma.placeOn(event.location());
        if (token == DISASTER) {
            trauma.reveal(player.number(), DISASTER);
            return single(new TraumaDisasterEvent(player.number(), 0));
        }
        return NONE;
    }
}
