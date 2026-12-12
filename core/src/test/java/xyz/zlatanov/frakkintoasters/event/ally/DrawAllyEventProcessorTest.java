package xyz.zlatanov.frakkintoasters.event.ally;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.operation.TestOps;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.ally.AllyInPlay;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.ally.AllyCard.BILLY_KEIKEYA;
import static xyz.zlatanov.frakkintoasters.state.ally.AllyCard.WILLIAM_ADAMA;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.ALLY;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.ANTAGONISTIC;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.BENEVOLENT;

class DrawAllyEventProcessorTest extends EventTestHarness<DrawAllyEvent> {

    @BeforeEach
    void setUp() {
        setUpGame(Game.builder(4).objective(IONIAN_NEBULA).build());
        player(2).character(Character.WILLIAM_ADAMA);
        TestOps.stackDeck(ops, ALLY, List.of(WILLIAM_ADAMA, BILLY_KEIKEYA));
        TestOps.fillTraumaPool(ops, 1, 0, 0);
        player(1).gainTrauma(ANTAGONISTIC);
    }

    // William Adama's ally is skipped, as player 2 has him; she puts one of her tokens on the next.
    @Test
    void theDrawerPutsHisOwnTokenOnTheAllyThatFits() {
        player(1).character(KARA_STARBUCK_THRACE);

        execute(new DrawAllyEvent(1, true));

        assertEquals(List.of(new AllyInPlay(BILLY_KEIKEYA, 1, null, null)), game.allies().inPlay());
        assertFollowup(new PlayerDecisionEvent<>(1, PlaceTraumaOnAllyEvent.class));
    }

    // Executed while another execution goes on, she has no character yet: a pool token goes on it.
    @Test
    void aDrawerWithoutACharacterPutsAPoolTokenOnIt() {
        execute(new DrawAllyEvent(1, true));

        assertEquals(List.of(new AllyInPlay(BILLY_KEIKEYA, 1, BENEVOLENT, null)), game.allies().inPlay());
        assertEquals(List.of(ANTAGONISTIC), player(1).trauma());
    }
}
