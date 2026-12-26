package xyz.zlatanov.frakkintoasters.event.interrupt;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterDieRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterFtlControlRoll;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

class OpenRollAbilityWindowEventProcessorTest extends EventTestHarness<OpenRollAbilityWindowEvent> {

    @BeforeEach
    void setUpCharacters() {
        player(1).character(KARL_HELO_AGATHON);
        player(2).character(FELIX_GAETA);
        player(3).character(KARA_STARBUCK_THRACE);
        rolled(5);
    }

    @Test
    void shouldAskEveryoneWithAnAbilityForTheRollAtOnce() {
        execute(new OpenRollAbilityWindowEvent(new AfterFtlControlRoll()));

        assertFollowup(all(
                single(new SimultaneousDecisionsEvent(List.of(
                        new PlayerDecisionEvent<>(1, UseRollAbilityEvent.class),
                        new PlayerDecisionEvent<>(2, UseRollAbilityEvent.class)))),
                single(new CloseInterruptWindowEvent())));
        assertEquals(Optional.of(new AfterFtlControlRoll()), game.turn().interruptWindow());
    }

    @Test
    void shouldNotPauseWithoutAnAbilityForTheRoll() {
        game.turn().currentPlayerNumber(3); // "ECO Officer" is for Helo's own turn

        execute(new OpenRollAbilityWindowEvent(new AfterDieRoll()));

        assertEquals(Optional.empty(), game.turn().interruptWindow());
    }

    @Test
    void shouldNotOpenWhileAWindowIsOpen() {
        ops.interrupts().openWindow(new AfterDieRoll());

        assertInvalid(new OpenRollAbilityWindowEvent(new AfterDieRoll()));
    }
}
