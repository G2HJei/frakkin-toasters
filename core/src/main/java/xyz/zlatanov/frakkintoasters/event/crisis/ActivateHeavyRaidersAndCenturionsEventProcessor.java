package xyz.zlatanov.frakkintoasters.event.crisis;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.board.AdvancePursuitTrackEvent;
import xyz.zlatanov.frakkintoasters.event.ship.HeavyRaiderBoardsEvent;
import xyz.zlatanov.frakkintoasters.event.ship.Launches;
import xyz.zlatanov.frakkintoasters.event.ship.PlaceShipOnCylonFleetBoardEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.ship.HeavyRaider;
import xyz.zlatanov.frakkintoasters.state.view.BasestarView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.HEAVY_RAIDER;
import static xyz.zlatanov.frakkintoasters.state.view.GalacticaBoardView.VIPER_LAUNCH_SPACES;

public class ActivateHeavyRaidersAndCenturionsEventProcessor extends EventProcessor<ActivateHeavyRaidersAndCenturionsEvent> {

    private static final Map<Location, Location> NEXT_STEP_TOWARD_LAUNCH = Map.of(
            GALACTICA_SPACE_3, GALACTICA_SPACE_1,
            GALACTICA_SPACE_1, GALACTICA_SPACE_2,
            GALACTICA_SPACE_7_8, GALACTICA_SPACE_4,
            GALACTICA_SPACE_5_6, GALACTICA_SPACE_7_8);

    @Override
    public Followup process() {
        if (game.cylonShipsHeld()) {
            return NONE; // "Negotiation", or Galactica is away (rule 14.4.1)
        }
        val heavyRaiders = galacticaBoard.shipsInSpace(HeavyRaider.class);
        val basestars = galacticaBoard.shipsInSpace(BasestarView.class);
        val noCenturionsInPlay = galacticaBoard.boardingPartyTrack().isEmpty();

        ops.galactica().advanceBoardingParty(); // the engine's WinChecks end the game when a centurion reaches the end
        if (heavyRaiders.isEmpty() && basestars.isEmpty() && noCenturionsInPlay) {
            return Followup.all(
                    new PlaceShipOnCylonFleetBoardEvent(HEAVY_RAIDER),
                    new AdvancePursuitTrackEvent());
        }
        if (heavyRaiders.isEmpty()) {
            return Launches.fromEachBasestar(game, ops, HEAVY_RAIDER, 1);
        }
        val boarding = heavyRaiders.stream()
                .filter(heavyRaider -> VIPER_LAUNCH_SPACES.contains(galacticaBoard.locate(heavyRaider)))
                .toList();
        for (val hr : heavyRaiders) {
            if (!boarding.contains(hr)) {
                ops.ship(hr.id()).moveTo(NEXT_STEP_TOWARD_LAUNCH.get(galacticaBoard.locate(hr)));
            }
        }
        val centurions = game.cylonShips().availableCenturions();
        if (centurions == 0 || centurions >= boarding.size()) {
            boarding.forEach(hr -> ops.ship(hr.id()).boardGalactica());
            return Followup.NONE;
        }
        return tooFewCenturions(boarding, centurions);
    }

    // "The current player always decides ... which ones are not placed" (rule 13.4): how many of the heavy raiders board
    // from each of the two areas with a viper launch icon, the rest staying where they are (rule 11.5.3).
    private Followup tooFewCenturions(List<HeavyRaider> boarding, int centurions) {
        val areas = boarding.stream().collect(groupingBy(galacticaBoard::locate, TreeMap::new, toList()));
        val first = areas.firstEntry().getValue();
        val second = areas.size() == 1 ? List.<HeavyRaider>of() : areas.lastEntry().getValue();
        val options = new ArrayList<Followup>();
        for (int fromFirst = Math.min(first.size(), centurions); fromFirst >= Math.max(0, centurions - second.size()); fromFirst--) {
            options.add(Followup.all(Stream.concat(first.stream().limit(fromFirst), second.stream().limit(centurions - fromFirst))
                    .map(heavyRaider -> new HeavyRaiderBoardsEvent(heavyRaider.id()))
                    .toArray(Event[]::new)));
        }
        return Followup.one(options.toArray(Followup[]::new));
    }
}
