package xyz.zlatanov.frakkintoasters.event.trauma;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.operation.TestOps;
import xyz.zlatanov.frakkintoasters.state.Game;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.KOBOL;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.BENEVOLENT;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.DISASTER;

// The three tokens at the start of the game and of a new character (rules 7.6, A3.10.1).
class DrawStartingTraumaEventProcessorTest extends EventTestHarness<DrawStartingTraumaEvent> {

    @BeforeEach
    void setUp() {
        setUpGame(Game.builder(4).objective(IONIAN_NEBULA).build());
        player(1).character(KARA_STARBUCK_THRACE);
    }

    // "The player draws a replacement for any trauma token with a disaster symbol on it and returns the disaster trauma
    // token to the pool." With only 2 other tokens in the pool she draws every token, so both disasters come up.
    @Test
    void aDisasterIsReplacedAndExecutesNobody() {
        TestOps.fillTraumaPool(ops, 2, 0, 2);

        execute(new DrawStartingTraumaEvent(1));

        assertEquals(Collections.nCopies(2, BENEVOLENT), player(1).trauma());
        assertEquals(2, game.trauma().pool().get(DISASTER));
        assertEquals(KARA_STARBUCK_THRACE, player(1).character());
    }

    @Test
    void onlyInAnIonianNebulaGame() {
        setUpGame(Game.builder(4).objective(KOBOL).build());
        player(1).character(KARA_STARBUCK_THRACE);

        assertInvalid(new DrawStartingTraumaEvent(1));
    }
}
