package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealMotiveCardEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.card.MotiveCard.END_THE_CHASE;
import static xyz.zlatanov.frakkintoasters.state.card.MotiveCard.SAVOR_THEIR_DEMISE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.CAVIL;

class MotivePolicyTest extends PolicyHarness {

    private static final int CAVIL_SEAT = 1;

    // "End the Chase" asks for a damaged "FTL Control"; "Savor Their Demise" waits for the end of the game.
    @Test
    void aCylonLeaderRevealsAMotiveCardAtOnceEvenWhenAskedSomethingElse() {
        player(CAVIL_SEAT).removeCharacter();
        player(CAVIL_SEAT).character(CAVIL);
        player(CAVIL_SEAT).motiveCards().addOnTop(END_THE_CHASE, SAVOR_THEIR_DEMISE);
        galacticaBoard.damage(Location.FTL_CONTROL);

        val answer = Bot.standard().answer(decideInput(CAVIL_SEAT, ActionEvent.class));

        assertEquals(new BotMove.Anytime(new RevealMotiveCardEvent(CAVIL_SEAT, END_THE_CHASE)), answer.move());
        assertEquals(MotivePolicy.NAME, answer.policy());
        assertTrue(answer.fallbacks().isEmpty(), answer.fallbacks().toString());
    }

    @Test
    void withNothingToRevealTheOtherPoliciesAnswer() {
        assertTrue(new MotivePolicy().propose(decide(CAVIL_SEAT, ActionEvent.class)).isEmpty());
    }
}
