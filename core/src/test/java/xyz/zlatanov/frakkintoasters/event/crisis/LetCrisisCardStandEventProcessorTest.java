package xyz.zlatanov.frakkintoasters.event.crisis;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.character.DelusionalIntuitionEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.character.Character.GAIUS_BALTAR;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.DETENTE;

class LetCrisisCardStandEventProcessorTest extends EventTestHarness<LetCrisisCardStandEvent> {

    @Test
    void theCurrentPlayerDrawsForTheCardThatStays() {
        player(1).character(GAIUS_BALTAR);

        execute(new LetCrisisCardStandEvent(DETENTE));

        assertFollowup(all(new DelusionalIntuitionEvent(1), new ResolveCrisisCardEvent(DETENTE)));
    }

    @Test
    void shouldNotAllowWithoutACard() {
        assertInvalid(new LetCrisisCardStandEvent(null));
    }
}
