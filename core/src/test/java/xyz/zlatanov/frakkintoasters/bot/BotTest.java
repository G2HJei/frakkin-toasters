package xyz.zlatanov.frakkintoasters.bot;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.policy.DefaultPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.Policy;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Decide;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BotTest {

    private static final long SEED = 21;

    private static Policy policy(Optional<Policy.Proposal> proposal) {
        return new Policy() {
            @Override
            public String name() {
                return "test";
            }

            @Override
            public Optional<Proposal> propose(Situation situation) {
                return proposal;
            }
        };
    }

    @Test
    void aPolicyThatThrowsFallsBackToTheDefaultPolicy() {
        val play = new BotPlay(4, SEED, Bot.of(new Policy() {
            @Override
            public String name() {
                return "throws";
            }

            @Override
            public Optional<Proposal> propose(Situation situation) {
                throw new IllegalStateException("a bug");
            }
        }));
        val seat = play.asked();

        val answer = play.answer(seat);

        assertEquals(DefaultPolicy.NAME, answer.policy());
        assertEquals("throws", answer.fallbacks().getFirst().policy());
        assertEquals("THREW", answer.fallbacks().getFirst().kind());
        play.apply(seat, answer);
    }

    @Test
    void anAnswerThatIsntListedFallsBackToo() {
        val play = new BotPlay(4, SEED, Bot.of(policy(Optional.of(
                new Policy.Proposal(new BotMove.Submit(new NoOpEvent(1)), "anything")))));
        val seat = play.asked();

        val answer = play.answer(seat);

        assertEquals(DefaultPolicy.NAME, answer.policy());
        assertEquals("NOT_LISTED", answer.fallbacks().getFirst().kind());
        assertTrue(Bot.listed(Situation.of(play.input(seat)), answer.move()));
    }

    @Test
    void aPolicyWithNothingToSayLeavesItToTheNextOne() {
        val play = new BotPlay(4, SEED, Bot.of(policy(Optional.empty())));

        val answer = play.answer(play.asked());

        assertEquals(DefaultPolicy.NAME, answer.policy());
        assertEquals(0, answer.fallbacks().size());
    }

    @Test
    void aSeatThatIsntAskedWaits() {
        val play = new BotPlay(4, SEED, Bot.standard());
        val other = play.asked() % 4 + 1;

        val answer = play.answer(other);

        assertEquals(new BotMove.Wait(), answer.move());
    }

    // The table's intent: the answer the bot picked with the option is the one it gives when its decision is asked.
    @Test
    void theAnswerPickedWithAnOptionIsGivenWhenItsDecisionIsAsked() {
        val play = new BotPlay(4, SEED, Bot.standard());
        BotAnswer choice = null;
        var seat = 0;
        // until a seat picks an option that asks it a decision at once
        for (int inputs = 0; inputs < 2_000 && choice == null; inputs++) {
            seat = play.asked();
            val answer = play.answer(seat);
            if (answer.move() instanceof BotMove.Choose(var ignored, var then) && then != null) {
                choice = answer;
            } else {
                play.apply(seat, answer);
            }
        }
        assertNotNull(choice);
        val then = ((BotMove.Choose) choice.move()).then();
        play.apply(seat, choice);
        assertInstanceOf(Decide.class, play.projection(seat).input());

        val answer = play.answer(seat);

        assertEquals("intent", answer.policy());
        assertEquals(new BotMove.Submit(then), answer.move());
    }

    @Test
    void theSamePositionGetsTheSameAnswer() {
        val play = new BotPlay(4, SEED, Bot.standard());
        play.playUntil(game -> false, 200);
        val seat = play.asked();

        // both answered by the policies, not by an intent kept from the option picked before
        play.memories[seat].intent(null);
        val first = play.answer(seat);
        play.memories[seat].intent(null);
        val second = play.answer(seat);

        assertEquals(first.move(), second.move());
        assertNotNull(first.reason());
    }

    @Test
    void aBotThatSlipsLeavesItsAnswersToTheDefaultPolicy() {
        val play = new BotPlay(4, SEED, Bot.standard());
        play.playUntil(game -> false, 200);
        val seat = play.asked();
        play.memories[seat].intent(null);
        val input = play.input(seat);
        val slipping = new BotTuning(0, 0.35, 1.0, 1.0, 1.0, 1.0, 0.6, 2, 0.65, 1);

        val answer = Bot.standard().answer(new BotInput(input.projection(), input.memory(), slipping, input.random()));

        assertEquals(Bot.SLIP, answer.policy());
    }

    @Test
    void theBotsRandomnessIsItsOwnAndRepeats() {
        assertEquals(Bot.random(7, 2, 100).nextLong(), Bot.random(7, 2, 100).nextLong());
        assertTrue(Bot.random(7, 2, 100).nextLong() != Bot.random(7, 3, 100).nextLong());
    }
}
