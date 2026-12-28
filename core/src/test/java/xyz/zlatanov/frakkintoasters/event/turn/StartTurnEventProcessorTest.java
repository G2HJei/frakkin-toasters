package xyz.zlatanov.frakkintoasters.event.turn;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.Player;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.board.Location.HANGAR_DECK;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.STRANDED;

class StartTurnEventProcessorTest extends EventTestHarness<StartTurnEvent> {

    // Rule 8.1
    private static final Followup STEPS = all(
            new ReceiveSkillsStepEvent(),
            new MovementStepEvent(),
            new ActionStepEvent(),
            new CrisisStepEvent(),
            new ActivateCylonShipsStepEvent(),
            new PrepareForJumpStepEvent(),
            new DiscardStepEvent(),
            new EndTurnEvent());

    @Test
    void theTurnCountsForTheGameAndTheCurrentPlayer() {
        player(1).character(LAURA_ROSLIN);
        player(2).character(WILLIAM_ADAMA);
        ops.startTurn();
        ops.changeCurrentPlayer(2);

        execute(new StartTurnEvent());

        assertEquals(2, game.turn().number());
        assertEquals(List.of(1, 1, 0), game.players().stream().map(Player::turns).toList());
        assertFollowup(STEPS);
    }

    // "Stranded - Your character is not placed on the game board at the start of the game. ... At the start of your 2nd
    // turn, place your character on the "Hangar Deck" location."
    @Test
    void strandedHeloStaysOffTheBoardInHisFirstTurn() {
        player(1).character(KARL_HELO_AGATHON);

        execute(new StartTurnEvent());

        assertTrue(game.locate(KARL_HELO_AGATHON).isEmpty());
        assertFollowup(STEPS);
    }

    @Test
    void strandedHeloReachesTheHangarDeckAtTheStartOfHisSecondTurn() {
        player(1).character(KARL_HELO_AGATHON);
        ops.startTurn();

        execute(new StartTurnEvent());

        assertTrue(game.turn().hasUsed(1, STRANDED));
        assertEquals(Optional.of(HANGAR_DECK), game.locate(KARL_HELO_AGATHON));
        assertFollowup(STEPS);
    }

    // The 2nd turn of the game is another player's.
    @Test
    void strandedHeloCountsOnlyHisOwnTurns() {
        player(1).character(KARL_HELO_AGATHON);
        player(2).character(WILLIAM_ADAMA);
        ops.startTurn();
        ops.changeCurrentPlayer(2);

        execute(new StartTurnEvent());

        assertEquals(2, game.turn().number());
        assertTrue(game.locate(KARL_HELO_AGATHON).isEmpty());
        assertFollowup(STEPS);
    }

    // Expert Pilot: starting her turn in a viper gives her 2 actions in her Action step.
    @Test
    void starbuckStartingHerTurnInAViperUsesExpertPilot() {
        player(1).character(KARA_STARBUCK_THRACE);
        ops.player(1).pilot(viperAt(xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2).id());

        execute(new StartTurnEvent());

        assertTrue(game.turn().hasUsed(1, xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.EXPERT_PILOT));
        assertFollowup(STEPS);
    }

    // "Stim Junkie" compares the end of Kat's Action step with this.
    @Test
    void katsStartLocationIsNoted() {
        player(1).character(LOUANNE_KAT_KATRAINE);
        moveTo(HANGAR_DECK, LOUANNE_KAT_KATRAINE);

        execute(new StartTurnEvent());

        assertEquals(Optional.of(HANGAR_DECK), game.turn().startLocation());
        assertFollowup(STEPS);
    }

    @Test
    void nobodyElsesStartLocationIsNoted() {
        player(1).character(LAURA_ROSLIN);
        moveTo(HANGAR_DECK, LAURA_ROSLIN);

        execute(new StartTurnEvent());

        assertEquals(Optional.empty(), game.turn().startLocation());
        assertFollowup(STEPS);
    }

    // "If Karl "Helo" Agathon is selected, he will count as "Stranded" during his player's next turn, even if it's not
    // the first turn of the game." (rule A2.1.1.10)
    @Test
    void aHeloWhoReplacesAnExecutedCharacterIsStrandedInHisNextTurn() {
        player(1).character(WILLIAM_ADAMA);
        ops.startTurn();
        ops.startTurn();
        ops.player(1).removeCharacter();
        player(1).character(KARL_HELO_AGATHON);

        execute(new StartTurnEvent());

        assertTrue(game.locate(KARL_HELO_AGATHON).isEmpty());
        assertFollowup(STEPS);
    }
}
