package xyz.zlatanov.frakkintoasters.event.endgame;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;
import static xyz.zlatanov.frakkintoasters.state.Team.HUMANS;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.MotiveCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

// "If the humans may have won, all unrevealed Personal Goal Loyalty Cards have to be examined." (rule 16.2)
class EndGameEventProcessorTest extends EventTestHarness<EndGameEvent> {

    @BeforeEach
    void players() {
        player(1).character(KARA_STARBUCK_THRACE);
        player(2).character(WILLIAM_ADAMA);
        player(3).character(LAURA_ROSLIN);
        player(1).loyaltyCards().addOnTop(NOT_CYLON);
        player(2).loyaltyCards().addOnTop(NOT_CYLON);
        player(3).loyaltyCards().addOnTop(NOT_CYLON);
    }

    @Test
    void theHumansWinWhenNoResourceIsDepleted() {
        execute(new EndGameEvent());

        assertEquals(Optional.of(HUMANS), game.outcome());
        assertEquals(List.of(1, 2, 3), game.winners());
    }

    // "Each unrevealed Personal Goal Loyalty Card belonging to a human player at the end of the game reduces the resource
    // listed on the card."
    @Test
    void anUnrevealedPersonalGoalReducesItsResource() {
        player(1).loyaltyCards().addOnTop(NOT_CYLON_SELFISH); // fuel
        val fuel = galacticaBoard.fuel();

        execute(new EndGameEvent());

        assertEquals(fuel - 1, galacticaBoard.fuel());
        assertEquals(Optional.of(HUMANS), game.outcome());
    }

    // "If, however, any resource has been reduced to 0, then the victory goes to the Cylons."
    @Test
    void aResourceReducedToZeroGivesTheCylonsTheVictory() {
        player(1).loyaltyCards().addOnTop(NOT_CYLON_SELFISH);
        player(2).loyaltyCards().addOnTop(NOT_CYLON_SACRIFICE); // both fuel
        galacticaBoard.decreaseFuel(galacticaBoard.fuel() - 2);

        execute(new EndGameEvent());

        assertEquals(0, galacticaBoard.fuel());
        assertEquals(Optional.of(CYLONS), game.outcome());
    }

    // Only the unrevealed Personal Goals count: one revealed during the game reduces nothing (rule 16.2).
    @Test
    void aRevealedPersonalGoalReducesNothing() {
        player(1).loyaltyCards().addOnTop(NOT_CYLON_SELFISH).reveal(NOT_CYLON_SELFISH);
        val fuel = galacticaBoard.fuel();

        execute(new EndGameEvent());

        assertEquals(fuel, galacticaBoard.fuel());
    }

    // "If a revealed Cylon player has an unrevealed Personal Goal Card at the end of the game, do not reduce the resource."
    @Test
    void aRevealedCylonDoesNotReduceAnything() {
        player(1).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG, NOT_CYLON_SELFISH).reveal(CYLON_SEND_TO_BRIG);
        val fuel = galacticaBoard.fuel();

        execute(new EndGameEvent());

        assertEquals(fuel, galacticaBoard.fuel());
    }

    // The Cylon handicap: a Cylon card nobody was dealt, and the humans only just win.
    @Test
    void theHandicapGivesTheCylonsAWinWithAResourceAtOne() {
        handicap(CYLON_SEND_TO_BRIG, NOT_CYLON);
        galacticaBoard.decreaseFood(galacticaBoard.food() - 1);

        execute(new EndGameEvent());

        assertEquals(Optional.of(CYLONS), game.outcome());
        assertEquals(1, galacticaBoard.food()); // the resources stay as they are
    }

    // The Personal Goals take their resources before the handicap looks at them.
    @Test
    void theHandicapCountsWhatThePersonalGoalsTook() {
        handicap(CYLON_SEND_TO_BRIG);
        player(1).loyaltyCards().addOnTop(NOT_CYLON_SELFISH); // fuel
        galacticaBoard.decreaseFuel(galacticaBoard.fuel() - 2);

        execute(new EndGameEvent());

        assertEquals(Optional.of(CYLONS), game.outcome());
    }

    @Test
    void theHandicapGivesTheCylonsAWinWithFiveDamagedLocations() {
        handicap(CYLON_SEND_TO_BRIG);
        List.of(FTL_CONTROL, WEAPONS_CONTROL, COMMAND, ADMIRALS_QUARTERS, HANGAR_DECK).forEach(galacticaBoard::damage);

        execute(new EndGameEvent());

        assertEquals(Optional.of(CYLONS), game.outcome());
    }

    @Test
    void theHandicapGivesTheCylonsAWinWithACenturionOneSpaceFromTheEnd() {
        handicap(CYLON_SEND_TO_BRIG);
        galacticaBoard.boardGalactica(centurion()).advanceBoardingParty().advanceBoardingParty().advanceBoardingParty();

        execute(new EndGameEvent());

        assertEquals(Optional.of(CYLONS), game.outcome());
    }

    @Test
    void theHandicapLeavesAClearWinToTheHumans() {
        handicap(CYLON_SEND_TO_BRIG);
        galacticaBoard.decreaseFood(galacticaBoard.food() - 2);
        List.of(FTL_CONTROL, WEAPONS_CONTROL, COMMAND, ADMIRALS_QUARTERS).forEach(galacticaBoard::damage);
        galacticaBoard.boardGalactica(centurion()).advanceBoardingParty().advanceBoardingParty();

        execute(new EndGameEvent());

        assertEquals(Optional.of(HUMANS), game.outcome());
    }

    // With every Cylon card dealt the Cylons are as many as they should be.
    @Test
    void theHandicapNeedsACylonCardLeftInTheLoyaltyDeck() {
        handicap(NOT_CYLON);
        galacticaBoard.decreaseFood(galacticaBoard.food() - 1);

        execute(new EndGameEvent());

        assertEquals(Optional.of(HUMANS), game.outcome());
    }

    @Test
    void withoutTheHandicapTheHumansOnlyJustWin() {
        loyaltyDeck.addOnTop(CYLON_SEND_TO_BRIG);
        galacticaBoard.decreaseFood(galacticaBoard.food() - 1);

        execute(new EndGameEvent());

        assertEquals(Optional.of(HUMANS), game.outcome());
    }

    // The Cylons win, so a Cylon Leader's Cylon Motive Cards are what counts.
    @Test
    void theHandicapHasACylonLeaderWinWithTheCylons() {
        setUpGame(Game.builder(4).options(GameOptions.builder().cylonHandicap(true).build()).build());
        players();
        loyaltyDeck.addOnTop(CYLON_SEND_TO_BRIG);
        player(4).character(SHARON_ATHENA_AGATHON);
        player(4).motiveCards().addOnTop(HARVEST_THEIR_RESOURCES, SUBJECTS_TO_STUDY, A_FALSE_SENSE_OF_SECURITY,
                IMPROVE_EFFICIENCY);
        galacticaBoard.decreaseFuel(galacticaBoard.fuel() - 1);

        execute(new EndGameEvent());

        assertEquals(Optional.of(CYLONS), game.outcome());
        assertEquals(1, galacticaBoard.fuel());
    }

    private void handicap(LoyaltyCard... left) {
        setUpGame(Game.builder().options(GameOptions.builder().cylonHandicap(true).build()).build());
        players();
        loyaltyDeck.addOnTop(left);
    }

    // An unrevealed Cylon is a human until he reveals, and wins with the Cylons.
    @Test
    void theHumansWinAndTheHiddenCylonLoses() {
        player(3).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG);

        execute(new EndGameEvent());

        assertEquals(Optional.of(HUMANS), game.outcome());
        assertEquals(List.of(1, 2), game.winners());
    }

    // "A Cylon Leader wins along with the winning team if at the end of the game he has no more than one Motive Card that
    // he has not revealed and has revealed at least two Motive Cards with an allegiance of the winning team." (rule 16.3.2)
    @Test
    void aCylonLeaderWinsWithTheHumansByHisMotiveCards() {
        setUpGame(4);
        player(1).character(KARA_STARBUCK_THRACE);
        player(2).character(WILLIAM_ADAMA);
        player(3).character(LAURA_ROSLIN);
        player(4).character(SHARON_ATHENA_AGATHON);
        player(4).motiveCards().addOnTop(IMPROVE_EFFICIENCY, PRESSURE_THEIR_LEADERS, KEEP_THEM_DOCILE, SUBJECTS_TO_STUDY);
        galacticaBoard.decreaseMorale(galacticaBoard.morale() - 5); // "morale is 5 or less"
        galacticaBoard.decreaseFood(galacticaBoard.food() - 4);     // "food is 4 or less"

        execute(new EndGameEvent());

        assertEquals(Optional.of(HUMANS), game.outcome());
        // three cards could be revealed, two of them human; only "Improve Efficiency" stays hidden
        assertEquals(3, game.player(4).motiveCards().revealedCards().size());
        assertTrue(game.winners().contains(4));
    }

    // "An Infiltrating Cylon Leader still wins or loses as determined by his Motive cards" (rule 6.2.3.6): he plays as a
    // human, the humans win, and his cards are the Cylons'.
    @Test
    void anInfiltratingCylonLeaderWithCylonMotiveCardsLosesWithTheHumans() {
        infiltratingLeaderWithCylonMotiveCards();

        execute(new EndGameEvent());

        assertEquals(Optional.of(HUMANS), game.outcome());
        assertEquals(List.of(1, 2, 3), game.winners());
    }

    @Test
    void anInfiltratingCylonLeaderWithCylonMotiveCardsWinsWithTheCylons() {
        infiltratingLeaderWithCylonMotiveCards();
        galacticaBoard.decreaseFuel(galacticaBoard.fuel());

        execute(new EndGameEvent());

        assertEquals(Optional.of(CYLONS), game.outcome());
        assertEquals(List.of(4), game.winners());
    }

    private void infiltratingLeaderWithCylonMotiveCards() {
        setUpGame(4);
        players();
        player(4).character(SHARON_ATHENA_AGATHON).infiltrateGalactica();
        player(4).motiveCards().addOnTop(HARVEST_THEIR_RESOURCES, SUBJECTS_TO_STUDY, A_FALSE_SENSE_OF_SECURITY,
                IMPROVE_EFFICIENCY);
    }

    @Test
    void aCylonLeaderWithoutEnoughMotiveCardsLoses() {
        setUpGame(4);
        player(1).character(KARA_STARBUCK_THRACE);
        player(2).character(WILLIAM_ADAMA);
        player(3).character(LAURA_ROSLIN);
        player(4).character(SHARON_ATHENA_AGATHON);
        player(4).motiveCards().addOnTop(IMPROVE_EFFICIENCY, MAKE_AN_ALLY, END_THE_CHASE, SAVOR_THEIR_DEMISE);

        execute(new EndGameEvent());

        assertEquals(Optional.of(HUMANS), game.outcome());
        assertFalse(game.winners().contains(4));
    }
}
