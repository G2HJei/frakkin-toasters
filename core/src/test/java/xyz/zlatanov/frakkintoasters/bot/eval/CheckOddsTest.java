package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds.Cards;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds.Check;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.LEADERSHIP;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.POLITICS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.TACTICS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CONSOLIDATE_POWER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.REPAIR;

class CheckOddsTest extends TestHarness {

    private static final List<SkillCardColor> COLORS = List.of(POLITICS, LEADERSHIP);
    // a check of three colors, to which the Destiny cards count nothing
    private static final List<SkillCardColor> THREE_COLORS = List.of(POLITICS, LEADERSHIP, TACTICS);

    // Three cards of about 2.2 each and two Destiny cards rarely reach 10.
    @Test
    void aDifficultyTenCheckWithThreeCardsInIsLikelyToFail() {
        val odds = CheckOdds.of(new Check(10, null, COLORS, null, List.of(), List.of(new Cards(3, 0.1)), null)).odds();

        assertTrue(odds.pass() > 0 && odds.pass() < 0.2, "pass " + odds.pass());
        assertEquals(1, odds.pass() + odds.partialPass() + odds.fail(), 1e-9);
        assertEquals(0, odds.partialPass());
    }

    @Test
    void theBotsOwnStrongCardsCarryIt() {
        val strong = new SkillCard(5, CONSOLIDATE_POWER);
        val odds = CheckOdds.of(new Check(10, null, THREE_COLORS, null, List.of(strong, strong),
                List.of(new Cards(3, 0.1)), null));

        assertTrue(odds.odds().pass() > 0.75, "pass " + odds.odds().pass());
        assertTrue(odds.odds(List.of(new SkillCard(3, REPAIR))).pass() < odds.odds().pass(), "a card of another color");
    }

    // "Inspirational Leader": a card of strength 1 counts for the check whatever its color, a stronger one doesn't.
    @Test
    void underInspirationalLeaderACardOfOneCounts() {
        val odds = CheckOdds.of(new Check(10, null, COLORS, null, List.of(), List.of(), null, true));

        assertEquals(1, odds.strength(new SkillCard(1, REPAIR)));
        assertEquals(-3, odds.strength(new SkillCard(3, REPAIR)));
    }

    @Test
    void cardsFromACylonGoAgainstTheCheck() {
        val human = CheckOdds.of(new Check(8, null, COLORS, null, List.of(), List.of(new Cards(3, 0)), null));
        val cylon = CheckOdds.of(new Check(8, null, COLORS, null, List.of(), List.of(new Cards(3, 1)), null));

        assertTrue(human.mean() > 0 && cylon.mean() < 0);
        assertTrue(cylon.odds().pass() < human.odds().pass());
    }

    @Test
    void aPartialPassTakesTheMiddle() {
        val odds = CheckOdds.of(new Check(12, 6, THREE_COLORS, null, List.of(), List.of(new Cards(4, 0.1)), null)).odds();

        assertTrue(odds.partialPass() > odds.pass());
        assertTrue(odds.partialPass() > 0.2);
    }

    @Test
    void theDividedCardsDecide() {
        val odds = CheckOdds.of(new Check(10, 7, COLORS, null, List.of(), List.of(new Cards(3, 0.1)), 8)).odds();

        assertEquals(new CheckOdds.Odds(0, 1, 0), odds);
    }

    @Test
    void theActiveCheckAsTheSeatSeesIt() {
        setUpGame(4);
        player(1).character(FELIX_GAETA);
        player(2).character(LAURA_ROSLIN);
        player(3).character(WILLIAM_ADAMA);
        player(4).character(LEE_APOLLO_ADAMA);
        moveTo(COMMAND, FELIX_GAETA);
        moveTo(PRESIDENTS_OFFICE, LAURA_ROSLIN);
        moveTo(ADMIRALS_QUARTERS, WILLIAM_ADAMA);
        moveTo(HANGAR_DECK, LEE_APOLLO_ADAMA);
        val type = Arrays.stream(SkillCheckType.values())
                .filter(candidate -> candidate.difficulty() == 10 && candidate.partialPass() == null)
                .findFirst()
                .orElseThrow();
        game.startSkillCheck(type).cards().addOnTop(new SkillCard(1, REPAIR), new SkillCard(2, REPAIR),
                new SkillCard(3, REPAIR), new SkillCard(1, REPAIR), new SkillCard(2, REPAIR));
        val projection = GameProjection.of(game, Optional.empty(), Viewer.player(1));

        val odds = CheckOdds.of(projection, new BotMemory(1), 1, BotPreset.STEADY.tuning(), player -> 0.1).orElseThrow();

        // two of the five are the Destiny cards, the others came from someone but the seat
        assertTrue(odds.odds().pass() < 0.5, "pass " + odds.odds().pass());
        assertTrue(odds.sd() > 0);
    }

    @Test
    void noCheckNoOdds() {
        setUpGame(3);
        player(1).character(FELIX_GAETA);
        player(2).character(LAURA_ROSLIN);
        player(3).character(WILLIAM_ADAMA);
        val projection = GameProjection.of(game, Optional.empty(), Viewer.player(1));

        assertTrue(CheckOdds.of(projection, new BotMemory(1), 1, BotPreset.STEADY.tuning(), player -> 0).isEmpty());
    }

    // The Destiny cards count nothing to a check of three colors, 6 against one of fewer and 6 for one of more.
    @Test
    void theDestinyCardsCountByTheCheckColors() {
        assertEquals(-6, CheckOdds.destiny(List.of(POLITICS)));
        assertEquals(-6, CheckOdds.destiny(COLORS));
        assertEquals(0, CheckOdds.destiny(THREE_COLORS));
        assertEquals(6, CheckOdds.destiny(List.of(POLITICS, LEADERSHIP, TACTICS, SkillCardColor.ENGINEERING)));
    }

    // What is in already: the seat's own cards, the others' at their expected strength and the Destiny cards' 6
    // against a check of two colors; the players still to play count only in the odds.
    @Test
    void theCommittedStrengthLeavesOutThePlayersStillToPlay() {
        val strong = new SkillCard(5, CONSOLIDATE_POWER);
        val human = CheckOdds.of(new Check(10, null, COLORS, null, List.of(strong), List.of(new Cards(2, 0)), null));
        val later = CheckOdds.of(new Check(10, null, COLORS, null, List.of(strong),
                List.of(new Cards(2, 0), new Cards(3, 0, true)), null));

        val card = (DeckStats.mean(POLITICS) + DeckStats.mean(LEADERSHIP)) / 2;
        assertEquals(5 + 2 * card - 6, human.committed(), 1e-9);
        assertEquals(human.committed(), later.committed(), 1e-9);
        assertTrue(later.mean() > human.mean());
        assertTrue(human.chance(14, List.of(strong)) > human.chance(14, List.of()));
    }

    // "Investigative Committee": the cards put in face up count as they are, and the seat's own still add to them.
    @Test
    void theCardsPutInFaceUpCountAsTheyAre() {
        setUpGame(4);
        player(1).character(FELIX_GAETA);
        player(2).character(LAURA_ROSLIN);
        player(3).character(WILLIAM_ADAMA);
        player(4).character(LEE_APOLLO_ADAMA);
        game.turn().currentPlayerNumber(1);
        val check = game.startSkillCheck(SkillCheckType.WATER_SABOTAGED);
        val destiny = List.of(new SkillCard(1, REPAIR), new SkillCard(1, REPAIR));
        val shown = List.of(new SkillCard(5, CONSOLIDATE_POWER), new SkillCard(4, CONSOLIDATE_POWER));
        check.cards().addOnTop(destiny.toArray(SkillCard[]::new));
        check.cards().addOnTop(shown.toArray(SkillCard[]::new));
        check.show(2, shown);
        val projection = GameProjection.of(game, Optional.empty(), Viewer.player(1));

        val odds = CheckOdds.of(projection, new BotMemory(1), 1, BotPreset.STEADY.tuning(), player -> 0).orElseThrow();

        assertEquals(9, odds.committed(), 1e-9);
        assertTrue(odds.odds(List.of(new SkillCard(5, CONSOLIDATE_POWER))).pass() > odds.odds().pass());
    }

    @Test
    void theNormalDistributionIsRight() {
        assertEquals(0.5, CheckOdds.phi(0), 1e-6);
        assertEquals(0.8413, CheckOdds.phi(1), 1e-3);
        assertEquals(0.0228, CheckOdds.phi(-2), 1e-3);
    }
}
