package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.event.character.CharacterAbilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.loyalty.DealLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextCagEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextPresidentEvent;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.CYLON_DETECTOR;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.MUTINEER;
import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

class FinishExecutionEventProcessorTest extends EventTestHarness<FinishExecutionEvent> {

    // Laura Roslin was executed, and her player chose Saul Tigh.
    @BeforeEach
    void setUpAnExecution() {
        player(2).character(LAURA_ROSLIN);
        moveTo(PRESIDENTS_OFFICE, LAURA_ROSLIN);
        president(LAURA_ROSLIN);
        ops.player(2).removeCharacter();
        player(2).character(SAUL_TIGH);
        moveTo(COMMAND, SAUL_TIGH);
    }

    // "The player adds one card from the "You Are Not a Cylon" deck to the Loyalty deck, shuffles the Loyalty deck
    // thoroughly, and draws one new Loyalty Card"
    @Test
    void shouldDealANewLoyaltyCard() {
        loyaltyNotCylonDeck.addOnTop(NOT_CYLON);

        execute(new FinishExecutionEvent(2, LAURA_ROSLIN));

        assertTrue(loyaltyDeck.wasShuffled());
        assertFollowup(all(new DealLoyaltyCardsEvent(2, 1, false), new DetermineNextPresidentEvent()));
    }

    // The Mutineer card stays with the player, and his new character receives it, so he draws a Mutiny Card first
    // (rules 5.2.1 and 7.1).
    @Test
    void aNewMutineerDrawsAMutinyCard() {
        player(2).loyaltyCards().addOnTop(MUTINEER);

        execute(new FinishExecutionEvent(2, LAURA_ROSLIN));

        assertFollowup(all(new DrawMutinyCardEvent(2), new DealLoyaltyCardsEvent(2, 1, false),
                new DetermineNextPresidentEvent()));
    }

    // Once every "You Are Not a Cylon" card is in the game, none is added, and he still draws.
    @Test
    void shouldStillDealWhenNoYouAreNotACylonCardIsLeft() {
        execute(new FinishExecutionEvent(2, LAURA_ROSLIN));

        assertFalse(loyaltyDeck.wasShuffled());
        assertFollowup(all(new DealLoyaltyCardsEvent(2, 1, false), new DetermineNextPresidentEvent()));
    }

    // "If the Admiral, President or CAG is executed, the title will change hands after the new character is selected."
    @Test
    void shouldPassEveryTitleTheExecutedCharacterHeld() {
        admiral(LAURA_ROSLIN);
        loyaltyNotCylonDeck.addOnTop(NOT_CYLON);

        execute(new FinishExecutionEvent(2, LAURA_ROSLIN));

        assertFollowup(all(new DealLoyaltyCardsEvent(2, 1, false), new DetermineNextPresidentEvent(),
                new DetermineNextAdmiralEvent()));
    }

    // With every other human in the "Brig" one of them holds the Admiral and the CAG title, and they go to the first
    // character outside it, as when one leaves it (rules 4.4.2.3 and 4.4.3.2).
    @Test
    void shouldTakeTheTitlesHeldInTheBrig() {
        player(1).character(WILLIAM_ADAMA);
        moveTo(BRIG, WILLIAM_ADAMA);
        president(WILLIAM_ADAMA);
        admiral(WILLIAM_ADAMA);
        cag(WILLIAM_ADAMA);

        execute(new FinishExecutionEvent(2, LAURA_ROSLIN));

        assertFollowup(all(new DealLoyaltyCardsEvent(2, 1, false), new DetermineNextAdmiralEvent(),
                new DetermineNextCagEvent()));
    }

    // A new Sharon "Boomer" Valerii goes to the "Brig" herself, so the titles stay where they are.
    @Test
    void shouldLeaveTheTitlesInTheBrigWhenTheNewCharacterGoesThereToo() {
        player(1).character(WILLIAM_ADAMA);
        moveTo(BRIG, WILLIAM_ADAMA);
        president(WILLIAM_ADAMA);
        admiral(WILLIAM_ADAMA);
        cag(WILLIAM_ADAMA);
        ops.player(2).removeCharacter();
        player(2).character(SHARON_BOOMER_VALERII);
        moveTo(ARMORY, SHARON_BOOMER_VALERII);
        game.reachDestination(DestinationCard.DEEP_SPACE);
        game.reachDestination(DestinationCard.DEEP_SPACE);

        execute(new FinishExecutionEvent(2, LAURA_ROSLIN));

        assertFollowup(all(new DealLoyaltyCardsEvent(2, 2, false), new SendToBrigEvent(2)));
    }

    @Test
    void shouldNotFinishBeforeANewCharacterIsChosen() {
        setUpGame();
        player(2).character(LAURA_ROSLIN);
        ops.player(2).removeCharacter();

        assertInvalid(new FinishExecutionEvent(2, LAURA_ROSLIN));
    }

    // "If Gaius Baltar is selected as a new character before the Sleeper Agent phase, immediately add one "You Are Not a
    // Cylon" card to the Loyalty deck, shuffle it, and deal one Loyalty Card to his player" (rule A2.1.1.6), besides the
    // card of every new character.
    @Test
    void aNewGaiusBaltarAddsASecondCardAndDrawsTwo() {
        replaceLauraRoslinWith(GAIUS_BALTAR);

        execute(new FinishExecutionEvent(2, LAURA_ROSLIN));

        assertEquals(2, loyaltyDeck.size());
        assertTrue(player(2).hasAbility(CYLON_DETECTOR));
        assertFollowup(all(new DealLoyaltyCardsEvent(2, 2, false), new DetermineNextPresidentEvent()));
    }

    // "If Gaius Baltar is selected as a new character after the Sleeper Agent phase, he may not use his "Cylon Detector"
    // ability" (rule A2.1.1.6). The miracle token stays.
    @Test
    void aGaiusBaltarChosenAfterTheSleeperAgentPhaseLosesTheCylonDetector() {
        replaceLauraRoslinWith(GAIUS_BALTAR);
        game.reachDestination(DestinationCard.DEEP_SPACE);
        game.reachDestination(DestinationCard.DEEP_SPACE);

        execute(new FinishExecutionEvent(2, LAURA_ROSLIN));

        assertEquals(1, loyaltyDeck.size());
        assertFalse(CharacterAbilities.canUseMiracle(game, player(2), CYLON_DETECTOR));
        assertTrue(player(2).hasMiracleToken());
        assertFollowup(all(new DealLoyaltyCardsEvent(2, 1, false), new DetermineNextPresidentEvent()));
    }

    // "If Sharon "Boomer" Valerii is selected as a new character before the Sleeper Agent phase, shuffle one "You are Not
    // a Cylon" Loyalty Card into the Loyalty deck." (rule A2.1.1.15)
    @Test
    void aNewBoomerAddsASecondCardAndDrawsOne() {
        replaceLauraRoslinWith(SHARON_BOOMER_VALERII);

        execute(new FinishExecutionEvent(2, LAURA_ROSLIN));

        assertEquals(2, loyaltyDeck.size());
        assertFollowup(all(new DealLoyaltyCardsEvent(2, 1, false), new DetermineNextPresidentEvent()));
    }

    private void replaceLauraRoslinWith(Character character) {
        ops.player(2).removeCharacter();
        player(2).character(character);
        moveTo(ARMORY, character);
        loyaltyNotCylonDeck.addOnTop(NOT_CYLON, NOT_CYLON);
    }
}
