package xyz.zlatanov.frakkintoasters.event.location.rebelbasestar;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.ViperActivationRoundEvent;
import xyz.zlatanov.frakkintoasters.event.character.AlertViperPilotEventProcessor;
import xyz.zlatanov.frakkintoasters.event.character.OfferAlertViperPilotEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaiderAreasEvent;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.CYLON_FLEET_SPACE;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.GALACTICA_SPACE;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.ASSAULT_RAPTOR;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.RAIDER;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.VIPER;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.VIPER_MARK_VII;

public class RaiderBayEventProcessor extends LocationActionProcessor<RaiderBayEvent> {

    static final int RAIDERS = 2;
    static final int VIPERS  = 4;

    // The plain vipers first, then the Mark VIIs and the assault raptors, which count as vipers (choices.md).
    private static final List<ShipType> VIPER_TYPES = List.of(VIPER, VIPER_MARK_VII, ASSAULT_RAPTOR);

    public static boolean canAct(GameView game, PlayerView player) {
        return RebelBasestarCost.canPay(player) && (raidersLeft(game) > 0 || vipersInReserves(game) > 0);
    }

    // As every raider placement: the supply, then the Cylon Fleet board (rule 11.4.2).
    static int raidersLeft(GameView game) {
        val fleet = game.boards().cylonFleet();
        return game.cylonShips().available(RAIDER)
                + CYLON_FLEET_SPACE.locations().stream().mapToInt(area -> fleet.shipsIn(area, Raider.class).size()).sum();
    }

    static long vipersInReserves(GameView game) {
        return game.boards().galactica().reserves().stream()
                .filter(ship -> VIPER_TYPES.stream().anyMatch(type -> ship.getClass() == type.shipClass()))
                .count();
    }

    @Override
    protected boolean isValidAction() {
        val type = event.shipType();
        return RebelBasestarCost.canPay(player, event.superCrisisCard())
                && event.area() != null && GALACTICA_SPACE.locations().contains(event.area())
                && (type == RAIDER && raidersLeft(game) > 0 || type == VIPER && vipersInReserves(game) > 0);
    }

    // As many as are left, up to 2 or 4 (rule 13.4), then only those activate (rule 9.10.2).
    @Override
    protected Followup act() {
        RebelBasestarCost.pay(ops, player, event.superCrisisCard());
        return event.shipType() == RAIDER ? raiders() : vipers();
    }

    private Followup raiders() {
        val ids = new ArrayList<Integer>();
        for (int i = 0; i < RAIDERS; i++) {
            ops.galactica().placeRaider(event.area()).ifPresent(ids::add);
        }
        ids.sort(null); // in one area, so their order is only the order of the log
        return ids.isEmpty() ? NONE : all(new ActivateRaiderAreasEvent(ids));
    }

    // Lee "Apollo" Adama's "Alert Viper Pilot" may take one of them before they activate, and its action interrupts the
    // activating player; a viper he pilots then is his, and its round skips it (rule 9.10.2).
    private Followup vipers() {
        val viperIds = new ArrayList<Integer>();
        for (int i = 0; i < VIPERS; i++) {
            nextViperType().ifPresent(type -> viperIds.add(ops.galactica().launchHumanFighter(type, event.area(), null)));
        }
        val events = new ArrayList<Event>();
        if (AlertViperPilotEventProcessor.mayBeOffered(game)) {
            events.add(new OfferAlertViperPilotEvent(viperIds));
        }
        viperIds.forEach(id -> events.add(new ViperActivationRoundEvent(player.number(), id, 1, false)));
        return all(events.toArray(Event[]::new));
    }

    private Optional<ShipType> nextViperType() {
        val reserves = game.boards().galactica().reserves();
        return VIPER_TYPES.stream()
                .filter(type -> reserves.stream().anyMatch(ship -> ship.getClass() == type.shipClass()))
                .findFirst();
    }
}
