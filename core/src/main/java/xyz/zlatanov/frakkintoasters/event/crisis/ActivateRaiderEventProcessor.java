package xyz.zlatanov.frakkintoasters.event.crisis;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.AttackGalacticaEvent;
import xyz.zlatanov.frakkintoasters.event.AttackViperEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ship.AlikeShips;
import xyz.zlatanov.frakkintoasters.event.ship.DestroyCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.view.HumanFighterView;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.GALACTICA_SPACE;

public class ActivateRaiderEventProcessor extends EventProcessor<ActivateRaiderEvent> {

    private static final List<Location> SPACE_AREAS_CLOCKWISE = GALACTICA_SPACE.locations();

    @Override
    public Followup process() {
        if (game.cylonShipsHeld()) {
            return NONE; // "Negotiation": no Cylon ship launches or activates for the rest of the turn
        }
        val raider = galacticaBoard.shipInSpace(event.raiderShipId(), Raider.class);
        val location = galacticaBoard.locate(raider);

        val humanFighters = galacticaBoard.humanFightersIn(location);
        if (!humanFighters.isEmpty()) {
            if (game.turn().raidersToMiss().containsKey(location)) {
                ops.interrupts().raiderMissed(location); // "Run Interference": it misses, without a roll
                return Followup.NONE;
            }
            return attackViper(raider, humanFighters);
        }

        val civiliansHere = galacticaBoard.shipsIn(location, CivilianShip.class);
        if (!civiliansHere.isEmpty()) {
            return destroyCivilianShip(civiliansHere);
        }

        val civilianAreas = galacticaBoard.shipsInSpace(CivilianShip.class).stream().map(galacticaBoard::locate).toList();
        val next = towardNearestCivilianShip(location, civilianAreas);
        if (next.isPresent()) {
            ops.ship(raider.id()).moveTo(next.get());
            return Followup.NONE;
        }

        return single(new AttackGalacticaEvent(raider.id()));
    }

    /**
     * @return the area a raider with neither a viper nor a civilian ship in its own area moves to: one area toward the
     * nearest civilian ship, clockwise on a tie; none when no civilian ship is left, and it attacks Galactica
     */
    public static Optional<Location> towardNearestCivilianShip(Location raiderLocation, Collection<Location> civilianAreas) {
        val raiderIndex = SPACE_AREAS_CLOCKWISE.indexOf(raiderLocation);
        val size = SPACE_AREAS_CLOCKWISE.size();

        int bestDist = Integer.MAX_VALUE;
        boolean moveClockwise = true;

        for (val civilianArea : civilianAreas) {
            val civIndex = SPACE_AREAS_CLOCKWISE.indexOf(civilianArea);
            val clockwiseDist = (civIndex - raiderIndex + size) % size;
            val counterClockwiseDist = (raiderIndex - civIndex + size) % size;
            val minDist = Math.min(clockwiseDist, counterClockwiseDist);

            if (minDist < bestDist) {
                bestDist = minDist;
                moveClockwise = clockwiseDist <= counterClockwiseDist;
            } else if (minDist == bestDist && clockwiseDist <= counterClockwiseDist) {
                moveClockwise = true;
            }
        }
        if (bestDist == Integer.MAX_VALUE) {
            return Optional.empty();
        }

        val nextIndex = moveClockwise
                ? (raiderIndex + 1) % size
                : (raiderIndex - 1 + size) % size;
        return Optional.of(SPACE_AREAS_CLOCKWISE.get(nextIndex));
    }

    private Followup attackViper(Raider raider, List<HumanFighterView> humanFighters) {
        val unmanned = humanFighters.stream().filter(s -> s.pilot() == null).toList();
        val targets = (!unmanned.isEmpty() ? unmanned : humanFighters).stream()
                .sorted(Comparator.comparingInt(HumanFighterView::id))
                .toList();
        return Followup.one(AlikeShips.firstOfEachKind(game, targets).stream()
                .map(s -> new AttackViperEvent(raider.id(), s.id()))
                .toArray(Event[]::new));
    }

    private Followup destroyCivilianShip(List<CivilianShip> civilians) {
        return one(civilians.stream()
                .map(c -> new DestroyCivilianShipEvent(c.id()))
                .toArray(Event[]::new));
    }
}
