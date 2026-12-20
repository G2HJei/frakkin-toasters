package xyz.zlatanov.frakkintoasters.state.board;

import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.val;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.state.board.Location.*;

@Getter
@Accessors(fluent = true)
public enum LocationsArea {
    GALACTICA(
            FTL_CONTROL,
            WEAPONS_CONTROL,
            COMMUNICATIONS,
            RESEARCH_LAB,
            ARMORY,
            COMMAND,
            ADMIRALS_QUARTERS,
            HANGAR_DECK,
            SICKBAY,
            BRIG),
    GALACTICA_SPACE( // in clockwise order, from the area at 1 o'clock
            GALACTICA_SPACE_3,
            GALACTICA_SPACE_1,
            GALACTICA_SPACE_2,
            GALACTICA_SPACE_4,
            GALACTICA_SPACE_7_8,
            GALACTICA_SPACE_5_6),
    COLONIAL_ONE(
            QUORUM_CHAMBER,
            PRESS_ROOM,
            PRESIDENTS_OFFICE,
            ADMINISTRATION),
    CYLON_LOCATIONS(
            BASESTAR_BRIDGE,
            CAPRICA,
            CYLON_FLEET,
            HUMAN_FLEET,
            RESURRECTION_SHIP,
            HUB_DESTROYED),
    CYLON_FLEET_SPACE(
            CYLON_FLEET_SPACE_1,
            CYLON_FLEET_SPACE_2,
            CYLON_FLEET_SPACE_3,
            CYLON_FLEET_SPACE_4,
            CYLON_FLEET_SPACE_5_6,
            CYLON_FLEET_SPACE_7_8),
    PEGASUS(
            PEGASUS_CIC,
            AIRLOCK,
            MAIN_BATTERIES,
            ENGINE_ROOM),
    REBEL_BASESTAR(
            HYBRID_TANK,
            DATASTREAM,
            RAIDER_BAY),
    DEMETRIUS(
            BRIDGE,
            TACTICAL_PLOT,
            CAPTAINS_CABIN),
    NEW_CAPRICA(
            MEDICAL_CENTER,
            RESISTANCE_HQ,
            DETENTION,
            OCCUPATION_AUTHORITY,
            BREEDERS_CANYON,
            SHIPYARD);

    private final List<Location> locations;

    private static final Map<Location, LocationsArea> BY_LOCATION = new java.util.EnumMap<>(Location.class);

    static {
        for (val area : values()) {
            area.locations.forEach(location -> BY_LOCATION.put(location, area));
        }
    }

    public static LocationsArea of(Location location) {
        return BY_LOCATION.get(location);
    }

    public static final List<Location> SPACE_LOCATIONS     = Stream.of(GALACTICA_SPACE.locations(), CYLON_FLEET_SPACE.locations()).flatMap(List::stream).toList();
    public static final List<Location> HAZARDOUS_LOCATIONS = List.of(SICKBAY, BRIG, RESURRECTION_SHIP, HUB_DESTROYED, MEDICAL_CENTER, DETENTION); // rule 8.3.1

    public static final Map<Location, Map<Location, Integer>> DISTANCE_LOOKUP_TABLE = Map.of(
            GALACTICA_SPACE_1, Map.of(
                    GALACTICA_SPACE_2, 1,
                    GALACTICA_SPACE_4, 2,
                    GALACTICA_SPACE_7_8, 3,
                    GALACTICA_SPACE_5_6, 2,
                    GALACTICA_SPACE_3, 1),
            GALACTICA_SPACE_2, Map.of(
                    GALACTICA_SPACE_4, 1,
                    GALACTICA_SPACE_7_8, 2,
                    GALACTICA_SPACE_5_6, 3,
                    GALACTICA_SPACE_3, 2,
                    GALACTICA_SPACE_1, 1),
            GALACTICA_SPACE_4, Map.of(
                    GALACTICA_SPACE_7_8, 1,
                    GALACTICA_SPACE_5_6, 2,
                    GALACTICA_SPACE_3, 3,
                    GALACTICA_SPACE_1, 2,
                    GALACTICA_SPACE_2, 1),
            GALACTICA_SPACE_7_8, Map.of(
                    GALACTICA_SPACE_5_6, 1,
                    GALACTICA_SPACE_3, 2,
                    GALACTICA_SPACE_1, 3,
                    GALACTICA_SPACE_2, 2,
                    GALACTICA_SPACE_4, 1),
            GALACTICA_SPACE_5_6, Map.of(
                    GALACTICA_SPACE_3, 1,
                    GALACTICA_SPACE_1, 2,
                    GALACTICA_SPACE_2, 3,
                    GALACTICA_SPACE_4, 2,
                    GALACTICA_SPACE_7_8, 1),
            GALACTICA_SPACE_3, Map.of(
                    GALACTICA_SPACE_1, 1,
                    GALACTICA_SPACE_2, 2,
                    GALACTICA_SPACE_4, 3,
                    GALACTICA_SPACE_7_8, 2,
                    GALACTICA_SPACE_5_6, 1)
    );

    LocationsArea(Location... locations) {
        this.locations = List.of(locations);
    }

}
