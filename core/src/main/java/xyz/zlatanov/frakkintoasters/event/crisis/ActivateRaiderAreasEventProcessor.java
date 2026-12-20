package xyz.zlatanov.frakkintoasters.event.crisis;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.CharacterAbilities;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static java.util.stream.Collectors.toSet;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.GALACTICA_SPACE;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.ESCORT;

public class ActivateRaiderAreasEventProcessor extends EventProcessor<ActivateRaiderAreasEvent> {

    @Override
    protected boolean isValid() {
        return event.raiderShipIds() != null && event.raiderShipIds().stream().allMatch(Objects::nonNull);
    }

    // "If multiple space areas on the main game board contain ships that need to be activated, the ships are activated
    // one entire space area at a time in the order of the current player's choice." (rule 11.5) With one area, or when
    // the order can't change what any raider does, there is nothing to choose: the first area clockwise goes (choices.md).
    @Override
    public Followup process() {
        val areas = areasOf(game, event.raiderShipIds());
        if (areas.isEmpty()) {
            return NONE;
        }
        if (!orderMatters(game, areas, event.raiderShipIds())) {
            return single(new ActivateRaiderAreaEvent(areas.iterator().next(), event.raiderShipIds()));
        }
        return one(areas.stream()
                .map(area -> new ActivateRaiderAreaEvent(area, event.raiderShipIds()))
                .toArray(Event[]::new));
    }

    static Set<Location> areasOf(GameView game, List<Integer> raiderShipIds) {
        val galactica = game.boards().galactica();
        val inSpace = galactica.shipsInSpace(Raider.class).stream().map(Raider::id).toList();
        val areas = new LinkedHashSet<Location>();
        GALACTICA_SPACE.locations().forEach(area -> raiderShipIds.stream()
                .filter(inSpace::contains)
                .filter(id -> galactica.locate(galactica.shipInSpace(id, Raider.class)) == area)
                .findAny()
                .ifPresent(ignored -> areas.add(area)));
        return areas;
    }

    // A raider attacks a viper in its area, else destroys a civilian ship there, else moves toward the nearest civilian
    // ship, else attacks Galactica (ActivateRaiderEventProcessor). Each attack takes out at most one viper, so only the
    // raiders past an area's vipers may find none. The raiders of one area change what those of another do in two ways
    // only: they take the last civilian ship out of their area, which may turn the raiders of another area that find
    // neither a viper nor a civilian ship toward another area, or onto Galactica; or "Escort" destroys a viper of
    // another area instead of a civilian ship. Whether an area's civilian ships all go depends on the dice, so every
    // set of such areas counts. The rest of an order only changes which roll comes first.
    static boolean orderMatters(GameView game, Set<Location> areas, List<Integer> raiderShipIds) {
        val galactica = game.boards().galactica();
        val civilianAreas = galactica.shipsInSpace(CivilianShip.class).stream().map(galactica::locate).collect(toSet());
        val destroying = new ArrayList<Location>();
        val emptying = new ArrayList<Location>();
        val seeking = new ArrayList<Location>();
        for (val area : areas) {
            val raiders = galactica.shipsIn(area, Raider.class).stream()
                    .filter(raider -> raiderShipIds.contains(raider.id()))
                    .count();
            val pastTheVipers = Math.max(0, raiders - galactica.humanFightersIn(area).size());
            val civilians = galactica.shipsIn(area, CivilianShip.class).size();
            if (civilians > 0 && pastTheVipers > 0) {
                destroying.add(area);
            }
            if (civilians > 0 && pastTheVipers >= civilians) {
                emptying.add(area);
            }
            if (pastTheVipers > civilians) {
                seeking.add(area);
            }
        }

        val escort = game.players().stream().anyMatch(player -> CharacterAbilities.canUseMiracle(game, player, ESCORT));
        if (escort && destroying.stream().anyMatch(destroyer -> areas.stream()
                .anyMatch(area -> area != destroyer && !galactica.humanFightersIn(area).isEmpty()))) {
            return true;
        }

        for (val seeker : seeking) {
            val others = emptying.stream().filter(area -> area != seeker).toList();
            val destinations = new HashSet<Optional<Location>>();
            for (int emptied = 0; emptied < 1 << others.size(); emptied++) {
                val left = new HashSet<>(civilianAreas);
                left.remove(seeker); // its own civilian ships are gone before any of its raiders seeks
                for (int i = 0; i < others.size(); i++) {
                    if ((emptied >> i & 1) == 1) {
                        left.remove(others.get(i));
                    }
                }
                destinations.add(ActivateRaiderEventProcessor.towardNearestCivilianShip(seeker, left));
            }
            if (destinations.size() > 1) {
                return true;
            }
        }
        return false;
    }
}
