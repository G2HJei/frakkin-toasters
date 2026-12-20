package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.FinishCylonRevealEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonOnExecutionEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.player.FinishExecutionEvent;
import xyz.zlatanov.frakkintoasters.event.player.PlaceInSetupLocationEventProcessor;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.turn.StartTurnEvent;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.HAND;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.ASTEROID_FIELD;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.DESOLATE_MOON;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_REDUCE_MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON;
import static xyz.zlatanov.frakkintoasters.state.card.MutinyCard.PANIC;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.REPAIR;

/**
 * The executions on New Caprica (rules 7.1, 7.4, 14.4.7): of a Cylon player, whom only an effect that names him reaches,
 * of a hidden Cylon and an Infiltrating Leader, and where the new characters start. Galactica is away. Kara "Starbuck"
 * Thrace is player 1 and the current player, at "Resistance HQ"; William Adama, player 2, is a revealed Cylon at
 * "Occupation Authority" with a Skill, a Mutiny and a Super Crisis Card; Cavil is player 4, there too.
 */
class CylonExecutionTest extends NewCapricaHarness {

    private static final ExecuteEvent EXECUTE_THE_CYLON  = new ExecuteEvent(2, false, false, true);
    private static final ExecuteEvent EXECUTE_THE_LEADER = new ExecuteEvent(4, false, false, true);

    @BeforeEach
    void setUp() {
        newGame(4);
        seat(1, KARA_STARBUCK_THRACE, RESISTANCE_HQ);
        seat(2, WILLIAM_ADAMA, OCCUPATION_AUTHORITY);
        seat(3, LAURA_ROSLIN, RESISTANCE_HQ);
        seat(4, CAVIL, OCCUPATION_AUTHORITY);
        reveal(2, CYLON_REDUCE_MORALE);
        player(2).gainSkillCards(new SkillCard(1, REPAIR));
        player(2).mutinyCards().addOnTop(PANIC);
        ops.player(2).drawSuperCrisisCard();
        occupy();
    }

    // "Discard Cards", then "Move to the "Medical Center"": no morale, no new character, and his Super Crisis Cards stay
    // (FAQ).
    @Test
    void aRevealedCylonGoesToTheMedicalCenter() {
        val morale = galacticaBoard.morale();

        assertEquals(NONE, run(EXECUTE_THE_CYLON));

        assertAt(MEDICAL_CENTER, WILLIAM_ADAMA);
        assertNoSkillCards(2);
        assertTrue(player(2).mutinyCards().isEmpty());
        assertEquals(1, player(2).superCrisisCards().size());
        assertEquals(morale, galacticaBoard.morale());
        assertFalse(game.moraleLostToExecution());
        assertFalse(game.removedComponents().contains(WILLIAM_ADAMA));
        assertFalse(game.turn().endedEarly());
    }

    // "He discards his hand of Skill and Mutiny Cards and his miracle token(s)" (rule 7.1): a Leader who isn't Infiltrating
    // has one.
    @Test
    void aLeaderWhoIsNotInfiltratingLosesHisMiracleToken() {
        assertEquals(1, player(4).miracleTokens());

        assertEquals(NONE, run(EXECUTE_THE_LEADER));

        assertAt(MEDICAL_CENTER, CAVIL);
        assertEquals(0, player(4).miracleTokens());
    }

    // A Cylon player ignores every other execution (rule 6.1.2.1).
    @Test
    void anyOtherEffectDoesNotExecuteThem() {
        assertRefused(new ExecuteEvent(2));
        assertRefused(new ExecuteEvent(4));
    }

    // "that player's turn ends, regardless of whether his character was a human or Cylon" (rule 7.1).
    @Test
    void theTurnEndsWithHisExecution() {
        game.turn().currentPlayerNumber(2);

        run(EXECUTE_THE_CYLON);

        assertTrue(game.turn().endedEarly());
    }

    // After Galactica's return it is the "Resurrection Ship" again.
    @Test
    void theResurrectionShipWithGalacticaInPlace() {
        newGame(3);
        seat(2, WILLIAM_ADAMA, SHIPYARD);
        reveal(2, CYLON_REDUCE_MORALE);

        run(EXECUTE_THE_CYLON);

        assertAt(RESURRECTION_SHIP, WILLIAM_ADAMA);
    }

    // "For Love" may save a card of a Cylon's hand too (FAQ), and the execution that goes on still names him.
    @Test
    void forLoveIsAskedFirst() {
        ops.player(4).removeCharacter();
        player(4).character(SHARON_ATHENA_AGATHON);
        ops.player(4).infiltrateGalactica(RESISTANCE_HQ);

        val asked = all(new ForcedDiscardEvent(2, HAND, 0, false), new ExecuteEvent(2, false, true, true));
        assertEquals(asked, run(EXECUTE_THE_CYLON));
        run(new ExecuteEvent(2, false, true, true));

        assertAt(MEDICAL_CENTER, WILLIAM_ADAMA);
        assertEquals(1, player(2).skillCards().size()); // the discard is the event before it
    }

    @Test
    void aHiddenCylonRevealsAndGoesThere() {
        player(1).loyaltyCards().addOnTop(CYLON_REDUCE_MORALE);

        assertEquals(single(new RevealCylonOnExecutionEvent(1, CYLON_REDUCE_MORALE)), run(new ExecuteEvent(1)));
        reveal(1, CYLON_REDUCE_MORALE);
        run(new FinishCylonRevealEvent(1, false));

        assertAt(MEDICAL_CENTER, KARA_STARBUCK_THRACE);
        assertTrue(player(1).superCrisisCards().isEmpty());
    }

    @Test
    void anInfiltratingLeaderEndsHisInfiltrationThere() {
        ops.player(4).infiltrateGalactica(DETENTION);

        run(new ExecuteEvent(4));

        assertFalse(player(4).isInfiltrating());
        assertAt(MEDICAL_CENTER, CAVIL);
    }

    // "use the "Resistance HQ" location instead of the character's normal starting location" (rule 14.4.7)
    @ParameterizedTest
    @EnumSource(value = Character.class, names = {"LEE_APOLLO_ADAMA", "GAIUS_BALTAR", "TOM_ZAREK", "SAMUEL_T_ANDERS"})
    void aNewCharacterStartsAtResistanceHq(Character character) {
        player(3).loyaltyCards().addOnTop(NOT_CYLON);
        assertTrue(run(new ExecuteEvent(3)).toString().contains(new FinishExecutionEvent(3, LAURA_ROSLIN, true).toString()));

        play(new SelectCharacterEvent(3, character));

        assertAt(RESISTANCE_HQ, character);
    }

    // A "Stranded" Helo has no starting location, and arrives there at the start of his second turn.
    @Test
    void heloArrivesAtResistanceHq() {
        player(1).loyaltyCards().addOnTop(NOT_CYLON);
        run(new ExecuteEvent(1));

        play(new SelectCharacterEvent(1, KARL_HELO_AGATHON));
        assertEquals(List.of(), PlaceInSetupLocationEventProcessor.startLocations(game, KARL_HELO_AGATHON));
        assertEquals(Optional.empty(), game.locate(KARL_HELO_AGATHON));
        run(new StartTurnEvent());
        assertEquals(Optional.empty(), game.locate(KARL_HELO_AGATHON));
        run(new StartTurnEvent());

        assertAt(RESISTANCE_HQ, KARL_HELO_AGATHON);
    }

    // "If selected after the Sleeper Agent phase, she is immediately placed in the "Brig"", in "Detention" for a
    // character executed on New Caprica (rule A2.1.1.15), also once Galactica has returned and she starts at the "Armory".
    @Test
    void boomerGoesToDetention() {
        ops.sandbox().reachDestination(ASTEROID_FIELD);
        ops.sandbox().reachDestination(DESOLATE_MOON);
        run(new ExecuteEvent(1));
        play(new SelectCharacterEvent(1, SHARON_BOOMER_VALERII));

        val finished = run(new FinishExecutionEvent(1, KARA_STARBUCK_THRACE, true));

        assertTrue(finished.toString().contains(new SendToBrigEvent(1, DETENTION).toString()), finished.toString());
    }
}
