package xyz.zlatanov.frakkintoasters.event.turn;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.*;
import static xyz.zlatanov.frakkintoasters.state.GameStep.RECEIVE_SKILLS;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.INDUSTRIOUS;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.FAMILY_COMMITMENTS;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.GRIEVING;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.STARTS_ON_THE_BENCH;

class ReceiveSkillsStepEventProcessorTest extends EventTestHarness<ReceiveSkillsStepEvent> {

    @Test
    void aHumanDrawsTheWholeSkillSet() {
        current(KARA_STARBUCK_THRACE, HANGAR_DECK);

        execute(new ReceiveSkillsStepEvent());

        assertEquals(RECEIVE_SKILLS, game.turn().step());
        assertDraws(DRAW_EXACTLY_5);
    }

    // "2 Politics, 1 Leadership, 1 Engineering"
    @Test
    void theCountComesFromTheSkillSet() {
        current(GAIUS_BALTAR, RESEARCH_LAB);

        execute(new ReceiveSkillsStepEvent());

        assertDraws(DRAW_EXACTLY_4);
    }

    // "Characters in "Sickbay", "Medical center" or on the "Resurrection Ship" draw only one card." (rule 8.2.2)
    @Test
    void aCharacterInSickbayDrawsOneCard() {
        current(KARA_STARBUCK_THRACE, SICKBAY);

        execute(new ReceiveSkillsStepEvent());

        assertDraws(DRAW_EXACTLY_1);
    }

    @Test
    void aRevealedCylonOnTheResurrectionShipDrawsOneCard() {
        current(KARA_STARBUCK_THRACE, RESURRECTION_SHIP);
        revealCylon();

        execute(new ReceiveSkillsStepEvent());

        assertDraws(DRAW_EXACTLY_1);
    }

    // "Revealed Cylon players only draw two Skill Cards on their turns." (rule 8.2.2.3)
    @Test
    void aRevealedCylonDrawsTwoCards() {
        current(KARA_STARBUCK_THRACE, CAPRICA);
        revealCylon();

        execute(new ReceiveSkillsStepEvent());

        assertDraws(DRAW_EXACTLY_2);
    }

    @Test
    void aCylonLeaderDrawsTheSkillSet() {
        current(CAVIL, CYLON_FLEET);

        execute(new ReceiveSkillsStepEvent());

        assertDraws(DRAW_EXACTLY_2);
    }

    // "An Infiltrating Cylon Leader may draw one extra Skill Card (from within his Skill set)" (rule 8.2.2.4)
    @Test
    void anInfiltratingCylonLeaderDrawsOneMore() {
        current(SHARON_ATHENA_AGATHON, HANGAR_DECK);
        player(1).infiltrateGalactica();

        execute(new ReceiveSkillsStepEvent());

        assertDraws(DRAW_EXACTLY_3);
    }

    @Test
    void strandedHeloDrawsToo() {
        player(1).character(KARL_HELO_AGATHON);

        execute(new ReceiveSkillsStepEvent());

        assertDraws(DRAW_EXACTLY_5);
    }

    // Aaron Doral's "Industrious": Infiltrating, 2 extra instead of 1
    @Test
    void anInfiltratingDoralDrawsTwoMore() {
        current(AARON_DORAL, HANGAR_DECK);
        player(1).infiltrateGalactica();

        execute(new ReceiveSkillsStepEvent());

        assertTrue(game.turn().hasUsed(1, INDUSTRIOUS));
        assertDraws(DRAW_EXACTLY_4);
    }

    @Test
    void doralInSickbayDrawsOne() {
        current(AARON_DORAL, SICKBAY);
        player(1).infiltrateGalactica();

        execute(new ReceiveSkillsStepEvent());

        assertFalse(game.turn().hasUsed(1, INDUSTRIOUS));
        assertDraws(DRAW_EXACTLY_1);
    }

    // Karl "Helo" Agathon (alt.)'s "Family Commitments"
    @Test
    void heloAwayFromGalacticaDrawsOneFewer() {
        current(KARL_HELO_AGATHON_ALT, PRESS_ROOM);

        execute(new ReceiveSkillsStepEvent());

        assertTrue(game.turn().hasUsed(1, FAMILY_COMMITMENTS));
        assertDraws(DRAW_EXACTLY_4);
    }

    @Test
    void heloOnGalacticaDrawsHisSkillSet() {
        current(KARL_HELO_AGATHON_ALT, ADMIRALS_QUARTERS);

        execute(new ReceiveSkillsStepEvent());

        assertFalse(game.turn().hasUsed(1, FAMILY_COMMITMENTS));
        assertDraws(DRAW_EXACTLY_5);
    }

    // A revealed Cylon's abilities are ignored (rule 6.1.2.2): he draws the revealed Cylon's 2.
    @Test
    void aRevealedHeloIgnoresFamilyCommitments() {
        current(KARL_HELO_AGATHON_ALT, CAPRICA);
        revealCylon();

        execute(new ReceiveSkillsStepEvent());

        assertDraws(DRAW_EXACTLY_2);
    }

    // Sharon "Athena" Agathon's "Grieving"
    @Test
    void athenaInAHazardousLocationDrawsNothing() {
        current(SHARON_ATHENA_AGATHON, BRIG);
        player(1).infiltrateGalactica();

        execute(new ReceiveSkillsStepEvent());

        assertEquals(RECEIVE_SKILLS, game.turn().step());
        assertFollowup(NONE);
    }

    @Test
    void athenaOnTheResurrectionShipDrawsNothing() {
        current(SHARON_ATHENA_AGATHON, RESURRECTION_SHIP);

        execute(new ReceiveSkillsStepEvent());

        assertTrue(game.turn().hasUsed(1, GRIEVING));
        assertFollowup(NONE);
    }

    // Samuel T. Anders' "Starts on the Bench": not on his first turn, and from the second on as usual
    @Test
    void andersSkipsTheStepOfHisFirstTurn() {
        current(SAMUEL_T_ANDERS, ARMORY);
        player(1).countTurn();

        execute(new ReceiveSkillsStepEvent());

        assertTrue(game.turn().hasUsed(1, STARTS_ON_THE_BENCH));
        assertEquals(RECEIVE_SKILLS, game.turn().step());
        assertFollowup(NONE);
    }

    @Test
    void andersDrawsFromHisSecondTurn() {
        current(SAMUEL_T_ANDERS, ARMORY);
        player(1).countTurn();
        player(1).countTurn();

        execute(new ReceiveSkillsStepEvent());

        assertDraws(DRAW_EXACTLY_5);
    }

    private void current(Character character, Location location) {
        player(1).character(character);
        moveTo(location, character);
    }

    private void assertDraws(EventConstraint count) {
        assertFollowup(new PlayerDecisionEvent<>(1, DrawSkillCardsEvent.class, count));
    }

    // "If Samuel T. Anders is selected as a new character, his player skips the Receive Skills step of his next turn."
    // (rule A2.1.1.14)
    @Test
    void andersWhoReplacesAnExecutedCharacterSkipsTheStepOfHisNextTurn() {
        current(KARA_STARBUCK_THRACE, HANGAR_DECK);
        player(1).countTurn();
        player(1).countTurn();
        ops.player(1).removeCharacter();
        current(SAMUEL_T_ANDERS, ARMORY);
        player(1).countTurn();

        execute(new ReceiveSkillsStepEvent());

        assertFollowup(NONE);
    }
}
