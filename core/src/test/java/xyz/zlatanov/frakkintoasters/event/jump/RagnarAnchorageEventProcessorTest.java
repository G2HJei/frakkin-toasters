package xyz.zlatanov.frakkintoasters.event.jump;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.ship.Raptor;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.ship.ViperMarkVII;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;

class RagnarAnchorageEventProcessorTest extends EventTestHarness<RagnarAnchorageEvent> {

    private static final int ADMIRAL = 2;

    @BeforeEach
    void anAdmiral() {
        player(ADMIRAL).character(WILLIAM_ADAMA);
        admiral(WILLIAM_ADAMA);
    }

    // "The Admiral may repair up to 3 vipers and 1 raptor. These ships may be damaged or even destroyed."
    @Test
    void upToThreeVipersAndOneRaptorAreRepaired() {
        val vipers = galacticaBoard.reserves().stream().filter(Viper.class::isInstance).limit(4).toList();
        vipers.forEach(viper -> ops.ship(viper.id()).damage());
        destroyRaptors(2);
        val reservesBefore = galacticaBoard.reserves().size();

        execute(new RagnarAnchorageEvent(ADMIRAL, 3, 1));

        assertEquals(reservesBefore + 3 + 1, galacticaBoard.reserves().size());
    }

    // "may": he repairs fewer, e.g. as a hidden Cylon.
    @Test
    void theAdmiralRepairsAsManyAsHeChose() {
        destroyRaptors(1);
        val reservesBefore = galacticaBoard.reserves().size();

        execute(new RagnarAnchorageEvent(ADMIRAL, 1, 0));

        assertEquals(reservesBefore + 1, galacticaBoard.reserves().size());
        assertEquals(1, game.removedComponents().items().stream().filter(Raptor.class::isInstance).count());
    }

    // Mark VIIs are the ones in the damaged vipers box from the start, and they are repaired first.
    @Test
    void markVIIsAreRepairedFirst() {
        execute(new RagnarAnchorageEvent(ADMIRAL, 3, 0));

        assertEquals(3, galacticaBoard.reserves().stream().filter(ViperMarkVII.class::isInstance).count());
    }

    @Test
    void onlyTheAdmiralRepairs() {
        assertInvalid(new RagnarAnchorageEvent(1, 1, 0));
    }

    @Test
    void noRaptorIsRepairedWhereNoneIsDestroyed() {
        assertInvalid(new RagnarAnchorageEvent(ADMIRAL, 0, 1));
    }

    @Test
    void notMoreThanThreeVipers() {
        assertInvalid(new RagnarAnchorageEvent(ADMIRAL, 4, 0));
    }

    // The NoOpEvent beside the options declines.
    @Test
    void noRepairIsNoAnswer() {
        assertInvalid(new RagnarAnchorageEvent(ADMIRAL, 0, 0));
    }

    private void destroyRaptors(int count) {
        galacticaBoard.reserves().stream().filter(Raptor.class::isInstance).limit(count).toList()
                .forEach(raptor -> ops.ship(raptor.id()).destroy());
    }
}
