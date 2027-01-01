package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.BanCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEventProcessor;
import xyz.zlatanov.frakkintoasters.fuzz.AnswerFinder;
import xyz.zlatanov.frakkintoasters.fuzz.MixedOptions;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.ResourceModifiers;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.exception.InvalidActionException;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

// The options a host starts a game with, from the start through the setup.
class GameOptionsTest {

    private GameEngine engine;

    @Test
    void theResourcesStartAboveAndBelowTheRulebooksLevels() {
        start(3, GameOptions.builder().resources(new ResourceModifiers(3, -3, 1, 3)).build());

        val galactica = engine.view().boards().galactica();
        assertEquals(List.of(11, 5, 11, 15),
                List.of(galactica.fuel(), galactica.food(), galactica.morale(), galactica.population()));
    }

    // A game without the option journals nothing for it.
    @Test
    void aGameWithoutOptionsSaysNothingOfThem() {
        start(3, GameOptions.DEFAULT);

        assertTrue(engine.journal().facts().stream().noneMatch(fact ->
                fact instanceof BoardFact.StartingResourcesSet || fact instanceof GameFact.BanPicked
                        || fact instanceof GameFact.CharacterBanned));
    }

    @Test
    void aResourceOutOfItsLimitsStartsNoGame() {
        for (val resources : List.of(new ResourceModifiers(4, 0, 0, 0), new ResourceModifiers(0, -4, 0, 0),
                new ResourceModifiers(0, 0, 0, 4))) {
            assertThrows(InvalidActionException.class,
                    () -> start(3, GameOptions.builder().resources(resources).build()), resources.toString());
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 6})
    void moreBansThanFiveEachStartNoGame(int bans) {
        val options = GameOptions.builder().bansPerPlayer(bans).build();

        assertThrows(InvalidActionException.class, () -> start(3, options));
    }

    @Test
    void bansThatLeaveAPlayerWithoutACharacterStartNoGame() {
        val left = List.of(WILLIAM_ADAMA, LAURA_ROSLIN, KARA_STARBUCK_THRACE, CAVIL, CAPRICA_SIX);
        val options = GameOptions.builder()
                .bannedCharacters(Arrays.stream(Character.values()).filter(c -> !left.contains(c)).toList()).build();

        start(4, options);
        assertThrows(InvalidActionException.class, () -> start(5, options));
    }

    // In any order, each in secret, and all of them find a character whatever the others banned.
    @ParameterizedTest
    @CsvSource({"3, 1", "3, 5", "4, 2", "4, 5", "5, 3", "6, 5", "7, 1", "7, 5"})
    void thePlayersBanAllAtOnceBeforeTheyChoose(int players, int each) {
        start(players, GameOptions.builder().bansPerPlayer(each).bannedCharacters(List.of(SAUL_TIGH)).build());
        val first = engine.view().turn().currentPlayerNumber();
        val random = new Random(players * 10L + each);
        val picked = new HashSet<Character>();

        for (int ban = 0; ban < players * each; ban++) {
            val asked = assertInstanceOf(AwaitingDecisions.class, engine.pendingInput().orElseThrow()).players();
            val player = asked.get(random.nextInt(asked.size()));
            val open = Arrays.stream(Character.values()).filter(c -> accepts(player, new BanCharacterEvent(player, c))).toList();
            val character = open.get(random.nextInt(open.size()));
            engine.submit(player, new BanCharacterEvent(player, character));
            picked.add(character);
            assertRestoresTheSameGame();
            assertEquals(ban + 1 < players * each, engine.view().playerBans().isEmpty());
        }

        val banned = engine.view().playerBans();
        assertTrue(picked.containsAll(banned));
        assertFalse(banned.contains(SAUL_TIGH));
        for (int i = 0; i < players; i++) {
            answerTo(SelectCharacterEvent.class); // where the one before starts
            assertEquals((first - 1 + i) % players + 1, decision().playerNumber());
            val choice = Arrays.stream(Character.values())
                    .filter(c -> SelectCharacterEventProcessor.canBeSelected(engine.view(), c)).findFirst().orElseThrow();
            assertFalse(banned.contains(choice) || choice == SAUL_TIGH);
            engine.submit(decision().playerNumber(), new SelectCharacterEvent(decision().playerNumber(), choice));
            assertRestoresTheSameGame();
        }
    }

    @Test
    void theSameBanOfEveryoneIsOneCharacter() {
        start(4, GameOptions.builder().bansPerPlayer(1).build());

        for (int player = 1; player <= 4; player++) {
            engine.submit(player, new BanCharacterEvent(player, WILLIAM_ADAMA));
        }

        assertEquals(List.of(WILLIAM_ADAMA), engine.view().playerBans());
        assertEquals(SelectCharacterEvent.class, decision().action());
    }

    // Not even that he made it: what the others see changes with the reveal alone.
    @Test
    void nobodyElseLearnsOfABanBeforeTheReveal() {
        start(3, GameOptions.builder().bansPerPlayer(1).build());
        val before = seenBy(Viewer.player(1));

        engine.submit(3, new BanCharacterEvent(3, WILLIAM_ADAMA));

        assertEquals(before, seenBy(Viewer.player(1)));
        assertFalse(seenBy(Viewer.observer()).contains("BanPicked"));
        assertTrue(seenBy(Viewer.player(3)).contains("BanPicked"));
        assertThrows(InvalidActionException.class, () -> engine.submit(3, new BanCharacterEvent(3, SAUL_TIGH)));

        engine.submit(1, new BanCharacterEvent(1, WILLIAM_ADAMA));
        engine.submit(2, new BanCharacterEvent(2, SAUL_TIGH));

        for (val viewer : List.of(Viewer.player(1), Viewer.player(2), Viewer.observer())) {
            assertTrue(seenBy(viewer).contains(new GameFact.CharacterBanned(3, WILLIAM_ADAMA).toString()));
        }
    }

    // The host's bans leave one character to spare: one ban each, of which one counts.
    @Test
    void theHostsBansLeaveThePlayersFewer() {
        val left = List.of(WILLIAM_ADAMA, LAURA_ROSLIN, KARA_STARBUCK_THRACE, CHIEF_GALEN_TYROL);
        start(3, GameOptions.builder().bansPerPlayer(5)
                .bannedCharacters(Arrays.stream(Character.values()).filter(c -> !left.contains(c)).toList()).build());

        for (int player = 1; player <= 3; player++) {
            engine.submit(player, new BanCharacterEvent(player, CHIEF_GALEN_TYROL));
        }

        assertEquals(List.of(CHIEF_GALEN_TYROL), engine.view().playerBans());
        assertEquals(SelectCharacterEvent.class, decision().action());
    }

    // With as few characters as the bans may leave, too.
    @ParameterizedTest
    @ValueSource(ints = {3, 4, 5, 6, 7})
    void theHostWhoStartsAsACylonFindsACharacterAndIsDealtTheCard(int players) {
        for (int seed = 0; seed < 40; seed++) {
            engine = GameEngine.start(players, seed, ObjectiveCard.KOBOL,
                    MixedOptions.of(players, seed).toBuilder().startAsCylon(true).build());
            answerWhile(seed, () -> engine.view().player(1).loyaltyCards().isEmpty());

            val player = engine.view().player(1);
            assertNotEquals(CharacterType.CYLON_LEADER, player.character().type());
            // not the first any more once he is Baltar and drew another for the Mutineer card
            assertTrue(player.loyaltyCards().cards().stream().anyMatch(LoyaltyCard::isCylon), "seed " + seed);
            assertRestoresTheSameGame();
        }
    }

    // Neither the options nor the deal tell: a game without the option where player 1 goes first looks the same, but for
    // the civilian ships' random ids.
    @Test
    void nobodyAtTheTableIsToldThatTheHostStartsAsACylon() {
        val logs = new HashSet<String>();
        for (val startAsCylon : List.of(true, false)) {
            val options = GameOptions.builder().startAsCylon(startAsCylon).build();
            engine = Stream.iterate(0, seed -> seed + 1).map(seed -> GameEngine.start(3, seed, ObjectiveCard.KOBOL, options))
                    .filter(started -> started.view().turn().currentPlayerNumber() == 1).findFirst().orElseThrow();
            answerWhile(1, () -> engine.view().player(1).loyaltyCards().isEmpty());

            logs.add(LiveUpdateProjection.of(engine.journal().entries(), 0, Viewer.observer()).toString()
                    .replaceAll("shipId=\\d+", "shipId"));
            for (int viewer = 1; viewer <= 3; viewer++) {
                assertFalse(GameProjection.of(engine.view(), engine.pendingInput(), Viewer.player(viewer)).options().startAsCylon());
            }
        }
        assertEquals(1, logs.size());
    }

    private void start(int players, GameOptions options) {
        engine = GameEngine.start(players, 42, ObjectiveCard.KOBOL, options);
        assertRestoresTheSameGame();
    }

    private PlayerDecisionEvent<?> decision() {
        return assertInstanceOf(AwaitingDecision.class, engine.pendingInput().orElseThrow()).decision();
    }

    private boolean accepts(int player, BanCharacterEvent ban) {
        val asked = new PlayerDecisionEvent<>(player, BanCharacterEvent.class);
        return AnswerFinder.legal(engine.view(), asked, ban, finding -> {
        }).isPresent();
    }

    private String seenBy(Viewer viewer) {
        return GameProjection.of(engine.view(), engine.pendingInput(), engine.pendingScope(), viewer) + "\n"
                + LiveUpdateProjection.of(engine.journal().entries(), 0, viewer);
    }

    private void answerTo(Class<?> eventType) {
        answerWhile(1, () -> !(engine.pendingInput().orElseThrow() instanceof AwaitingDecision(var next)
                && next.action() == eventType));
    }

    private void answerWhile(long seed, BooleanSupplier unfinished) {
        val random = new Random(seed);
        while (unfinished.getAsBoolean()) {
            switch (engine.pendingInput().orElseThrow()) {
                case AwaitingChoice(int player, var options) -> engine.choose(player, List.copyOf(options).getFirst());
                case AwaitingDecisions(var decisions) -> {
                    val decision = decisions.get(random.nextInt(decisions.size()));
                    engine.submit(decision.playerNumber(), AnswerFinder.find(engine.view(), decision, random, finding -> {
                    }).orElseThrow());
                }
                default -> engine.submit(decision().playerNumber(),
                        AnswerFinder.find(engine.view(), decision(), random, finding -> {
                        }).orElseThrow());
            }
        }
    }

    private void assertRestoresTheSameGame() {
        assertEquals(GameSnapshot.of((Game) engine.view()), GameSnapshot.of((Game) GameEngine.restore(engine.journal()).view()));
    }
}
