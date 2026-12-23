package xyz.zlatanov.frakkintoasters.event.turn;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.ally.OfferAllyEncounterEvent;
import xyz.zlatanov.frakkintoasters.state.Game;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.ally.AllyCard.BILLY_KEIKEYA;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;

class EndOfMovementStepEventProcessorTest extends EventTestHarness<EndOfMovementStepEvent> {

    private static final EndOfMovementAbilitiesEvent ABILITIES = new EndOfMovementAbilitiesEvent();
    private static final OfferAllyEncounterEvent     ENCOUNTER = new OfferAllyEncounterEvent();

    @Test
    void theAbilityAloneUnderAnotherObjective() {
        player(1).character(ROMO_LAMPKIN);

        execute(new EndOfMovementStepEvent());

        assertFollowup(ABILITIES);
    }

    @Test
    void theEncounterAloneWithoutSuchAnAbility() {
        ionianNebula();
        player(1).character(LAURA_ROSLIN);

        execute(new EndOfMovementStepEvent());

        assertFollowup(ENCOUNTER);
    }

    // "The current player chooses the order." (BoardGameGeek FAQ)
    @Test
    void hisOrderWhenBothAct() {
        ionianNebula();
        player(1).character(ROMO_LAMPKIN);
        player(2).character(TOM_ZAREK);
        moveTo(ADMINISTRATION, ROMO_LAMPKIN);
        moveTo(ADMINISTRATION, TOM_ZAREK);

        execute(new EndOfMovementStepEvent());

        assertFollowup(one(all(ABILITIES, ENCOUNTER), all(ENCOUNTER, ABILITIES)));
    }

    // The ally may take her to another player.
    @Test
    void ellenAloneMeetsTheAllyFirst() {
        ionianNebula();
        player(1).character(ELLEN_TIGH);
        moveTo(ADMINISTRATION, ELLEN_TIGH);

        execute(new EndOfMovementStepEvent());

        assertFollowup(all(ENCOUNTER, ABILITIES));
    }

    // "Kleptomania" found nobody with him.
    @Test
    void romoAloneOnlyMeetsTheAlly() {
        ionianNebula();
        player(1).character(ROMO_LAMPKIN);
        moveTo(ADMINISTRATION, ROMO_LAMPKIN);

        execute(new EndOfMovementStepEvent());

        assertFollowup(ENCOUNTER);
    }

    @Test
    void nothingOnceTheTurnEndedEarly() {
        player(1).character(ROMO_LAMPKIN);
        ops.endTurnEarly();

        execute(new EndOfMovementStepEvent());
    }

    private void ionianNebula() {
        setUpGame(Game.builder(4).objective(IONIAN_NEBULA).build());
        ops.allies().place(BILLY_KEIKEYA, null);
    }
}
