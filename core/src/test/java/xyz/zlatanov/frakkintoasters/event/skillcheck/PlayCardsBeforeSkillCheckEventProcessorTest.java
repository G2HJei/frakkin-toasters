package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEventProcessor.canPlay;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.ADMIRALS_QUARTERS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.AIRLOCK;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.REACTOR_CRITICAL;

class PlayCardsBeforeSkillCheckEventProcessorTest extends EventTestHarness<PlayCardsBeforeSkillCheckEvent> {

    SkillCard restoreOrder = new SkillCard(0, RESTORE_ORDER);
    SkillCard recklessCard = new SkillCard(0, JURY_RIGGED);

    @BeforeEach
    void setUpCharacter() {
        player(1).character(WILLIAM_ADAMA);
    }

    @Test
    void shouldTrackCardsPlayedBeforeSkillCheck() {
        game.startSkillCheck(ADMIRALS_QUARTERS);
        player(1).gainSkillCards(restoreOrder);

        execute(new PlayCardsBeforeSkillCheckEvent(1, restoreOrder));

        assertEquals(List.of(restoreOrder), game.activeSkillCheck().playedBeforeSkillCheck(1));
    }

    @Test
    void shouldNotAllowInvalidCards() {
        player(1).gainSkillCards(new SkillCard(0, DOGFIGHT));
        assertInvalid(new PlayCardsBeforeSkillCheckEvent(1, new SkillCard(0, DOGFIGHT)));
    }

    @Test
    void shouldNotAllowDuplicates() {
        game.startSkillCheck(ADMIRALS_QUARTERS);
        player(1).gainSkillCards(restoreOrder, restoreOrder);
        assertInvalid(new PlayCardsBeforeSkillCheckEvent(1, restoreOrder, restoreOrder));
    }

    @Test
    void shouldNotAllowRecklessAndRestoreOrder() {
        game.startSkillCheck(ADMIRALS_QUARTERS);
        player(1).gainSkillCards(restoreOrder, recklessCard);
        assertInvalid(new PlayCardsBeforeSkillCheckEvent(1, restoreOrder, recklessCard));
    }

    @Test
    void shouldNotPlayAsARevealedCylon() {
        game.startSkillCheck(ADMIRALS_QUARTERS);
        revealCylon();
        player(1).gainSkillCards(restoreOrder);

        assertInvalid(new PlayCardsBeforeSkillCheckEvent(1, restoreOrder));
    }

    // After "Support the People"'s draws: "more interrupts can be played (but no more reckless interrupts, of course)"
    // (BoardGameGeek FAQ)
    @Test
    void shouldNotPlayAgainstARevealedCard() {
        game.startSkillCheck(ADMIRALS_QUARTERS);
        ops.player(1).receiveSkillCard(recklessCard);
        ops.player(1).receiveSkillCard(new SkillCard(3, INVESTIGATIVE_COMMITTEE));
        ops.skillCheck().playBeforeSkillCheck(1, List.of(recklessCard, new SkillCard(3, INVESTIGATIVE_COMMITTEE)));
        assertTrue(canPlay(game, INVESTIGATIVE_COMMITTEE)); // the current player breaks the tie

        ops.skillCheck().revealPlayedBefore();

        assertFalse(canPlay(game, INVESTIGATIVE_COMMITTEE));
        assertFalse(canPlay(game, GUTS_AND_INITIATIVE));
        assertTrue(canPlay(game, SCIENTIFIC_RESEARCH));
        ops.player(1).receiveSkillCard(restoreOrder);
        assertInvalid(new PlayCardsBeforeSkillCheckEvent(1, restoreOrder));
    }

    // "Scientific Research" counts Engineering positive: nothing in a check that names it
    @Test
    void shouldPlayScientificResearchOnlyWhereTheCheckDoesNotNameEngineering() {
        val research = new SkillCard(3, SCIENTIFIC_RESEARCH);
        player(1).gainSkillCards(research);

        game.startSkillCheck(REACTOR_CRITICAL);
        assertInvalid(new PlayCardsBeforeSkillCheckEvent(1, research));

        game.startSkillCheck(ADMIRALS_QUARTERS);
        assertTrue(canPlay(game, SCIENTIFIC_RESEARCH));
    }

    // "At Any Cost" counts Treachery positive, which the "Airlock" names
    @Test
    void shouldPlayAtAnyCostOnlyWhereTheCheckDoesNotNameTreachery() {
        val atAnyCost = new SkillCard(3, AT_ANY_COST);
        player(1).gainSkillCards(atAnyCost);

        game.startSkillCheck(AIRLOCK);
        assertInvalid(new PlayCardsBeforeSkillCheckEvent(1, atAnyCost));

        game.startSkillCheck(ADMIRALS_QUARTERS);
        assertTrue(canPlay(game, AT_ANY_COST));
    }

    @Test
    void shouldPlayCardsInHand() {
        game.startSkillCheck(ADMIRALS_QUARTERS);
        assertInvalid(new PlayCardsBeforeSkillCheckEvent(1, restoreOrder));
    }
}
