package xyz.zlatanov.frakkintoasters.event.ally;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

// Who draws a replacement ally (rule 7.5.1). Player 1 is the current player.
class ReplaceAllyEventProcessorTest extends EventTestHarness<ReplaceAllyEvent> {

    @BeforeEach
    void setUp() {
        setUpGame(Game.builder(4).objective(IONIAN_NEBULA).build());
        player(1).character(KARA_STARBUCK_THRACE);
        player(2).character(LAURA_ROSLIN);
        player(3).character(WILLIAM_ADAMA);
        player(4).character(GAIUS_BALTAR);
    }

    @Test
    void withNoCylonHoldingTraumaTheCurrentPlayerDrawsWithAPoolToken() {
        reveal(2);

        execute(new ReplaceAllyEvent());

        assertFollowup(new DrawAllyEvent(1, false));
    }

    // A human's trauma doesn't count, however much he holds.
    @Test
    void theCylonWithTheMostTraumaDraws() {
        reveal(2);
        reveal(3);
        trauma(1, 4);
        trauma(2, 1);
        trauma(3, 2);

        execute(new ReplaceAllyEvent());

        assertFollowup(new DrawAllyEvent(3, true));
    }

    @Test
    void theCurrentPlayerPicksAmongTiedCylons() {
        reveal(2);
        reveal(3);
        trauma(2, 2);
        trauma(3, 2);

        execute(new ReplaceAllyEvent());

        assertFollowup(one(new ChooseAllyDrawerEvent(1, 2), new ChooseAllyDrawerEvent(1, 3)));
    }

    private void reveal(int playerNumber) {
        player(playerNumber).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG).reveal(CYLON_SEND_TO_BRIG);
    }

    private void trauma(int playerNumber, int count) {
        for (int i = 0; i < count; i++) {
            player(playerNumber).gainTrauma(TraumaToken.ANTAGONISTIC);
        }
    }
}
