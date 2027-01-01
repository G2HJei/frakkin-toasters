package xyz.zlatanov.frakkintoasters.event.endgame;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.GameEnded;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.MotiveCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

class CylonsWinEventProcessorTest extends EventTestHarness<CylonsWinEvent> {

    @Test
    void theCylonsWin() {
        humans();

        execute(new CylonsWinEvent());

        assertEquals(Optional.of(CYLONS), game.outcome());
        assertEquals(List.of(new GameEnded(CYLONS, List.of())), journal.facts());
    }

    // "If you are a human player and this card has not been revealed by the end of the game, lose" its resource: a hidden
    // Cylon is a human player, a revealed one isn't (rule 16.2).
    @Test
    void theUnrevealedPersonalGoalsTakeTheirResources() {
        humans();
        player(1).loyaltyCards().addOnTop(NOT_CYLON_USE_CAUTION);                            // population
        player(2).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG, NOT_CYLON_SELF_DESTRUCTION);   // morale
        player(3).loyaltyCards().addOnTop(CYLON_SEND_TO_SICKBAY, NOT_CYLON_ACQUIRE_POWER).reveal(CYLON_SEND_TO_SICKBAY);
        val population = galacticaBoard.population();
        val morale = galacticaBoard.morale();
        val food = galacticaBoard.food();

        execute(new CylonsWinEvent());

        assertEquals(List.of(population - 1, morale - 1, food),
                List.of(galacticaBoard.population(), galacticaBoard.morale(), galacticaBoard.food()));
        assertEquals(List.of(2, 3), game.winners());
    }

    @Test
    void aResourceAtZeroHasNothingLeftForAPersonalGoalToTake() {
        humans();
        player(1).loyaltyCards().addOnTop(NOT_CYLON_SELFISH);
        galacticaBoard.decreaseFuel(galacticaBoard.fuel());

        execute(new CylonsWinEvent());

        assertEquals(List.of(new GameEnded(CYLONS, List.of())), journal.facts());
    }

    // "Motive Cards that include the phrase, 'Reveal this card if the game is over,' cannot be revealed until after
    // resources have been reduced for all unrevealed Personal Goal Loyalty Cards." (rule 16.3.1)
    @Test
    void thePersonalGoalsCanCostACylonLeaderHisMotiveCards() {
        humansAndALeader();
        player(4).motiveCards().addOnTop(SUBJECTS_TO_STUDY, A_FALSE_SENSE_OF_SECURITY, KEEP_THEM_DOCILE, IMPROVE_EFFICIENCY);
        galacticaBoard.decreasePopulation(galacticaBoard.population() - 4); // "population is at 4 or more"
        galacticaBoard.decreaseMorale(galacticaBoard.morale() - 3);         // "morale is at 3 or more"
        galacticaBoard.decreaseFood(galacticaBoard.food() - 4);

        execute(new CylonsWinEvent());

        assertEquals(List.of(KEEP_THEM_DOCILE), game.player(4).motiveCards().revealedCards());
        assertEquals(List.of(), game.winners());
    }

    @Test
    void thePersonalGoalsCanBringACylonLeaderHisMotiveCards() {
        humansAndALeader();
        player(4).motiveCards().addOnTop(SUBJECTS_TO_STUDY, HARVEST_THEIR_RESOURCES, PRESSURE_THEIR_LEADERS, IMPROVE_EFFICIENCY);
        galacticaBoard.decreaseMorale(galacticaBoard.morale() - 6); // "morale is 5 or less"

        execute(new CylonsWinEvent());

        // one card may stay unrevealed (rule 16.3.2), and without the goal it would be two
        assertEquals(3, game.player(4).motiveCards().revealedCards().size());
        assertEquals(List.of(4), game.winners());
    }

    private void humans() {
        player(1).character(KARA_STARBUCK_THRACE);
        player(2).character(WILLIAM_ADAMA);
        player(3).character(LAURA_ROSLIN);
    }

    private void humansAndALeader() {
        setUpGame(4);
        humans();
        player(4).character(SHARON_ATHENA_AGATHON);
        player(1).loyaltyCards().addOnTop(NOT_CYLON_USE_CAUTION);      // population
        player(2).loyaltyCards().addOnTop(NOT_CYLON_SELF_DESTRUCTION); // morale
    }
}
