package xyz.zlatanov.frakkintoasters.bot;

import lombok.val;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.LineText;
import xyz.zlatanov.frakkintoasters.bot.talk.Said;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.PresidentTitleActionEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.EndSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.RevealCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.TiebreakCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.UseChiefOfStaffEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.RedTapeEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.FactProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.ScopeLog;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.Shown;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckPile;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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

    // "All Hands on Deck" moves the cards of strength 0 to the matching pile, one by one; "Red Tape" throws the strong
    // ones out, which everyone had seen by then.
    @Test
    void theCardsOfACheckStayWhereEveryoneSawThem() {
        val zero = new SkillCard(0, SkillCardType.INSTALL_UPGRADES);
        val strong = new SkillCard(5, SkillCardType.REPAIR);
        val helping = new SkillCard(5, SkillCardType.INVESTIGATIVE_COMMITTEE);
        val log = List.<LiveUpdateProjection.LogEntry>of(
                scope(1, NoOpEvent.class, new Shown(new SkillCheckFact.SkillCheckStarted(SkillCheckType.WATER_SABOTAGED))),
                scope(2, NoOpEvent.class, new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.MATCHING, List.of(helping), false)),
                        new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.NON_MATCHING, List.of(strong, zero, zero), false))),
                scope(3, NoOpEvent.class, new Shown(new SkillCheckFact.AbilityResolved(SkillCardType.ALL_HANDS_ON_DECK)),
                        new Shown(new SkillCheckFact.CardRemoved(zero, null)),
                        new Shown(new SkillCheckFact.CardsPlaced(SkillCheckPile.MATCHING, List.of(zero), false))),
                scope(4, RedTapeEvent.class, new Shown(new SkillCheckFact.CardRemoved(helping, null)),
                        new Shown(new SkillCheckFact.CardRemoved(strong, null))));
        val memory = new BotMemory(1);

        memory.fold(new LiveUpdateProjection(log), log.size());

        assertEquals(List.of(helping, zero), memory.check().matching());
        assertEquals(List.of(strong, zero), memory.check().nonMatching());
    }

    // Every seat hears each line where it was said, by the entries of its own log that came before it.
    @Test
    void foldingTheLinesAtOnceHearsThemWhereTheyWereSaid() {
        val talk = new BotPlay(PLAYERS, 12, Bot.standard());
        val lines = List.of(new Line.Solo(null), new Line.Pledge(1, 0, 1), new Line.Denial(), new Line.RollRequest(),
                new Line.Save(Line.Save.Reason.CANT_PASS), new Line.Offer(SkillCardType.JURY_RIGGED),
                new Line.Playing(new Line.Pledge(0, 1, 0)));
        val said = new HashMap<Integer, List<Said>>();
        val heard = new HashMap<Integer, Integer>();
        var pauses = 0;
        while (talk.engine.journal().entries().size() < 2 * MIDGAME) {
            val entries = talk.engine.journal().entries();
            val speaker = pauses % PLAYERS + 1;
            for (int seat = 1; seat <= PLAYERS; seat++) {
                val before = LiveUpdateProjection.of(entries, Viewer.player(seat)).entries().size();
                val line = said(before, speaker, pauses % 3 == 0, lines.get(pauses % lines.size()));
                said.computeIfAbsent(seat, ignored -> new ArrayList<>()).add(pauses % 11 == 0 ? handedOver(before, speaker) : line);
                // a seat that isn't asked looks at the log later, and at the lines with it
                if (seat == talk.asked() || pauses % 5 == 0) {
                    val memory = talk.memories[seat];
                    assertTrue(memory.fold(LiveUpdateProjection.of(entries, memory.sequence(), Viewer.player(seat)), entries.size(),
                            said.get(seat).subList(heard.getOrDefault(seat, 0), said.get(seat).size())));
                    heard.put(seat, said.get(seat).size());
                }
            }
            talk.apply(talk.asked(), talk.answer(talk.asked()));
            pauses++;
        }
        assertTrue(talk.engine.pendingInput().isPresent(), "the game ended, and its log shows the hidden entries now");
        for (int seat = 1; seat <= PLAYERS; seat++) {
            val entries = talk.engine.journal().entries();
            val asItWent = talk.memories[seat];
            asItWent.fold(LiveUpdateProjection.of(entries, asItWent.sequence(), Viewer.player(seat)), entries.size(),
                    said.get(seat).subList(heard.get(seat), said.get(seat).size()));
            val atOnce = new BotMemory(seat);
            atOnce.fold(LiveUpdateProjection.of(entries, 0, Viewer.player(seat)), entries.size(), said.get(seat));
            assertEquals(asItWent.lines(), atOnce.lines(), "seat " + seat);
            assertEquals(asItWent.checks().stream().map(BotMemory.CheckMemory::lines).toList(),
                    atOnce.checks().stream().map(BotMemory.CheckMemory::lines).toList(), "seat " + seat);
            assertEquals(asItWent.linesOfPeople(), atOnce.linesOfPeople(), "seat " + seat);
            assertFalse(atOnce.lines().isEmpty());
            assertTrue(atOnce.checks().stream().anyMatch(check -> !check.lines().isEmpty()));
        }
    }

    private static final Line SOLO = new Line.Solo(null);

    private static Said said(int place, int seat, boolean person, Line line) {
        return new Said(place, seat, person, LineText.write(line));
    }

    private static Said handedOver(int place, int seat) {
        return new Said(place, seat, false, null);
    }

    private static ScopeLog fact(Fact fact) {
        return scope(1, NoOpEvent.class, new Shown(fact));
    }

    private static BotMemory hearing(List<LiveUpdateProjection.LogEntry> log, Said... said) {
        val memory = new BotMemory(1);
        memory.fold(new LiveUpdateProjection(log), log.size(), List.of(said));
        return memory;
    }

    private static List<LiveUpdateProjection.LogEntry> crisis(Fact... after) {
        val log = new ArrayList<LiveUpdateProjection.LogEntry>(List.of(
                fact(new PlayerFact.CharacterSelected(2, Character.SAUL_TIGH)),
                fact(new PlayerFact.CharacterSelected(3, Character.KARA_STARBUCK_THRACE)),
                fact(new GameFact.TurnStarted(4)),
                fact(new GameFact.CrisisCardPlayed(CrisisCard.WATER_SABOTAGED))));
        Stream.of(after).map(BotMemoryTest::fact).forEach(log::add);
        return log;
    }

    // The chooser of the crisis's section hears that somebody passes its check alone.
    @Test
    void aLineAboutACheckCountsFromTheDrawOfItsCrisisCardOn() {
        val started = new SkillCheckFact.SkillCheckStarted(SkillCheckType.WATER_SABOTAGED);
        val memory = hearing(crisis(started), said(3, 2, false, new Line.Pledge(1, 0, 0)), said(4, 2, false, SOLO),
                said(5, 3, true, new Line.Offer(SkillCardType.JURY_RIGGED)));
        assertEquals(List.of(new BotMemory.Heard(2, false, SOLO, 4, 0),
                new BotMemory.Heard(3, true, new Line.Offer(SkillCardType.JURY_RIGGED), 4, 0)), memory.check().lines(),
                "the pledge came before the card");
        assertEquals(1, memory.linesOfPeople());
        val other = hearing(crisis(new GameFact.CrisisCardPlayed(CrisisCard.PRISONER_REVOLT), started),
                said(4, 2, false, SOLO));
        assertEquals(List.of(), other.check().lines(), "it was about the card before");
    }

    // The new player of a seat isn't held to what the one before him promised, nor is anybody who relied on it.
    @Test
    void aPromiseBindsOnlyWhoMadeIt() {
        val started = new SkillCheckFact.SkillCheckStarted(SkillCheckType.WATER_SABOTAGED);
        val order = new Line.OrderRequest(null);
        val memory = hearing(crisis(started), said(4, 2, false, SOLO), said(5, 3, false, new Line.Pledge(0, 1, 0)),
                said(5, 2, false, order), said(5, 3, false, order), handedOver(5, 2));
        assertEquals(List.of(new BotMemory.Heard(3, false, new Line.Pledge(0, 1, 0), 4, 0)), memory.check().lines());
        assertTrue(memory.check().toldToKeepOut(3));
        assertNull(memory.request(2));
        assertEquals(order, memory.request(3));
        val nothingSaid = hearing(crisis(started), said(5, 3, false, new Line.Pledge(0, 1, 0)), handedOver(5, 2));
        assertFalse(nothingSaid.check().toldToKeepOut(3));
    }

    // Player 1's turn 4: whoever asks before his action asks him, and whoever asks after it the next player.
    @Test
    void aPersonsAskForAnOrderStandsUntilSomebodyWhoCouldGiveItTakesHisAction() {
        val order = new Line.OrderRequest(null);
        val action = scope(1, PresidentTitleActionEvent.class);
        val asks = said(4, 2, true, order);
        val asksLate = said(5, 2, true, order);
        assertEquals(order, hearing(turns(action), asks).request(2));
        assertNull(hearing(turns(action, turn(5, 3)), asks).request(2), "player 1 decided against it");
        assertEquals(order, hearing(turns(action, turn(5, 3)), asksLate).request(2));
        assertEquals(1, hearing(turns(action, turn(5, 3)), asksLate).questions().size(), "the next one answers it");
        assertEquals(order, hearing(turns(fact(new PlayerFact.LoyaltyCardRevealed(1, LoyaltyCard.CYLON_REDUCE_MORALE)), action, turn(5, 3)), asks).request(2),
                "a revealed Cylon has none to give");

        assertNull(hearing(turns(action, turn(5, 3)), said(5, 2, false, order)).request(2), "a bot asks again");
        assertNull(hearing(turns(action, turn(5, 3)), asksLate, handedOver(5, 2)).request(2));
    }

    // Nobody gives himself an order: what he asks for in his own turn is the next player's to give.
    @Test
    void whoAsksForAnOrderInHisOwnTurnAsksTheNextPlayer() {
        val order = new Line.OrderRequest(null);
        val log = turns(turn(5, 2), scope(1, NoOpEvent.class), turn(6, 3));
        assertEquals(order, hearing(log, said(6, 2, true, order)).request(2));
    }

    private static ScopeLog turn(int turn, int player) {
        return scope(1, NoOpEvent.class, new Shown(new GameFact.TurnStarted(turn)),
                new Shown(new PlayerFact.OwnTurnStarted(player)));
    }

    private static List<LiveUpdateProjection.LogEntry> turns(ScopeLog... after) {
        val log = new ArrayList<LiveUpdateProjection.LogEntry>(List.of(
                fact(new PlayerFact.CharacterSelected(1, Character.LAURA_ROSLIN)),
                fact(new PlayerFact.CharacterSelected(2, Character.SAUL_TIGH)),
                fact(new PlayerFact.CharacterSelected(3, Character.KARA_STARBUCK_THRACE)),
                turn(4, 1)));
        log.addAll(List.of(after));
        return log;
    }

    // Player 3 says it while player 2 has his turn: he may still change his mind, and is free to once the cards are better
    // saved.
    @Test
    void theCardsAPlayerNamesAsHePutsThemInReplaceNoPromise() {
        val started = new SkillCheckFact.SkillCheckStarted(SkillCheckType.WATER_SABOTAGED);
        val log = crisis(started);
        log.add(played(2));
        log.add(played(3));
        val high = new Line.Pledge(1, 0, 0);
        val low = new Line.Pledge(0, 0, 1);
        val memory = hearing(log, said(5, 2, false, high), said(5, 3, false, new Line.Playing(high)),
                said(5, 2, false, new Line.Playing(low)));

        val check = memory.checks().getLast();
        assertEquals(high, check.pledge(2));
        assertEquals(low, check.playing(2));
        assertEquals(low, check.cards(2, speaker -> true));
        assertNull(check.playing(3));
        assertEquals(high, check.pledge(3));
        assertTrue(memory.cardsNamed());

        val saved = hearing(log, said(5, 3, false, new Line.Playing(high)), said(5, 2, false, new Line.Playing(low)),
                said(5, 3, false, new Line.Save(Line.Save.Reason.CANT_PASS))).checks().getLast();
        assertNull(saved.cards(3, speaker -> true));
        assertNull(saved.playing(2), "he may have kept them then");
    }

    // Player 2's cards are in as player 3 says it for the second time, player 3's as player 2 does.
    @Test
    void whoseCardsAreInIsHeldToHisWordWhateverIsSaidAfterwards() {
        val log = crisis(new SkillCheckFact.SkillCheckStarted(SkillCheckType.WATER_SABOTAGED));
        log.add(played(2));
        log.add(played(3));
        val high = new Line.Pledge(1, 0, 0);
        val save = new Line.Save(Line.Save.Reason.CANT_PASS);

        val inTime = hearing(log, said(5, 2, false, high), said(5, 3, false, save)).checks().getLast();
        assertNull(inTime.pledge(2, speaker -> true));
        assertTrue(inTime.toldToKeepOut(2));

        val late = hearing(log, said(5, 2, false, high), said(5, 3, false, high), said(6, 3, false, save),
                said(7, 2, false, save)).checks().getLast();
        assertEquals(high, late.pledge(2, speaker -> true));
        assertFalse(late.toldToKeepOut(2));
        assertFalse(late.toldToKeepOut(3));

        val named = hearing(log, said(5, 2, false, new Line.Playing(high)), said(6, 3, false, save)).checks().getLast();
        assertEquals(high, named.playing(2));

        val solo = hearing(log, said(5, 3, false, SOLO), said(6, 3, false, SOLO), said(7, 2, false, SOLO)).checks().getLast();
        assertTrue(solo.toldToKeepOut(2), "he had said it before too");
        assertFalse(solo.toldToKeepOut(3));
    }

    // "Water Sabotaged" (13: Politics, Leadership, Tactics) with the cards face up: player 2 puts 20 against it, and all
    // that player 3 promised changes nothing.
    @Test
    void nobodyIsHeldToAPromiseOnceEveryoneSeesTheCheckLost() {
        val pledge = new Line.Pledge(1, 1, 0);
        val against = new SkillCard(5, SkillCardType.REPAIR);
        val helping = new SkillCard(5, SkillCardType.EXECUTIVE_ORDER);

        assertNull(promised(pledge, SkillCardType.INVESTIGATIVE_COMMITTEE, against, against, against, against));
        assertEquals(pledge, promised(pledge, SkillCardType.INVESTIGATIVE_COMMITTEE, helping));
        // nobody saw what went in
        assertEquals(pledge, promised(pledge, SkillCardType.SUPPORT_THE_PEOPLE, against, against, against, against));
    }

    // what player 3 is held to after player 2's cards, and all the same once his own turn is over
    private static Line.Pledge promised(Line.Pledge pledge, SkillCardType before, SkillCard... cards) {
        val log = crisis(new SkillCheckFact.SkillCheckStarted(SkillCheckType.WATER_SABOTAGED));
        log.add(scope(1, NoOpEvent.class, new Shown(new SkillCheckFact.PlayedBeforeRevealed(),
                List.of(new GameProjection.ShownCards(3, List.of(new SkillCard(3, before)))))));
        log.add(played(2, cards));
        val now = hearing(log, said(5, 3, false, pledge)).check().pledge(3);
        log.add(played(3));
        assertEquals(now, hearing(log, said(5, 3, false, pledge)).check().pledge(3));
        return now;
    }

    private static ScopeLog played(int player, SkillCard... cards) {
        return new ScopeLog(1, 0, player, PlayCardsIntoSkillCheckEvent.class, null, cards.length == 0 ? List.of()
                : List.of(new Shown(new SkillCheckFact.CardsShown(player, List.of(cards)))), false, Instant.EPOCH);
    }

    // A last name means whom it meant when it was said, however the players changed their characters since.
    @Test
    void aMessageIsReadWithTheCharactersOfItsMoment() {
        val log = List.<LiveUpdateProjection.LogEntry>of(
                fact(new PlayerFact.CharacterSelected(2, Character.SAUL_TIGH)),
                fact(new PlayerFact.CharacterSelected(3, Character.WILLIAM_ADAMA)),
                fact(new PlayerFact.CharacterRemoved(2, Character.SAUL_TIGH)),
                fact(new PlayerFact.CharacterSelected(2, Character.LEE_APOLLO_ADAMA)));
        val memory = hearing(log, new Said(2, 2, true, "Adama is a Cylon! I can solo pass this."),
                new Said(4, 2, true, "Adama is human"));
        assertEquals(List.of(new Line.Claim(Character.WILLIAM_ADAMA, true)), memory.lines().stream().map(BotMemory.Heard::line).toList());
        assertEquals(2, memory.linesOfPeople(), "the second message names one of two");
    }

    @Test
    void nobodyListensToARevealedCylonOrAnEliminatedPlayer() {
        val started = new SkillCheckFact.SkillCheckStarted(SkillCheckType.WATER_SABOTAGED);
        val revealed = new PlayerFact.LoyaltyCardRevealed(2, LoyaltyCard.CYLON_REDUCE_MORALE);
        val eliminated = new PlayerFact.CharacterRemoved(3, Character.KARA_STARBUCK_THRACE);
        val memory = hearing(crisis(started, revealed, eliminated), said(5, 2, false, SOLO), said(5, 3, true, SOLO),
                said(7, 2, false, SOLO), said(7, 3, true, SOLO), said(7, 3, true, new Line.Denial()));
        assertEquals(List.of(new BotMemory.Heard(2, false, SOLO, 4, 0), new BotMemory.Heard(3, true, SOLO, 4, 0)),
                memory.check().lines(), "what they said before still counts");
        assertEquals(List.of(), memory.lines());
        assertEquals(1, memory.linesOfPeople());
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
