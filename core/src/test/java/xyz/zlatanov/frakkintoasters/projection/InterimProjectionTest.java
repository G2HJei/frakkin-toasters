package xyz.zlatanov.frakkintoasters.projection;

import lombok.SneakyThrows;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.GiveSkillCardEvent;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.engine.journal.FactApplier;
import xyz.zlatanov.frakkintoasters.engine.journal.GameReplayer;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.FactRecorded;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact.ShipMoved;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DrawAndDestroyCivilianShipsEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.KeepTabsOnVisitorFailEvent;
import xyz.zlatanov.frakkintoasters.fuzz.AnswerFinder;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.ScopeLog;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.Optional;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

class InterimProjectionTest {

    private static final int INPUTS = 250;

    // The table puts the changed parts on the game it shows, so each has to give the game as it stood there.
    @ParameterizedTest
    @EnumSource(ObjectiveCard.class)
    void theGamesInsideAnUpdateAreTheGameAsItStoodThere(ObjectiveCard objective) {
        val engine = GameEngine.start(4, 5L, objective).takeOnlyAnswers();
        for (int seat = 1; seat <= 4; seat++) {
            engine.withPassModes(seat, PassModes.RECOMMENDED);
        }
        val random = new Random(5);
        var games = 0;
        for (int input = 0; input < INPUTS && engine.pendingInput().isPresent(); input++) {
            val from = engine.journal().size();
            answer(engine, random);
            for (val viewer : List.of(Viewer.player(1), Viewer.observer())) {
                games += assertGames(engine.journal().entries(), from, viewer);
            }
        }
        assertTrue(games > 100, "only " + games + " games");
    }

    private static int assertGames(List<JournalEntry> journal, int from, Viewer viewer) {
        val update = LiveUpdateProjection.of(journal, from, viewer);
        val interim = InterimProjection.of(journal, from, viewer, update);
        val game = GameReplayer.replay(new Journal(journal.subList(0, from)));
        var shown = GameProjection.withoutOffers(game, viewer);
        int at = from;
        for (val step : interim) {
            val scope = assertInstanceOf(ScopeLog.class, update.entries().get(step.entry()));
            val end = after(journal, scope.scopeId(), step.facts());
            assertShipsGoToOneArea(journal.subList(at, end), scope.scopeId());
            for (; at < end; at++) {
                if (journal.get(at) instanceof FactRecorded(int ignored, Fact fact)) {
                    FactApplier.apply(game, fact);
                }
            }
            shown = patched(shown, step);
            assertEquals(GameProjection.withoutOffers(game, viewer), shown, viewer + " in " + scope);
        }
        return interim.size();
    }

    // The log has a line for each area, and the table shows each with its own ships.
    private static void assertShipsGoToOneArea(List<JournalEntry> step, int scopeId) {
        val areas = step.stream()
                .filter(entry -> entry instanceof FactRecorded recorded && recorded.scopeId() == scopeId)
                .map(entry -> ((FactRecorded) entry).fact())
                .filter(ShipMoved.class::isInstance)
                .map(fact -> Optional.ofNullable(((ShipMoved) fact).location()))
                .distinct();
        assertTrue(areas.count() <= 1, step.toString());
    }

    // the index of the journal after the scope's first facts
    private static int after(List<JournalEntry> journal, int scopeId, int facts) {
        int at = journal.size() - 1;
        while (!(journal.get(at) instanceof ScopeOpened opened && opened.scopeId() == scopeId)) {
            at--;
        }
        return at + 1 + facts;
    }

    @SneakyThrows
    private static GameProjection patched(GameProjection game, InterimProjection step) {
        val components = GameProjection.class.getRecordComponents();
        val values = new Object[components.length];
        for (int i = 0; i < components.length; i++) {
            val from = step.changed().contains(components[i].getName()) ? step.game() : game;
            values[i] = components[i].getAccessor().invoke(from);
        }
        return (GameProjection) GameProjection.class.getDeclaredConstructors()[0].newInstance(values);
    }

    private static void answer(GameEngine engine, Random random) {
        switch (engine.pendingInput().orElseThrow()) {
            case AwaitingDecision(var decision) -> submit(engine, decision, random);
            case AwaitingDecisions set -> submit(engine, ((AwaitingDecision) set.first()).decision(), random);
            case AwaitingChoice(int player, var options) ->
                    engine.choose(player, List.copyOf(options).get(random.nextInt(options.size())));
        }
    }

    private static void submit(GameEngine engine, PlayerDecisionEvent<?> decision, Random random) {
        engine.submit(decision.playerNumber(),
                AnswerFinder.find(engine.view(), decision, random, finding -> {}).orElseThrow());
    }

    @Test
    void aShipIsGoneBeforeWhatItCosts() {
        val loss = new DrawAndDestroyCivilianShipsEvent(4);
        val engine = scripted(single(loss), one(single(new NoOpEvent(1)), single(loss)));
        val from = engine.journal().size();
        val before = GameProjection.withoutOffers(engine.view(), Viewer.observer());

        engine.choose(1, single(loss));

        val interim = interim(engine, from, Viewer.observer());
        val ships = interim.stream().filter(step -> step.changed().contains("destroyedShips")).toList();
        assertFalse(ships.isEmpty());
        assertTrue(ships.stream().noneMatch(step -> step.changed().contains("galactica")), interim.toString());
        assertEquals(before.destroyedShips().size() + 1, ships.getFirst().game().destroyedShips().size());
        val costs = interim.stream().filter(step -> step.changed().contains("galactica")).toList();
        assertTrue(costs.stream().anyMatch(step -> step.game().galactica().population() < before.galactica().population()),
                interim.toString());
    }

    // The window opens only when someone holds a card for it, and whether he plays it stays secret until it closes.
    @Test
    void aSecretEntryMakesNoGameForTheOthers() {
        val planning = new SkillCard(3, STRATEGIC_PLANNING);
        val engine = scripted(all(new CreateDestinyDeckEvent(), new GiveSkillCardEvent(2, planning),
                new GiveSkillCardEvent(3, new SkillCard(4, STRATEGIC_PLANNING)), new KeepTabsOnVisitorFailEvent()),
                Followup.NONE);
        val from = engine.journal().size();

        engine.submit(2, PlayInterruptCardEvent.play(2, planning));

        for (val viewer : List.of(Viewer.player(1), Viewer.player(3), Viewer.observer())) {
            assertTrue(LiveUpdateProjection.of(engine.journal().entries(), from, viewer).isEmpty());
            assertEquals(List.of(), interim(engine, from, viewer));
        }
    }

    @Test
    void aGameThatJustStartedHasNone() {
        val engine = scripted(single(new CreateDestinyDeckEvent()), Followup.NONE);

        assertEquals(List.of(), interim(engine, 0, Viewer.observer()));
    }

    private static List<InterimProjection> interim(GameEngine engine, int from, Viewer viewer) {
        val journal = engine.journal().entries();
        return InterimProjection.of(journal, from, viewer, LiveUpdateProjection.of(journal, from, viewer));
    }

    private static GameEngine scripted(Followup first, Followup then) {
        return TestEngines.start(3, 7L, new ScriptEvent(all(
                all(new SelectCharacterEvent(1, WILLIAM_ADAMA), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE)),
                first, then, single(new CylonsWinEvent()))));
    }
}
