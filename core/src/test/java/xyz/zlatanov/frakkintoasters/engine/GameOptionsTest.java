package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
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
import xyz.zlatanov.frakkintoasters.state.character.CharacterPool;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.exception.InvalidActionException;

import java.util.ArrayList;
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
                fact instanceof BoardFact.StartingResourcesSet || fact instanceof GameFact.CharacterBanned));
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

    // From the first player clockwise, until each has made his bans, and all of them find a character.
    @ParameterizedTest
    @CsvSource({"3, 1", "3, 5", "4, 2", "4, 5", "5, 3", "6, 5", "7, 1", "7, 5"})
    void thePlayersBanInTurnBeforeTheyChoose(int players, int each) {
        start(players, GameOptions.builder().bansPerPlayer(each).bannedCharacters(List.of(SAUL_TIGH)).build());
        val first = engine.view().turn().currentPlayerNumber();
        val banned = new ArrayList<Character>();

        while (decision().action() == BanCharacterEvent.class) {
            assertEquals((first - 1 + banned.size()) % players + 1, decision().playerNumber());
            val ban = Arrays.stream(Character.values()).filter(c -> accepts(new BanCharacterEvent(decision().playerNumber(), c)))
                    .findFirst().orElseThrow();
            engine.submit(decision().playerNumber(), new BanCharacterEvent(decision().playerNumber(), ban));
            banned.add(ban);
            assertRestoresTheSameGame();
        }

        assertEquals(banned, engine.view().playerBans());
        assertFalse(banned.contains(SAUL_TIGH));
        // fewer than all of theirs only with no character to spare
        val left = CharacterPool.without(Stream.concat(banned.stream(), Stream.of(SAUL_TIGH)).toList(), players);
        assertTrue(banned.size() == players * each || banned.size() < players * each && !left.hasSpare(), banned.toString());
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

    private boolean accepts(BanCharacterEvent ban) {
        return AnswerFinder.legal(engine.view(), decision(), ban, finding -> {
        }).isPresent();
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
