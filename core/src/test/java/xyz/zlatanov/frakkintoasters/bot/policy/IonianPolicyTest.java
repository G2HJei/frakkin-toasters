package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.ChooseCrossroadsResultEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.ChooseTrialEliminationEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.PlayCrossroadsTokenEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DiscardTraumaEvent;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.crossroads.Crossroads;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DISCARD_EXACTLY_1;
import static xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard.*;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.ANTAGONISTIC;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.BENEVOLENT;

/**
 * The Ionian Nebula's decisions: each side sheds the tokens the Trial counts against it, keeps the Admiral from
 * "Disturbing Vision" and the tokens of "The Opera House" off itself, and the President eliminates whom he suspects.
 */
class IonianPolicyTest extends PolicyHarness {

    private final IonianPolicy policy = new IonianPolicy();

    @Override
    ObjectiveCard objective() {
        return ObjectiveCard.IONIAN_NEBULA;
    }

    @BeforeEach
    void bothTokens() {
        player(1).gainTrauma(BENEVOLENT);
        player(1).gainTrauma(ANTAGONISTIC);
    }

    @Test
    void aHumanPlaysTheTokenTheTrialCountsAgainstHim() {
        dealt(PERJURY);

        assertEquals(new BotMove.Submit(new PlayCrossroadsTokenEvent(1, ANTAGONISTIC)), move(decide(1, PlayCrossroadsTokenEvent.class)));
    }

    @Test
    void aCylonPlaysABenevolentToken() {
        hiddenCylon(1);
        dealt(PERJURY);

        assertEquals(new BotMove.Submit(new PlayCrossroadsTokenEvent(1, BENEVOLENT)), move(decide(1, PlayCrossroadsTokenEvent.class)));
    }

    // "Disturbing Vision"'s lower result executes the Admiral.
    @Test
    void aHumanKeepsTheAdmiralFromDisturbingVision() {
        dealt(DISTURBING_VISION);

        assertEquals(new BotMove.Submit(new PlayCrossroadsTokenEvent(1, BENEVOLENT)), move(decide(1, PlayCrossroadsTokenEvent.class)));
    }

    // Without a token, the upper result, but "The Opera House"'s, which hands out tokens.
    @Test
    void aHumanWithoutATokenPicksTheResultThatHelps() {
        dealt(THE_OPERA_HOUSE);

        val upper = new ChooseCrossroadsResultEvent(1, BENEVOLENT);
        val lower = new ChooseCrossroadsResultEvent(1, ANTAGONISTIC);
        assertEquals(new BotMove.Choose(1, null), move(choose(1, upper, lower)));
    }

    @Test
    void aHumanDiscardsAnAntagonisticToken() {
        assertEquals(new BotMove.Submit(new DiscardTraumaEvent(1, List.of(ANTAGONISTIC), DISCARD_EXACTLY_1)),
                move(decide(1, DiscardTraumaEvent.class, DISCARD_EXACTLY_1)));
    }

    @Test
    void aHumanTakesADiscardWhileHeHoldsAnAntagonisticToken() {
        val discard = new PlayerDecisionEvent<>(1, DiscardTraumaEvent.class, DISCARD_EXACTLY_1);

        assertEquals(new BotMove.Choose(0, null), move(choose(1, discard, new NoOpEvent(1))));
    }

    @Test
    void aHumanWithOnlyBenevolentTokensKeepsThem() {
        player(1).loseTrauma(ANTAGONISTIC);
        val discard = new PlayerDecisionEvent<>(1, DiscardTraumaEvent.class, DISCARD_EXACTLY_1);

        assertEquals(new BotMove.Choose(1, null), move(choose(1, discard, new NoOpEvent(1))));
    }

    // Roslin has seen Adama's card: she eliminates Gaeta, whom she can't clear.
    @Test
    void thePresidentEliminatesTheTiedHumanHeSuspects() {
        looksAt(2, 3);

        val adama = new ChooseTrialEliminationEvent(2, 3);
        val gaeta = new ChooseTrialEliminationEvent(2, 1);
        assertEquals(new BotMove.Choose(1, null), move(choose(2, adama, gaeta)));
    }

    private void dealt(CrossroadsCard card) {
        val crossroads = new Crossroads(List.of(), List.of());
        crossroads.deal(1, card);
        game.crossroads(crossroads);
    }

    private BotMove move(xyz.zlatanov.frakkintoasters.bot.Situation situation) {
        return policy.propose(situation).orElseThrow().move();
    }
}
