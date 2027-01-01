package xyz.zlatanov.frakkintoasters.event.player;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;

import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;

class OpenBansEventProcessorTest extends EventTestHarness<OpenBansEvent> {

    @Test
    void everyoneIsAskedForAllOfHisBansAtOnce() {
        setUp(2);

        execute(new OpenBansEvent(2));

        assertFollowup(all(
                new SimultaneousDecisionsEvent(Stream.of(1, 1, 2, 2, 3, 3)
                        .<PlayerDecisionEvent<?>>map(player -> new PlayerDecisionEvent<>(player, BanCharacterEvent.class)).toList()),
                new RevealBansEvent()));
    }

    @Test
    void nobodyIsAskedForMoreThanTheOptionSays() {
        setUp(2);

        assertInvalid(new OpenBansEvent(3));
    }

    private void setUp(int bansPerPlayer) {
        setUpGame(Game.builder(3).options(GameOptions.builder().bansPerPlayer(bansPerPlayer).build()).build());
    }
}
