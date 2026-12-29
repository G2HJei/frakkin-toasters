package xyz.zlatanov.frakkintoasters.bot;

import lombok.val;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.EndSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.RevealCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.TiebreakCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.UseChiefOfStaffEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.FactProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.ScopeLog;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.Shown;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.projection.GameTallyTest.total;

/**
 * A bot's memory, folded as it went, against the game's report: both read the same journal, the report with
 * everything in sight once the game has ended.
 */
class BotMemoryTest {

    private static final int PLAYERS = 4;
    // the journal entries played before the memories are compared, well before the game ends
    private static final int MIDGAME = 1_000;

    private static BotPlay                 play;
    private static GameReport              report;
    private static final Map<Integer, Map<String, Object>> asItWent = new HashMap<>();
    private static final Map<Integer, Map<String, Object>> atOnce   = new HashMap<>();
    private static final Map<Integer, BotMemory>           midgame  = new HashMap<>();

    @BeforeAll
    static void playAGameToItsEnd() {
        play = new BotPlay(PLAYERS, 6, Bot.standard());
        assertTrue(play.playUntil(game -> game.engine.journal().entries().size() > MIDGAME, 50_000),
                () -> "the game ended at " + play.engine.journal().entries().size() + " entries");
        val entries = play.engine.journal().entries();
        for (int seat = 1; seat <= PLAYERS; seat++) {
            midgame.put(seat, play.follow(seat));
            asItWent.put(seat, summary(play.memories[seat]));
            val memory = new BotMemory(seat);
            memory.fold(LiveUpdateProjection.of(entries, 0, Viewer.player(seat)), entries.size());
            atOnce.put(seat, summary(memory));
        }
        play.playUntil(game -> false, 50_000);
        report = GameReport.of(play.engine.journal().entries()).orElseThrow();
        for (int seat = 1; seat <= PLAYERS; seat++) {
            play.follow(seat);
        }
    }

    @Test
    void eachSeatCountsTheCardsEachPlayerPutIntoTheSkillChecks() {
        for (int seat = 1; seat <= PLAYERS; seat++) {
            val counted = new HashMap<Integer, Integer>();
            for (val check : play.memories[seat].checks()) {
                check.cardsIn().forEach((player, cards) -> counted.merge(player, cards, Integer::sum));
            }
            for (val player : report.players()) {
                assertEquals(total(player.statistics().cardsIntoChecks()), counted.getOrDefault(player.number(), 0),
                        "seat " + seat + ", player " + player.number());
            }
        }
        assertTrue(report.players().stream().anyMatch(player -> !player.statistics().cardsIntoChecks().isEmpty()));
    }

    // The cards a seat puts in face down are hidden in its own log too: its hand shows them leaving.
    @Test
    void eachSeatKnowsWhichCardsItPutIntoTheChecks() {
        var own = 0;
        for (int seat = 1; seat <= PLAYERS; seat++) {
            for (val check : midgame.get(seat).checks()) {
                assertEquals(check.cardsIn(seat), check.ownCards().size(), "seat " + seat + ", " + check.type());
                own += check.ownCards().size();
            }
        }
        assertTrue(own > 0);
    }

    @Test
    void eachSeatRemembersWhoWentToTheBrigAndWhy() {
        val sent = sentToTheBrig();
        assertFalse(sent.isEmpty());
        for (int seat = 1; seat <= PLAYERS; seat++) {
            val brig = new HashMap<Integer, Integer>();
            for (val confinement : play.memories[seat].confinements()) {
                if (confinement.location() == Location.BRIG) {
                    brig.merge(confinement.player(), 1, Integer::sum);
                    assertFalse(confinement.causes().isEmpty(), "a cause for " + confinement);
                }
            }
            assertEquals(sent, brig, "seat " + seat);
        }
    }

    // how often each player went there, by the journal
    private static Map<Integer, Integer> sentToTheBrig() {
        val sent = new HashMap<Integer, Integer>();
        val playedBy = new HashMap<Character, Integer>();
        for (val fact : play.engine.journal().facts()) {
            if (fact instanceof PlayerFact.CharacterSelected(int player, var character)) {
                playedBy.put(character, player);
            } else if (fact instanceof PlayerFact.CharacterMoved(var character, var to) && to == Location.BRIG) {
                sent.merge(playedBy.get(character), 1, Integer::sum);
            }
        }
        return sent;
    }

    // Everyone sees who played an "Executive Order" and who destroyed a raider, whoever's cards and dice were in between.
    @Test
    void eachSeatRemembersWhatThePlayersDidForTheFleet() {
        val orders = new HashMap<Integer, Integer>();
        for (val fact : play.engine.journal().facts()) {
            if (fact instanceof GameFact.SkillCardPlayed(int player, var card) && card.type() == SkillCardType.EXECUTIVE_ORDER) {
                orders.merge(player, 1, Integer::sum);
            }
        }
        assertFalse(orders.isEmpty());
        for (int seat = 1; seat <= PLAYERS; seat++) {
            val memory = play.memories[seat];
            val remembered = new HashMap<Integer, Integer>();
            memory.deeds().stream().filter(deed -> deed.type() == BotMemory.DeedType.EXECUTIVE_ORDER)
                    .forEach(deed -> remembered.merge(deed.player(), 1, Integer::sum));
            assertEquals(orders, remembered, "seat " + seat);
            assertTrue(memory.deeds().stream().anyMatch(deed -> deed.type() == BotMemory.DeedType.CYLON_SHIP), "seat " + seat);
            assertEquals(List.copyOf(play.memories[1].deeds()), List.copyOf(memory.deeds()));
        }
    }

    // Everyone sees which deck a player draws from, and every crisis with a choice names its chooser.
    @Test
    void eachSeatRemembersTheDrawsAndTheSectionsChosen() {
        for (int seat = 1; seat <= PLAYERS; seat++) {
            val memory = play.memories[seat];
            for (int player = 1; player <= PLAYERS; player++) {
                val drawn = player;
                assertTrue(memory.draws().stream().anyMatch(draw -> draw.player() == drawn && draw.count() > 0),
                        "seat " + seat + " saw player " + player + " draw");
            }
            assertFalse(memory.sectionChoices().isEmpty(), "seat " + seat);
            assertEquals(play.memories[1].sectionChoices(), memory.sectionChoices());
        }
    }

    // "Scientific Research" makes Engineering count and the Chief of Staff Politics, but an "At Any Cost" that lost the
    // tiebreak to "Restore Order" went back to its hand; the cards discarded as the check ends still counted.
    @Test
    void aCheckCountsTheColorsTheCardsPlayedBeforeItMadeCount() {
        val scientificResearch = new SkillCard(3, SkillCardType.SCIENTIFIC_RESEARCH);
        val atAnyCost = new SkillCard(3, SkillCardType.AT_ANY_COST);
        val log = List.<LiveUpdateProjection.LogEntry>of(
                scope(1, NoOpEvent.class, new Shown(new SkillCheckFact.SkillCheckStarted(SkillCheckType.ADMIRALS_QUARTERS))),
                scope(2, RevealCardsBeforeSkillCheckEvent.class, new Shown(new SkillCheckFact.PlayedBeforeRevealed(), List.of(
                        new GameProjection.ShownCards(2, List.of(scientificResearch)),
                        new GameProjection.ShownCards(3, List.of(atAnyCost)),
                        new GameProjection.ShownCards(4, List.of(new SkillCard(3, SkillCardType.RESTORE_ORDER)))))),
                scope(3, TiebreakCardsBeforeSkillCheckEvent.class, new Shown(new SkillCheckFact.CardRemoved(atAnyCost, 3))),
                scope(4, UseChiefOfStaffEvent.class, new Shown(new SkillCheckFact.PoliticsCountPositive())),
                scope(5, EndSkillCheckEvent.class, new Shown(new SkillCheckFact.CardRemoved(scientificResearch, 2)),
                        new Shown(new SkillCheckFact.SkillCheckEnded())));
        val memory = new BotMemory(1);

        memory.fold(new LiveUpdateProjection(log), log.size());

        assertEquals(List.of(SkillCardColor.LEADERSHIP, SkillCardColor.TACTICS, SkillCardColor.ENGINEERING,
                SkillCardColor.POLITICS), memory.checks().getFirst().counted());
    }

    private static ScopeLog scope(int id, Class<? extends Event> event, FactProjection... facts) {
        return new ScopeLog(id, 0, 1, event, null, List.of(facts), false, Instant.EPOCH);
    }

    @Test
    void foldingTheWholeLogAtOnceRemembersWhatFoldingItAsItWentDid() {
        for (int seat = 1; seat <= PLAYERS; seat++) {
            assertEquals(atOnce.get(seat), asItWent.get(seat), "seat " + seat);
        }
    }

    private static Map<String, Object> summary(BotMemory memory) {
        val summary = new HashMap<String, Object>();
        summary.put("checks", memory.checks().stream()
                .map(check -> check.type() + " " + check.turn() + " " + check.cardsIn() + " " + check.destinyCards()
                        + " " + check.strength() + " " + check.result() + " " + check.ownCards() + " "
                        + check.matching() + " " + check.nonMatching())
                .toList());
        summary.put("confinements", List.copyOf(memory.confinements()));
        summary.put("seen", memory.seenLoyaltyCards().toString());
        summary.put("revealed", memory.revealedLoyaltyCards().toString());
        summary.put("cylons", memory.revealedCylons().toString());
        summary.put("looks", List.copyOf(memory.looks()));
        summary.put("looksAtMe", List.copyOf(memory.looksAtMe()));
        summary.put("sections", List.copyOf(memory.sectionChoices()));
        summary.put("draws", List.copyOf(memory.draws()));
        summary.put("deeds", List.copyOf(memory.deeds()));
        summary.put("rollCards", memory.rollCards().toString());
        return summary;
    }
}
