package xyz.zlatanov.frakkintoasters.event.crossroads;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.AlertViperPilotEventProcessor;
import xyz.zlatanov.frakkintoasters.event.character.OfferAlertViperPilotEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ResetJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.player.LaunchViperEventProcessor;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_3;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_5_6;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.ASSAULT_RAPTOR;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.VIPER;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.VIPER_MARK_VII;
import static xyz.zlatanov.frakkintoasters.state.view.GalacticaBoardView.VIPER_LAUNCH_SPACES;

public class SetUpIonianBattleEventProcessor extends EventProcessor<SetUpIonianBattleEvent> {

    // the two areas above Galactica
    private static final List<Location> CYLON_AREAS = List.of(GALACTICA_SPACE_5_6, GALACTICA_SPACE_3);
    private static final int            RAIDERS     = 4;
    private static final int            VIPERS      = 2;
    // The plain vipers first, then the Mark VIIs and the assault raptors, which count as vipers (choices.md).
    private static final List<ShipType> VIPER_TYPES = List.of(VIPER, VIPER_MARK_VII, ASSAULT_RAPTOR);

    @Override
    public Followup process() {
        val reset = new ResetJumpPreparationEvent(); // the fleet marker back to the start
        return alertViperPilot(game, placeBattle(game, ops))
                .<Followup>map(offer -> all(offer, reset))
                .orElseGet(() -> single(reset));
    }

    /**
     * Rule 15.2's first two steps, which are rule 14.5's two at Galactica's return to New Caprica: a basestar and 4
     * raiders in each area above Galactica, then 2 vipers into each viper launch area.
     *
     * @return the vipers launched
     */
    public static List<Integer> placeBattle(GameView game, GameOps ops) {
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
            val area = VIPER_LAUNCH_SPACES.get(i % VIPER_LAUNCH_SPACES.size());
            VIPER_TYPES.stream()
                    .filter(type -> LaunchViperEventProcessor.canLaunchFromReserves(game, type, area))
                    .findFirst()
                    .ifPresent(type -> viperIds.add(ops.galactica().launchHumanFighter(type, area, null)));
        }
        return viperIds;
    }

    /**
     * Lee "Apollo" Adama's "Alert Viper Pilot": the vipers come from the "Reserves", so he may pilot one and take his
     * action at once (choices.md).
     */
    public static Optional<OfferAlertViperPilotEvent> alertViperPilot(GameView game, List<Integer> viperIds) {
        return AlertViperPilotEventProcessor.mayBeOffered(game) && !viperIds.isEmpty()
                ? Optional.of(new OfferAlertViperPilotEvent(viperIds))
                : Optional.empty();
    }
}
