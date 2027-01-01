package xyz.zlatanov.frakkintoasters.fuzz;

import lombok.val;

import xyz.zlatanov.frakkintoasters.event.endgame.WinChecks;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEventProcessor;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.board.NewCapricaStep;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.track.BoardingParty;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.Arrays;
import java.util.Optional;

/**
 * The ending of a finished game, read from its final state: the rule's condition that holds. The event that ended the
 * game doesn't tell, because the engine checks the board after any event.
 */
public final class Endings {

    public enum Ending {
        FUEL_AT_0("Fuel at 0"),
        FOOD_AT_0("Food at 0"),
        MORALE_AT_0("Morale at 0"),
        POPULATION_AT_0("Population at 0"),
        GALACTICA_DESTROYED("6 damaged Galactica locations"),
        BOARDED("Centurions at the end of the Boarding Party track"),
        NO_CHARACTER_LEFT("No character left to choose"),
        KOBOL_HUMANS("Kobol, the humans win"),
        KOBOL_CYLONS("Kobol, a resource at 0 after the Personal Goals"),
        EARTH_HUMANS("Earth, the humans win"),
        EARTH_CYLONS("Earth, a resource at 0 after the Personal Goals"),
        IONIAN_HUMANS("Ionian Nebula, the humans win"),
        IONIAN_CYLONS("Ionian Nebula, a resource at 0 after the Personal Goals"),
        NEW_CAPRICA_HUMANS("New Caprica, the humans win"),
        NEW_CAPRICA_CYLONS("New Caprica, a resource at 0 after the Personal Goals"),
        NO_HUMAN_LEFT("No human left after the Trial"),
        CYLON_HANDICAP("The humans' win given to the Cylons for their handicap");

        public final String label;

        Ending(String label) {
            this.label = label;
        }
    }

    private static final int DAMAGED_LOCATIONS_TO_DESTROY_GALACTICA = 6;

    private Endings() {
    }

    private static Ending humansWin(ObjectiveCard objective) {
        return switch (objective) {
            case KOBOL -> Ending.KOBOL_HUMANS;
            case EARTH -> Ending.EARTH_HUMANS;
            case IONIAN_NEBULA -> Ending.IONIAN_HUMANS;
            case NEW_CAPRICA -> Ending.NEW_CAPRICA_HUMANS;
        };
    }

    private static Ending cylonsWin(ObjectiveCard objective) {
        return switch (objective) {
            case KOBOL -> Ending.KOBOL_CYLONS;
            case EARTH -> Ending.EARTH_CYLONS;
            case IONIAN_NEBULA -> Ending.IONIAN_CYLONS;
            case NEW_CAPRICA -> Ending.NEW_CAPRICA_CYLONS;
        };
    }

    public static Optional<Ending> classify(GameView game) {
        val winner = game.outcome();
        if (winner.isEmpty()) {
            return Optional.empty();
        }
        val reached = objectiveReached(game);
        val depleted = depleted(game);
        if (winner.get() == Team.HUMANS) {
            return reached && depleted.isEmpty() ? Optional.of(humansWin(game.objective())) : Optional.empty();
        }
        // These two and the last character end the game at once, and then the Personal Goals may still empty a resource.
        val galactica = game.boards().galactica();
        val damaged = LocationsArea.GALACTICA.locations().stream().filter(galactica::isDamaged).count();
        if (damaged >= DAMAGED_LOCATIONS_TO_DESTROY_GALACTICA) {
            return Optional.of(Ending.GALACTICA_DESTROYED);
        }
        if (galactica.boardingPartyTrack().containsValue(BoardingParty.HUMANS_LOSE)) {
            return Optional.of(Ending.BOARDED);
        }
        // the Trial eliminated the last human (rule 15.4.1, choices.md)
        if (game.crossroads() != null && game.players().stream().noneMatch(PlayerView::isHuman)) {
            return Optional.of(Ending.NO_HUMAN_LEFT);
        }
        if (reached && depleted.isPresent()) {
            return Optional.of(cylonsWin(game.objective()));
        }
        if (reached && WinChecks.humansFallShort(game)) {
            return Optional.of(Ending.CYLON_HANDICAP);
        }
        if (game.players().stream().anyMatch(player -> player.character() == null)
                && Arrays.stream(Character.values()).noneMatch(character ->
                SelectCharacterEventProcessor.canBeSelected(game, character))) {
            return Optional.of(Ending.NO_CHARACTER_LEFT);
        }
        return depleted;
    }

    // the final jump's distance, or New Caprica left behind on the Admiral's order (rule 14.6)
    private static boolean objectiveReached(GameView game) {
        val finalJumpDistance = game.objective().finalJumpDistance();
        return finalJumpDistance == null
                ? game.boards().newCaprica().step() == NewCapricaStep.LEFT
                : game.distanceTraveled() >= finalJumpDistance;
    }

    private static Optional<Ending> depleted(GameView game) {
        val galactica = game.boards().galactica();
        if (galactica.fuel() <= 0) {
            return Optional.of(Ending.FUEL_AT_0);
        }
        if (galactica.food() <= 0) {
            return Optional.of(Ending.FOOD_AT_0);
        }
        if (galactica.morale() <= 0) {
            return Optional.of(Ending.MORALE_AT_0);
        }
        if (galactica.population() <= 0) {
            return Optional.of(Ending.POPULATION_AT_0);
        }
        return Optional.empty();
    }
}
