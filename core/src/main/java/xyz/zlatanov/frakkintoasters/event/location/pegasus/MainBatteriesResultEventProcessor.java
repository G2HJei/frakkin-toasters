package xyz.zlatanov.frakkintoasters.event.location.pegasus;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;
import xyz.zlatanov.frakkintoasters.event.DamageHumanFighterEvent;
import xyz.zlatanov.frakkintoasters.event.DestroyRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ship.AlikeShips;
import xyz.zlatanov.frakkintoasters.event.ship.DestroyCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;

import static java.util.Comparator.comparingInt;
import static xyz.zlatanov.frakkintoasters.event.DestroyRaidersEventProcessor.destroyRaidersIn;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.GALACTICA_SPACE;

public class MainBatteriesResultEventProcessor extends EventProcessor<MainBatteriesResultEvent> {

    @Override
    protected boolean isValid() {
        return isSpaceArea(event.spaceLocation());
    }

    public static final RollFor ROLL_FOR = RollFor.of(RollSource.MAIN_BATTERIES, MainBatteriesResultEventProcessor::outcome);

    @Override
    public Followup process() {
        return switch (outcome(game.turn().dieRoll().result())) {
            case CIVILIAN_SHIP -> destroyCivilianShip();
            case VIPER -> damageViper();
            case TWO_RAIDERS -> destroyRaidersIn(game, event.spaceLocation(), 2);
            case FOUR_RAIDERS -> destroyRaidersIn(game, event.spaceLocation(), 4);
        };
    }

    private enum Hit {
        CIVILIAN_SHIP, VIPER, TWO_RAIDERS, FOUR_RAIDERS
    }

    private static Hit outcome(int roll) {
        if (roll == 1) {
            return Hit.CIVILIAN_SHIP;
        }
        if (roll <= 3) {
            return Hit.VIPER;
        }
        return roll <= 6 ? Hit.TWO_RAIDERS : Hit.FOUR_RAIDERS;
    }

    public static boolean isSpaceArea(Location location) {
        return location != null && GALACTICA_SPACE.locations().contains(location);
    }

    private Followup destroyCivilianShip() {
        // The options are the ships in the chosen space area, which a decision on the bare event couldn't keep.
        return one(galacticaBoard.shipsIn(event.spaceLocation(), CivilianShip.class)
                .stream()
                .sorted(comparingInt(Ship::id))
                .map(civilianShip -> new DestroyCivilianShipEvent(civilianShip.id()))
                .toArray(Event[]::new));
    }

    private Followup damageViper() {
        val fighters = galacticaBoard.humanFightersIn(event.spaceLocation()).stream()
                .sorted(comparingInt(Ship::id))
                .toList();
        return one(AlikeShips.firstOfEachKind(game, fighters).stream()
                .map(humanFighter -> new DamageHumanFighterEvent(humanFighter.id()))
                .toArray(Event[]::new));
    }
}
