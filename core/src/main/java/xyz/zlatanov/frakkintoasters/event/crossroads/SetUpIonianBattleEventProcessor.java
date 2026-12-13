package xyz.zlatanov.frakkintoasters.event.crossroads;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.AlertViperPilotEventProcessor;
import xyz.zlatanov.frakkintoasters.event.character.OfferAlertViperPilotEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ResetJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.ship.ViperMarkVII;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_3;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_5_6;
import static xyz.zlatanov.frakkintoasters.state.view.GalacticaBoardView.VIPER_LAUNCH_SPACES;

public class SetUpIonianBattleEventProcessor extends EventProcessor<SetUpIonianBattleEvent> {

    // the two areas above Galactica
    private static final List<Location> CYLON_AREAS = List.of(GALACTICA_SPACE_5_6, GALACTICA_SPACE_3);
    private static final int            RAIDERS     = 4;
    private static final int            VIPERS      = 2;

    @Override
    public Followup process() {
        // a basestar and 4 raiders in each, taken as rule 11.4.2 takes them when the supply runs out
        for (val area : CYLON_AREAS) {
            ops.galactica().placeBasestar(area);
            for (int i = 0; i < RAIDERS; i++) {
                ops.galactica().placeRaider(area);
            }
        }
        // 2 vipers from the "Reserves" into each launch area, one at a time and alternating, so that a short
        // "Reserves" spreads them (choices.md)
        val viperIds = new ArrayList<Integer>();
        for (int i = 0; i < VIPERS * VIPER_LAUNCH_SPACES.size(); i++) {
            val viper = galacticaBoard.reserves().stream()
                    .filter(Viper.class::isInstance)
                    .min(Comparator.comparingInt(Ship::id));
            if (viper.isEmpty()) {
                break;
            }
            val type = viper.get() instanceof ViperMarkVII ? ShipType.VIPER_MARK_VII : ShipType.VIPER;
            viperIds.add(ops.galactica().launchHumanFighter(type, VIPER_LAUNCH_SPACES.get(i % VIPER_LAUNCH_SPACES.size()), null));
        }
        val reset = new ResetJumpPreparationEvent(); // the fleet marker back to the start
        // Lee "Apollo" Adama's "Alert Viper Pilot": the vipers come from the "Reserves", so he may pilot one and take his
        // action at once, before the reset (choices.md)
        return AlertViperPilotEventProcessor.mayBeOffered(game) && !viperIds.isEmpty()
                ? all(new OfferAlertViperPilotEvent(viperIds), reset)
                : single(reset);
    }
}
