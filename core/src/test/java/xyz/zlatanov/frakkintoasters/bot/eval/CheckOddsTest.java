package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds.Cards;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds.Check;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.ShownCards;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.ScopeLog;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.Shown;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.LEADERSHIP;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.POLITICS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.TACTICS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class CheckOddsTest extends TestHarness {

    private static final List<SkillCardColor> COLORS = List.of(POLITICS, LEADERSHIP);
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
    void afterGutsAndInitiativeNoDestinyCardsCount() {
        val open = withPlayedBefore(new SkillCard(1, JURY_RIGGED));
        val without = withPlayedBefore(new SkillCard(1, GUTS_AND_INITIATIVE));

        assertTrue(open.sd() > open.withoutDestiny().sd());
        assertEquals(without.withoutDestiny().sd(), without.sd(), 1e-9);
    }

    // The odds as player 1 sees them once player 2's card before the check is revealed.
    private CheckOdds withPlayedBefore(SkillCard card) {
        setUpGame(3);
        player(1).character(FELIX_GAETA);
        player(2).character(LAURA_ROSLIN);
        player(3).character(WILLIAM_ADAMA);
        val type = SkillCheckType.WATER_SABOTAGED;
        game.startSkillCheck(type);
        val memory = new BotMemory(1);
        memory.fold(new LiveUpdateProjection(List.of(
                new ScopeLog(1, 0, 1, NoOpEvent.class, null, List.of(new Shown(new SkillCheckFact.SkillCheckStarted(type)),
                        new Shown(new SkillCheckFact.PlayedBeforeRevealed(), List.of(new ShownCards(2, List.of(card))))),
                        false, Instant.EPOCH))), 1);
        return CheckOdds.of(GameProjection.of(game, Optional.empty(), Viewer.player(1)), memory, 1,
                BotPreset.STEADY.tuning(), player -> 0).orElseThrow();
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

    // Two cards of each color: with none in the check but them, what is in is the deck's average.
    @Test
    void theDestinyCardsCountAsTheirDeckHoldsThem() {
        val five = Arrays.stream(SkillCardColor.values()).filter(color -> color != SkillCardColor.TREACHERY).toList();
        for (val colors : List.of(List.of(POLITICS), COLORS, THREE_COLORS, five)) {
            val average = Arrays.stream(SkillCardColor.values())
                    .mapToDouble(color -> (colors.contains(color) ? 1 : -1) * DeckStats.mean(color)).average().orElseThrow();
            val odds = CheckOdds.of(new Check(10, null, colors, null, List.of(), List.of(), null));

            assertEquals(2 * average, odds.committed(), 1e-9);
        }
    }

    // What is in already: the seat's own cards, the others' at their expected strength and the Destiny cards at their
    // deck's; the players still to play count only in the odds.
    @Test
    void theCommittedStrengthLeavesOutThePlayersStillToPlay() {
        val strong = new SkillCard(5, CONSOLIDATE_POWER);
        val human = CheckOdds.of(new Check(10, null, COLORS, null, List.of(strong), List.of(new Cards(2, 0)), null));
        val later = CheckOdds.of(new Check(10, null, COLORS, null, List.of(strong),
                List.of(new Cards(2, 0), new Cards(3, 0, true)), null));

        val card = (DeckStats.mean(POLITICS) + DeckStats.mean(LEADERSHIP)) / 2;
        assertEquals(5 + 2 * card + 2 * CheckOdds.destinyCardMean(COLORS), human.committed(), 1e-9);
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

        assertEquals(9 + 2 * CheckOdds.destinyCardMean(THREE_COLORS), odds.committed(), 1e-9);
        assertTrue(odds.odds(List.of(new SkillCard(5, CONSOLIDATE_POWER))).pass() > odds.odds().pass());
    }

    @Test
    void theNormalDistributionIsRight() {
        assertEquals(0.5, CheckOdds.phi(0), 1e-6);
        assertEquals(0.8413, CheckOdds.phi(1), 1e-3);
        assertEquals(0.0228, CheckOdds.phi(-2), 1e-3);
    }
}
