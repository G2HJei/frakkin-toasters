package xyz.zlatanov.frakkintoasters.event.jump;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.ship.AlikeShips;
import xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEventProcessor;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.HumanFighterView;

import java.util.List;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEvent.Area.SPACE_OR_RESERVES;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.FUEL;

public class GasGiantEventProcessor extends EventProcessor<GasGiantEvent> {

    /**
     * @return the Admiral's choice of the viper he destroys, or of none, {@link Followup#NONE} when there is no viper
     */
    public static Followup offer(GameView game, int admiral) {
        val vipers = AlikeShips.firstOfEachKind(game, vipers(game));
        if (vipers.isEmpty()) {
            return NONE;
        }
        return one(Stream.concat(vipers.stream().map(viper -> new GasGiantEvent(admiral, viper.id())), Stream.of(new NoOpEvent(admiral)))
                .toArray(Event[]::new));
    }

    @Override
    protected boolean isValid() {
        return game.playerNumber(game.admiral()) == event.playerNumber()
                && vipers(game).stream().anyMatch(viper -> viper.id() == event.viperId());
    }

    @Override
    public Followup process() {
        ops.ship(event.viperId()).destroy();
        ops.galactica().increaseResource(FUEL, 1);
        return NONE;
    }

    // Assault raptors count as vipers (rule 11.3.2.2), also one that stayed in its space area at the jump (rule
    // 11.3.2.4). A viper in the "Damaged Vipers" box can't be used until it's repaired (rule 11.7.1.2).
    private static List<HumanFighterView> vipers(GameView game) {
        return DamageVipersEventProcessor.candidates(game, SPACE_OR_RESERVES);
    }
}
