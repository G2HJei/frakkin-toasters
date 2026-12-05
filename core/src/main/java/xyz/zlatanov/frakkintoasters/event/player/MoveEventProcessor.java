package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.action.Actions;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.CharacterMoves;
import xyz.zlatanov.frakkintoasters.event.character.HereticDiscardEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.ship.ViperMarkVII;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.DISTANCE_LOOKUP_TABLE;

public class MoveEventProcessor extends EventProcessor<MoveEvent> {

    private SkillCard discardCard;
    private Location  destination;

    @Override
    protected void init() {
        discardCard = event.discardCard();
        destination = event.destination();
    }

    @Override
    public boolean isValid() {
        if (destination == null || !Actions.canMove(game, player)) {
            return false; // e.g. a "Stranded" Karl "Helo" Agathon, a character in the "Brig", "Heretic"
        }
        val isEligibleLocation = isEligibleLocation();
        val shouldDiscardCard = !Objects.equals(startingArea(), targetArea());
        val isDiscardingCard = discardCard != null;
        if (isDiscardingCard && !holdsSkillCards(List.of(discardCard))) {
            return false;
        }
        return isEligibleLocation && shouldDiscardCard == isDiscardingCard;
    }

    @Override
    public Followup process() {
        if (discardCard != null) {
            ops.player(player.number()).discard(discardCard);
        }
        // Moving between ships is a discard the player chooses (rule 10.2.1).
        val mutinyCard = discardCard == null ? Followup.NONE
                : TreacheryDiscards.mutinyCardFor(game, ops, player.number(), List.of(discardCard));
        val heretic = CharacterMoves.hereticCost(game, player);
        val playerCharacter = player.character();
        val isPiloting = currentLocation().isSpaceLocation();
        val isStayingInSpace = destination.isSpaceLocation();
        if (isPiloting) {
            val ship = galacticaBoard.pilotedFighter(player.character()).orElseThrow();
            if (isStayingInSpace) {
                ops.ship(ship.id()).moveTo(destination);
            } else {
                ops.ship(ship.id()).land(destination);
            }
        } else {
            ops.player(playerCharacter).moveTo(destination);
        }
        // "Heretic": leaving the "Resurrection Ship" costs D'Anna Biers a Super Crisis Card of her choice.
        return allOf(mutinyCard, heretic
                ? one(player.superCrisisCards().cards().stream().distinct()
                .map(card -> new HereticDiscardEvent(player.number(), card))
                .toArray(Event[]::new))
                : Followup.NONE);
    }

    private boolean isEligibleLocation() {
        val isHuman = game.player(event.playerNumber()).isHuman();
        val cylonLocation = destination.isCylonLocation();
        val hazardousLocation = destination.isHazardousLocation();
        val currentLocation = currentLocation();
        val isMovingToDifferentLocation = currentLocation != destination;
        val shipToSpaceMovement = !currentLocation.isSpaceLocation() && destination.isSpaceLocation();
        // Nobody moves to Colonial One once "Bomb on Colonial One" destroyed it.
        return isMovingToDifferentLocation
                && !shipToSpaceMovement
                && !hazardousLocation
                && !game.isDestroyed(destination)
                && game.inPlay(destination)
                && !CharacterMoves.cloudedBlocks(game, player, destination)
                && validSpaceDistance(currentLocation)
                && isHuman != cylonLocation;
    }

    private boolean validSpaceDistance(Location currentLocation) {
        val isPiloting = currentLocation.isSpaceLocation();
        val isStayingInSpace = destination.isSpaceLocation();
        if (isPiloting && isStayingInSpace) {
            val distance = DISTANCE_LOOKUP_TABLE.get(currentLocation).get(destination);
            if (distance == null) {
                return false; // a fighter flies only around Galactica, not to the Cylon Fleet board
            }
            val fighter = galacticaBoard.pilotedFighter(player.character()).orElseThrow();
            val maxDistance = 1 + (fighter instanceof ViperMarkVII ? 1 : 0);
            return distance <= maxDistance;
        } else {
            return true;
        }
    }

    private LocationsArea startingArea() {
        return getLocationArea(currentLocation());
    }

    private LocationsArea targetArea() {
        return getLocationArea(destination);
    }

    private LocationsArea getLocationArea(Location location) {
        return Arrays.stream(LocationsArea.values())
                .filter(a -> a.locations().contains(location))
                .findFirst()
                .orElseThrow(FrakCallTheAdmiralException::new);
    }

    private Location currentLocation() {
        return game.locate(player.character()).orElseThrow(FrakCallTheAdmiralException::new);
    }
}
