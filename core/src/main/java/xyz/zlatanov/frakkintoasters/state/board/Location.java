package xyz.zlatanov.frakkintoasters.state.board;

import java.util.List;
import java.util.Map;

import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.*;

public enum Location {
    FTL_CONTROL,
    WEAPONS_CONTROL,
    COMMUNICATIONS,
    RESEARCH_LAB,
    ARMORY,
    COMMAND,
    ADMIRALS_QUARTERS,
    HANGAR_DECK,
    SICKBAY,
    BRIG,

    QUORUM_CHAMBER,
    PRESS_ROOM,
    PRESIDENTS_OFFICE,
    ADMINISTRATION,

    // numbered as the Cylon Fleet board's areas that lead to them, declared clockwise from the one at 1 o'clock
    GALACTICA_SPACE_3,
    GALACTICA_SPACE_1,
    GALACTICA_SPACE_2,
    GALACTICA_SPACE_4,
    GALACTICA_SPACE_7_8,
    GALACTICA_SPACE_5_6,

    PEGASUS_CIC,
    AIRLOCK,
    MAIN_BATTERIES,
    ENGINE_ROOM,

    CAPRICA,
    CYLON_FLEET,
    HUMAN_FLEET,
    RESURRECTION_SHIP,
    HUB_DESTROYED, // the Cylon Locations overlay's other side (rule 9.5.1): in play instead of the "Resurrection Ship"

    BASESTAR_BRIDGE,
    CYLON_FLEET_SPACE_1,
    CYLON_FLEET_SPACE_2,
    CYLON_FLEET_SPACE_3,
    CYLON_FLEET_SPACE_4,
    CYLON_FLEET_SPACE_5_6,
    CYLON_FLEET_SPACE_7_8,

    // the Rebel Basestar board (rule 9.10): in play once "Cylon Civil War" resolves, Earth only
    HYBRID_TANK,
    DATASTREAM,
    RAIDER_BAY,

    // the Demetrius board (rule 9.9), Earth only
    BRIDGE,
    TACTICAL_PLOT,
    CAPTAINS_CABIN,

    // the New Caprica board (rule 9.8): in play from the New Caprica phase on (rule 14.2), New Caprica only
    MEDICAL_CENTER,
    RESISTANCE_HQ,
    DETENTION,
    OCCUPATION_AUTHORITY,
    BREEDERS_CANYON,
    SHIPYARD;

    public boolean isSpaceLocation() {
        return SPACE_LOCATIONS.contains(this);
    }

    public boolean isHazardousLocation() {
        return HAZARDOUS_LOCATIONS.contains(this);
    }

    /**
     * @return the Cylon locations (the "Basestar Bridge" among them) and the Cylon Fleet board's space areas
     */
    public boolean isCylonLocation() {
        return area() == CYLON_LOCATIONS || area() == CYLON_FLEET_SPACE;
    }

    public LocationsArea area() {
        return LocationsArea.of(this);
    }

    public List<Location> adjacentLocations() {
        assert GALACTICA_SPACE.locations().contains(this);
        return DISTANCE_LOOKUP_TABLE.get(this)
                .entrySet()
                .stream()
                .filter(es -> es.getValue() == 1)
                .map(Map.Entry::getKey)
                // Map.of iterates in an order that changes with each JVM start: sorted, a seed plays the same game
                .sorted()
                .toList();
    }
}
