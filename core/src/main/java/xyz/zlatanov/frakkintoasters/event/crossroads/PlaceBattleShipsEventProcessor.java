package xyz.zlatanov.frakkintoasters.event.crossroads;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.AlertViperPilotEventProcessor;
import xyz.zlatanov.frakkintoasters.event.character.OfferAlertViperPilotEvent;
import xyz.zlatanov.frakkintoasters.event.player.LaunchViperEventProcessor;
import xyz.zlatanov.frakkintoasters.event.ship.Launches;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_3;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_5_6;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.*;
import static xyz.zlatanov.frakkintoasters.state.view.GalacticaBoardView.VIPER_LAUNCH_SPACES;

public class PlaceBattleShipsEventProcessor extends EventProcessor<PlaceBattleShipsEvent> {

    // the two areas above Galactica
    private static final List<Location> CYLON_AREAS = List.of(GALACTICA_SPACE_5_6, GALACTICA_SPACE_3);
    // The plain vipers first, then the Mark VIIs and the assault raptors, which count as vipers (choices.md).
    private static final List<ShipType> VIPER_TYPES = List.of(VIPER, VIPER_MARK_VII, ASSAULT_RAPTOR);

    /**
     * Rule 15.2's first two steps, which are rule 14.5's two at Galactica's return to New Caprica: a basestar and 4
     * raiders in each area above Galactica, then 2 vipers into each viper launch area.
     */
    public static Followup placeBattle(GameView game, GameOps ops) {
        return allOf(place(game, ops, BASESTAR), place(game, ops, RAIDER), place(game, ops, VIPER));
    }

    @Override
    protected boolean isValid() {
        return (event.shipType() == BASESTAR || event.shipType() == RAIDER || event.shipType() == VIPER)
                && options(game, event.shipType()).contains(event);
    }

    @Override
    public Followup process() {
        return put(game, ops, event);
    }

    // "The current player chooses where to place ships if there are not enough left" (Corey Konieczka in the BoardGameGeek
    // FAQ; rule 13.4).
    private static Followup place(GameView game, GameOps ops, ShipType type) {
        val options = options(game, type);
        return switch (options.size()) {
            case 0 -> NONE;
            case 1 -> put(game, ops, options.getFirst());
            default -> one(options.toArray(PlaceBattleShipsEvent[]::new));
        };
    }

    private static List<PlaceBattleShipsEvent> options(GameView game, ShipType type) {
        val areas = type == VIPER ? VIPER_LAUNCH_SPACES : CYLON_AREAS;
        val perArea = switch (type) {
            case BASESTAR -> 1;
            case RAIDER -> 4;
            default -> 2;
        };
        val placed = Math.min(left(game, type), perArea * areas.size());
        val options = new ArrayList<PlaceBattleShipsEvent>();
        for (int first = Math.min(perArea, placed); placed > 0 && first >= Math.max(0, placed - perArea); first--) {
            options.add(first == 0 ? new PlaceBattleShipsEvent(type, areas.getLast(), placed, null, 0)
                    : new PlaceBattleShipsEvent(type, areas.getFirst(), first, first == placed ? null : areas.getLast(), placed - first));
        }
        return options;
    }

    private static int left(GameView game, ShipType type) {
        return type == VIPER
                ? (int) game.boards().galactica().reserves().stream()
                .filter(ship -> VIPER_TYPES.contains(ShipType.of(ship.getClass())))
                .count()
                : Launches.left(game, type);
    }

    // One at a time and alternating, so that both areas get their share of the Mark VIIs (choices.md)
    private static Followup put(GameView game, GameOps ops, PlaceBattleShipsEvent ships) {
        val viperIds = new ArrayList<Integer>();
        for (int i = 0; i < Math.max(ships.count(), ships.otherCount()); i++) {
            if (i < ships.count()) {
                put(game, ops, ships.shipType(), ships.location(), viperIds);
            }
            if (i < ships.otherCount()) {
                put(game, ops, ships.shipType(), ships.otherLocation(), viperIds);
            }
        }
        // Lee "Apollo" Adama's "Alert Viper Pilot": the vipers come from the "Reserves", so he may pilot one and take his
        // action at once (choices.md).
        return AlertViperPilotEventProcessor.mayBeOffered(game) && !viperIds.isEmpty()
                ? single(new OfferAlertViperPilotEvent(viperIds))
                : NONE;
    }

    private static void put(GameView game, GameOps ops, ShipType type, Location area, List<Integer> viperIds) {
        switch (type) {
            // taken as rule 11.4.2 takes them when the supply runs out
            case BASESTAR -> ops.galactica().placeBasestar(area);
            case RAIDER -> ops.galactica().placeRaider(area);
            default -> VIPER_TYPES.stream()
                    .filter(viper -> LaunchViperEventProcessor.canLaunchFromReserves(game, viper, area))
                    .findFirst()
                    .ifPresent(viper -> viperIds.add(ops.galactica().launchHumanFighter(viper, area, null)));
        }
    }
}
