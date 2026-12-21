package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.action.Actions;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.CharacterMoves;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscards;
import xyz.zlatanov.frakkintoasters.event.character.HereticDiscardEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.ship.ViperMarkVII;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.DISTANCE_LOOKUP_TABLE;

public class MoveEventProcessor extends EventProcessor<MoveEvent> {

    /**
     * Whether the player has anywhere to move, with a card to discard where the move leaves his ship: Leoben Conoy's
     * "Clouded" leaves him nowhere while Galactica is away and others stand at every New Caprica location he may enter.
     */
    public static boolean hasDestination(GameView game, PlayerView player) {
        if (!Actions.canMove(game, player)) {
            return false;
        }
        val from = game.locate(player.character()).orElseThrow(FrakCallTheAdmiralException::new);
        return Arrays.stream(Location.values())
                .anyMatch(destination -> eligible(game, player, from, destination)
                        && (area(from) == area(destination) || !player.skillCards().isEmpty()));
    }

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
        val isEligibleLocation = eligible(game, player, currentLocation(), destination);
        val shouldDiscardCard = !Objects.equals(area(currentLocation()), area(destination));
        val isDiscardingCard = discardCard != null;
        if (isDiscardingCard && !holdsSkillCards(List.of(discardCard))) {
            return false;
        }
        return isEligibleLocation && shouldDiscardCard == isDiscardingCard;
    }

    @Override
    public Followup process() {
        // Moving between ships is a discard the player chooses (rule 10.2.1), which "For Love" may reduce (FAQ).
        val cost = discardCard == null ? Followup.NONE
                : ForcedDiscards.pay(game, ops, player.number(), List.of(discardCard));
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
        return allOf(cost, heretic
                ? one(player.superCrisisCards().cards().stream().distinct()
                .map(card -> new HereticDiscardEvent(player.number(), card))
                .toArray(Event[]::new))
                : Followup.NONE);
    }

    private static boolean eligible(GameView game, PlayerView player, Location from, Location destination) {
        val shipToSpaceMovement = !from.isSpaceLocation() && destination.isSpaceLocation();
        // Nobody moves to Colonial One once "Bomb on Colonial One" destroyed it.
        return from != destination
                && !shipToSpaceMovement
                && !destination.isHazardousLocation()
                && !game.isDestroyed(destination)
                && !CharacterMoves.cloudedBlocks(game, player, destination)
                && validSpaceDistance(game, player, from, destination)
                && CharacterMoves.mayEnter(game, player, destination);
    }

    private static boolean validSpaceDistance(GameView game, PlayerView player, Location from, Location destination) {
        val isPiloting = from.isSpaceLocation();
        val isStayingInSpace = destination.isSpaceLocation();
        if (isPiloting && isStayingInSpace) {
            val distance = DISTANCE_LOOKUP_TABLE.get(from).get(destination);
            if (distance == null) {
                return false; // a fighter flies only around Galactica, not to the Cylon Fleet board
            }
            val fighter = game.boards().galactica().pilotedFighter(player.character()).orElseThrow();
            val maxDistance = 1 + (fighter instanceof ViperMarkVII ? 1 : 0);
            return distance <= maxDistance;
        } else {
            return true;
        }
    }

    private static LocationsArea area(Location location) {
        return Arrays.stream(LocationsArea.values())
                .filter(a -> a.locations().contains(location))
                .findFirst()
                .orElseThrow(FrakCallTheAdmiralException::new);
    }

    private Location currentLocation() {
        return game.locate(player.character()).orElseThrow(FrakCallTheAdmiralException::new);
    }
}
