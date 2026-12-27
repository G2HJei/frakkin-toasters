package xyz.zlatanov.frakkintoasters.projection;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.action.character.PrimacyEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.fuzz.AnswerFinder;
import xyz.zlatanov.frakkintoasters.projection.GameReport.MomentKind;
import xyz.zlatanov.frakkintoasters.projection.GameReport.PlayerReport;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.RollKind;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.projection.GameTallyTest.total;

class GameReportTest {

    private static final int INPUT_CAP   = 20_000;
    private static final int SEEDS_TRIED = 60;

    @Test
    void aGameThatGoesOnHasNoReport() {
        val engine = GameEngine.start(4, 7L);

        assertTrue(GameReport.of(engine.journal().entries()).isEmpty());
    }

    @Test
    void aFinishedGameIsToldWhole() {
        for (val seed : List.of(3L, 11L, 42L)) {
            val engine = played(4, seed);
            val game = engine.view();
            val report = GameReport.of(engine.journal().entries()).orElseThrow();

            assertEquals(game.outcome().orElseThrow(), report.winner(), "seed " + seed);
            assertEquals(game.winners(), report.winners());
            assertEquals(game.turn().number(), report.turns());
            assertEquals(game.distanceTraveled(), report.distance());
            assertEquals(4, report.players().size());
            for (val player : report.players()) {
                val view = game.player(player.number());
                assertEquals(view.character(), player.character());
                assertEquals(isCylon(view), player.cylon());
                assertEquals(view.loyaltyCards().size() + view.loyaltyCards().revealedCards().size(),
                        player.loyaltyCards().size());
                assertEquals(player.revealedOnTurn() != null, story(report, MomentKind.CYLON_REVEALED).stream()
                        .anyMatch(moment -> moment.playerNumber() == player.number()));
            }
            // every Crisis Card drawn on someone's turn
            assertEquals(report.statistics().crisisCards(), sum(report, PlayerStatistics::crisisCards));
            assertTrue(report.statistics().crisisCardsWithoutJumpIcon() <= report.statistics().crisisCards());
            assertTrue(report.statistics().jumpIconsGiven() <= report.statistics().engineRoomActivations());
            assertTrue(report.statistics().jumpIconsGiven() <= report.statistics().crisisCardsWithoutJumpIcon());
            assertEquals(report.statistics().jumps(), story(report, MomentKind.JUMPED).size());
            // once, as the distance first reaches the objective's
            assertEquals(game.distanceTraveled() >= game.objective().sleeperAgentDistance() ? 1 : 0,
                    story(report, MomentKind.SLEEPER_AGENT_PHASE).size(), "seed " + seed);
            val ending = report.story().getLast();
            assertEquals(MomentKind.GAME_ENDED, ending.kind());
            assertEquals(report.winner(), ending.winner());
            // the resources at each turn's start, then at the end, as the game stands
            val resources = report.resources();
            assertEquals(1, resources.getFirst().turn());
            assertFalse(resources.getFirst().end());
            val last = resources.getLast();
            assertTrue(last.end());
            assertEquals(game.boards().galactica().morale(), last.morale());
            assertEquals(game.boards().galactica().population(), last.population());
            assertTrue(sum(report, statistics -> total(statistics.skillCardsDrawn())) > 0);
            // who holds each title at the end is whoever took it last, and the setup hands them out
            assertEquals(game.president(), holder(report, Title.PRESIDENT));
            assertEquals(game.admiral(), holder(report, Title.ADMIRAL));
            assertEquals(game.cag(), holder(report, Title.CAG));
            assertEquals(0, report.titles().getFirst().turn());
        }
    }

    // The counts that come from the scopes or from how the facts follow each other, against the journal.
    @Test
    void theCountsAgreeWithTheJournal() {
        var executions = 0;
        var abilities = 0;
        var discards = 0;
        var turnsInSickbay = 0;
        for (long seed = 1; seed <= 12; seed++) {
            val engine = play(4, seed);
            val report = GameReport.of(engine.journal().entries());
            if (report.isEmpty()) {
                continue;
            }
            val facts = engine.journal().facts();
            val orders = facts.stream().filter(fact -> fact instanceof GameFact.SkillCardPlayed(int ignored, var card)
                    && card.type() == SkillCardType.EXECUTIVE_ORDER).count();
            assertEquals(orders, sum(report.get(), PlayerStatistics::executiveOrders), "seed " + seed);

            // an execution that asked for "For Love" opens a second scope
            val executed = scopesOpened(engine).stream().filter(ExecuteEvent.class::isInstance).map(ExecuteEvent.class::cast)
                    .filter(execution -> !execution.handDiscarded()).count();
            assertEquals(executed, story(report.get(), MomentKind.EXECUTED).size(), "seed " + seed);
            executions += (int) executed;

            // a "Blind Jump" is told by its jump
            val miracles = facts.stream().filter(fact -> fact instanceof PlayerFact.AbilityUsed(int ignored, var ability)
                    && ability.isMiracle()).count();
            val told = story(report.get(), MomentKind.MIRACLE_USED).size()
                    + story(report.get(), MomentKind.JUMPED).stream().filter(jump -> jump.ability() != null).count();
            assertEquals(miracles, told, "seed " + seed);
            abilities += (int) miracles;

            // a Skill Card leaves the game's hands into a check, for its text, as a discard, or to another player or deck
            for (val player : report.get().players()) {
                val lost = facts.stream().filter(PlayerFact.CardsLost.class::isInstance).map(PlayerFact.CardsLost.class::cast)
                        .filter(fact -> fact.playerNumber() == player.number() && fact.pile() == PlayerPile.SKILL)
                        .mapToInt(fact -> fact.cards().size()).sum();
                val statistics = player.statistics();
                assertTrue(statistics.skillCardsDiscarded() + total(statistics.cardsIntoChecks()) + total(statistics.skillCardsPlayed()) <= lost);
                discards += statistics.skillCardsDiscarded();
                assertTrue(statistics.turnsStartedInSickbay() == 0 || statistics.sentToSickbay() > 0);
                turnsInSickbay += statistics.turnsStartedInSickbay();
            }
        }
        assertTrue(executions > 0 && abilities > 0 && discards > 0 && turnsInSickbay > 0);
    }

    // The fights and the dice, against the journal's facts.
    @Test
    void theShipsTheDiceAndTheBrigAgreeWithTheJournal() {
        var raiders = 0;
        var basestars = 0;
        var turnsInBrig = 0;
        var raiderHits = 0;
        for (long seed = 1; seed <= SEEDS_TRIED; seed++) {
            val engine = play(4, seed);
            val ended = GameReport.of(engine.journal().entries());
            if (ended.isEmpty()) {
                continue;
            }
            val report = ended.get();
            val facts = engine.journal().facts();

            val faces = facts.stream().filter(GameFact.DieRolled.class::isInstance).map(GameFact.DieRolled.class::cast)
                    .mapToInt(GameFact.DieRolled::value).summaryStatistics();
            val dice = report.statistics().dice();
            assertEquals(faces.getCount(), dice.rolls());
            assertEquals(faces.getSum(), dice.faces());
            assertTrue(dice.raiderHits() <= dice.raiderAttacks() && dice.viperHits() <= dice.viperAttacks());
            raiderHits += dice.raiderHits();
            val raiderRolls = facts.stream().filter(fact -> fact instanceof GameFact.DieRollStarted(var rollFor, var ignored)
                    && rollFor.kind() == RollKind.RAIDER_ATTACK).count();
            assertEquals(raiderRolls, dice.raiderAttacks(), "seed " + seed);

            // every basestar that goes is told once, by the nuke that took it or on its own, but for the ones "Primacy"
            // takes back
            val takenBack = scopesOpened(engine).stream()
                    .filter(event -> event instanceof PrimacyEvent primacy && primacy.removedBasestarId() != null).count();
            val gone = shipsGoneFromSpace(engine, Basestar.class) - takenBack;
            val told = story(report, MomentKind.BASESTAR_DESTROYED).size() + story(report, MomentKind.NUKE_LAUNCHED).stream()
                    .mapToInt(nuke -> nuke.destroyed().getOrDefault(ShipType.BASESTAR, 0)).sum();
            assertEquals(gone, told, "seed " + seed);
            assertTrue(sum(report, statistics -> statistics.cylonShipsDestroyed().getOrDefault(ShipType.BASESTAR, 0)) <= gone);
            assertTrue(sum(report, statistics -> statistics.cylonShipsDestroyed().getOrDefault(ShipType.RAIDER, 0)) <= shipsGoneFromSpace(engine, Raider.class));
            basestars += told;
            raiders += sum(report, statistics -> statistics.cylonShipsDestroyed().getOrDefault(ShipType.RAIDER, 0));

            val inBrig = turnsStartedInTheBrig(engine);
            for (val player : report.players()) {
                assertEquals(inBrig.getOrDefault(player.number(), 0), player.statistics().turnsStartedInBrig(), "seed " + seed);
            }
            turnsInBrig += sum(report, PlayerStatistics::turnsStartedInBrig);
        }
        assertTrue(raiders > 0 && basestars > 0 && turnsInBrig > 0 && raiderHits > 0,
                List.of(raiders, basestars, turnsInBrig, raiderHits).toString());
    }

    private static int shipsGoneFromSpace(GameEngine engine, Class<? extends Ship> type) {
        val game = engine.view();
        val ids = Stream.of(game.cylonShips().ships(), game.boards().galactica().shipsInSpace().keySet(),
                        game.boards().cylonFleet().shipsInSpace().keySet())
                .flatMap(Collection::stream).filter(type::isInstance).map(Ship::id).toList();
        return (int) engine.journal().facts().stream().filter(fact -> fact instanceof ShipFact.ShipMoved(int id, var from, var to, var ignored)
                && ids.contains(id) && from == ShipZone.GALACTICA_SPACE && to == ShipZone.CYLON_SUPPLY).count();
    }

    private static Map<Integer, Integer> turnsStartedInTheBrig(GameEngine engine) {
        val turns = new HashMap<Integer, Integer>();
        val characters = new HashMap<Integer, Character>();
        val locations = new HashMap<Character, Location>();
        for (val fact : engine.journal().facts()) {
            switch (fact) {
                case PlayerFact.CharacterSelected(int player, var character) -> characters.put(player, character);
                case PlayerFact.CharacterMoved(var character, var to) -> locations.put(character, to);
                case PlayerFact.OwnTurnStarted(int player) when locations.get(characters.get(player)) == Location.BRIG ->
                        turns.merge(player, 1, Integer::sum);
                default -> {
                }
            }
        }
        return turns;
    }

    @Test
    void cardsPlayedIntoChecksCountForWhoPlayedThem() {
        val engine = played(5, 23L);
        val report = GameReport.of(engine.journal().entries()).orElseThrow();
        val checks = report.statistics().skillChecks().values().stream().mapToInt(Integer::intValue).sum();

        if (checks > 0) {
            assertTrue(report.players().stream().map(PlayerReport::statistics).anyMatch(statistics -> total(statistics.cardsIntoChecks()) > 0));
        }
        for (val player : report.players()) {
            assertTrue(total(player.statistics().cardsIntoChecks()) <= total(player.statistics().skillCardsDrawn()));
        }
    }

    @Test
    void anUnrevealedCylonAndAnInfiltratingCylonLeaderAreCylons() {
        // "You Are a Cylon" still hidden at the end
        assertAFinishedGamesPlayerIsACylon(player -> player.isHuman()
                && player.loyaltyCards().cards().stream().anyMatch(LoyaltyCard::isCylon));
        // a Cylon Leader who infiltrates, whom the rules count as a human
        assertAFinishedGamesPlayerIsACylon(player -> player.isHuman()
                && player.character().type() == CharacterType.CYLON_LEADER);
    }

    // in the first random game that ends with such a player
    private static void assertAFinishedGamesPlayerIsACylon(Predicate<PlayerView> ending) {
        for (long seed = 1; seed <= SEEDS_TRIED; seed++) {
            val engine = play(4, seed);
            val player = engine.view().players().stream().filter(p -> p.character() != null).filter(ending).findFirst();
            if (engine.view().outcome().isPresent() && player.isPresent()) {
                assertTrue(reportOf(engine, player.get().number()).cylon());
                return;
            }
        }
        fail("no game of " + SEEDS_TRIED + " ends so");
    }

    private static PlayerReport reportOf(GameEngine engine, int playerNumber) {
        return GameReport.of(engine.journal().entries()).orElseThrow().players().stream()
                .filter(player -> player.number() == playerNumber)
                .findFirst()
                .orElseThrow();
    }

    private static boolean isCylon(PlayerView player) {
        return player.character().type() == CharacterType.CYLON_LEADER
                || Stream.concat(player.loyaltyCards().cards().stream(), player.loyaltyCards().revealedCards().stream())
                .anyMatch(LoyaltyCard::isCylon);
    }

    private static int sum(GameReport report, ToIntFunction<PlayerStatistics> statistic) {
        return report.players().stream().map(PlayerReport::statistics).mapToInt(statistic).sum();
    }

    private static Character holder(GameReport report, Title title) {
        return report.titles().stream()
                .filter(change -> change.title() == title)
                .reduce((first, second) -> second)
                .map(GameReport.TitleChange::character)
                .orElse(null);
    }

    static List<Event> scopesOpened(GameEngine engine) {
        return engine.journal().entries().stream()
                .filter(ScopeOpened.class::isInstance)
                .map(entry -> ((ScopeOpened) entry).event())
                .toList();
    }

    private static List<GameReport.Moment> story(GameReport report, MomentKind kind) {
        return report.story().stream().filter(moment -> moment.kind() == kind).toList();
    }

    private static GameEngine played(int players, long seed) {
        val engine = play(players, seed);
        assertTrue(engine.view().outcome().isPresent(), "seed " + seed + " ends");
        return engine;
    }

    private static GameEngine play(int players, long seed) {
        val engine = GameEngine.start(players, seed);
        val random = new Random(seed);
        for (int i = 0; i < INPUT_CAP && engine.view().outcome().isEmpty(); i++) {
            answerNext(engine, random);
        }
        return engine;
    }

    static void answerNext(GameEngine engine, Random random) {
        switch (engine.pendingInput().orElseThrow()) {
            case AwaitingDecision(var decision) -> answer(engine, decision, random);
            case AwaitingDecisions set -> answer(engine, set.first().decision(), random);
            case AwaitingChoice(int player, var options) -> {
                val list = new ArrayList<>(options);
                engine.choose(player, list.get(random.nextInt(list.size())));
            }
        }
    }

    private static void answer(GameEngine engine, PlayerDecisionEvent<?> decision, Random random) {
        engine.submit(decision.playerNumber(), AnswerFinder.find(engine.view(), decision, random, finding -> {
        }).orElseThrow());
    }
}
