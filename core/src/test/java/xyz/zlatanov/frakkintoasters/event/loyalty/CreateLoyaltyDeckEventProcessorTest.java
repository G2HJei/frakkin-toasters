package xyz.zlatanov.frakkintoasters.event.loyalty;

import lombok.val;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.view.DeckView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.MUTINEER;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.COWARD;

class CreateLoyaltyDeckEventProcessorTest extends EventTestHarness<CreateLoyaltyDeckEvent> {

    CreateLoyaltyDeckEvent event = new CreateLoyaltyDeckEvent();

    static Stream<Arguments> simpleLoyaltyDeckParams() {
        return Stream.of(
                argumentSet("3p              ", 3, false, 1, 6, false),
                argumentSet("4p              ", 4, false, 1, 8, true),
                argumentSet("4p, cylon leader", 4, true, 1, 6, false),
                argumentSet("5p              ", 5, false, 2, 9, false),
                argumentSet("5p, cylon leader", 5, true, 1, 8, true),
                argumentSet("6p              ", 6, false, 2, 11, true),
                argumentSet("6p, cylon leader", 6, true, 2, 9, false),
                argumentSet("7p              ", 7, true, 2, 11, true)
        );
    }

    @ParameterizedTest
    @MethodSource("simpleLoyaltyDeckParams")
    void shouldCreateSimpleLoyaltyDeck(int playerCount, boolean pickCylonLeader, int youAreACylonCount, int notACylonCount, boolean hasMutineer) {
        setUpGame(playerCount);
        pickCharacters(pickCylonLeader);
        setupMutineer(hasMutineer);
        execute(event);
        assertLoyalties(notACylonCount, youAreACylonCount, hasMutineer);
    }

    @Test
    void shouldExtraNotCylonCardsForBoomerAndGaius() {
        player(1).character(KARA_STARBUCK_THRACE);
        player(2).character(GAIUS_BALTAR);
        player(3).character(SHARON_BOOMER_VALERII);

        execute(event);

        assertLoyalties(8, 1, false);
    }

    @Test
    void shouldDealMotiveCardsToCylonLeader() {
        setUpGame(4);
        pickCharacters(true);

        execute(event);

        assertEquals(2, player(4).motiveCards().size());
    }

    // In shuffled deck order, so both cards are still random ones.
    @RepeatedTest(20)
    void balancedMotivesDealACardOfEachAllegiance() {
        setUpGame(Game.builder(4).options(GameOptions.builder().balancedMotives(true).build()).build());
        pickCharacters(true);
        val motiveCards = game.decks().<MotiveCard>deck(DeckId.MOTIVE).size();

        execute(event);

        assertEquals(Set.of(Team.HUMANS, Team.CYLONS),
                player(4).motiveCards().cards().stream().map(MotiveCard::allegiance).collect(Collectors.toSet()));
        assertEquals(2, player(4).motiveCards().size());
        assertEquals(motiveCards - 2, game.decks().<MotiveCard>deck(DeckId.MOTIVE).size());
    }

    @Test
    void shouldDealLoyaltyCards() {
        setUpGame(3);
        player(1).character(GAIUS_BALTAR);
        player(2).character(KARL_HELO_AGATHON);
        player(3).character(SHARON_BOOMER_VALERII);

        execute(event);

        assertEquals(2, player(1).loyaltyCards().size());
        assertEquals(1, player(2).loyaltyCards().size());
        assertEquals(1, player(3).loyaltyCards().size());
        assertTrue(game.turn().hasUsed(1, COWARD));
    }

    // A Cylon Leader gets Motive Cards instead (rule A3.8.5).
    @Test
    void shouldDealNoLoyaltyCardToACylonLeader() {
        setUpGame(4);
        pickCharacters(true);

        execute(event);

        assertEquals(java.util.List.of(1, 1, 1, 0), game.players().stream().map(p -> p.loyaltyCards().size()).toList());
    }

    @Test
    void shouldFollowUpWithRevealMutineerAction() {
        setUpGame(4);
        loyaltyDeck.nextCard(MUTINEER);
        pickCharacters(false);

        execute(event);

        assertFollowup(new RevealMutineerEvent(1, true));
    }

    // wherever he sits, behind Baltar with his two cards and a Cylon Leader without one, from the deck the rules give
    @ParameterizedTest
    @ValueSource(ints = {1, 3, 4})
    void thePlayerWhoStartsAsACylonIsDealtACylonCard(int startingCylon) {
        setUpGame(startingCylon(4, startingCylon));
        player(1).character(GAIUS_BALTAR);
        player(2).character(CAVIL);
        player(3).character(KARA_STARBUCK_THRACE);
        player(4).character(LAURA_ROSLIN);

        execute(event);

        assertTrue(player(startingCylon).loyaltyCards().cards().getFirst().isCylon());
        assertEquals(List.of(2, 0, 1, 1), game.players().stream().map(p -> p.loyaltyCards().size()).toList());
        assertLoyalties(7, 1, false);
    }

    @Test
    void inAGameOfTwoCylonCardsAnotherPlayerMayBeDealtTheOther() {
        setUpGame(startingCylon(5, 5));
        pickCharacters(false);

        execute(event);

        assertTrue(player(5).loyaltyCards().cards().getFirst().isCylon());
        assertLoyalties(9, 2, false);
    }

    private static Game startingCylon(int players, int startingCylon) {
        return Game.builder(players).options(GameOptions.builder().startingCylon(startingCylon).build()).build();
    }

    void pickCharacters(boolean pickCylonLeader) {
        player(1).character(KARA_STARBUCK_THRACE);
        player(2).character(WILLIAM_ADAMA);
        player(3).character(LAURA_ROSLIN);
        val playerCount = game.players().size();
        if (playerCount > 3) {
            player(4).character(pickCylonLeader ? CAVIL : CHIEF_GALEN_TYROL);
        }
        if (playerCount > 4) {
            player(5).character(CALLANDRA_CALLY_TYROL);
        }
        if (playerCount > 5) {
            player(6).character(ANASTASIA_DEE_DUALLA);
        }
        if (playerCount == 7) {
            player(7).character(SHERMAN_DOC_COTTLE);
        }
    }

    private void setupMutineer(boolean hasMutineer) {
        if (hasMutineer) {
            loyaltyDeck.nextCard(MUTINEER);
        }
    }

    void assertLoyalties(int notACylonCount, int youAreACylonCount, boolean hasMutineer) {
        val loyaltyCards = new ArrayList<>(loyaltyDeck.cards());
        loyaltyCards.addAll(
                game.players()
                        .stream()
                        .map(PlayerView::loyaltyCards)
                        .map(DeckView::cards)
                        .flatMap(Collection::stream)
                        .toList());
        assertEquals(hasMutineer, loyaltyCards.contains(MUTINEER));
        assertEquals(notACylonCount,
                loyaltyCards.stream()
                        .filter(c -> !c.isCylon())
                        .filter(c -> c != MUTINEER)
                        .count());
        assertEquals(youAreACylonCount,
                loyaltyCards.stream()
                        .filter(LoyaltyCard::isCylon)
                        .count());
        if (hasMutineer) {
            val mutineer = game.players().stream().filter(p -> p.loyaltyCards().cards().contains(MUTINEER)).findFirst().orElseThrow();
            assertFollowup(new RevealMutineerEvent(mutineer.number(), true));
        }
    }
}
