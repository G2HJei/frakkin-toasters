package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import xyz.zlatanov.frakkintoasters.engine.EngineStatus.Finished;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.EnactProductionQuotasEvent;
import xyz.zlatanov.frakkintoasters.event.deck.Discard1MutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawMutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.GiveQuorumCardToPresidentEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.MovementStepEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.RollSource.PRESIDENT_DETENTION;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.ENACT_PRODUCTION_QUOTAS;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

/**
 * "Detention" through a whole engine: the President's roll, the second Mutiny Card, and the characters chosen after an
 * execution, while Galactica is away.
 */
class NewCapricaDetentionTest extends NewCapricaEngineHarness {

    // "When you play a Quorum Card while on a New Caprica location, roll a die. If 3 or less, you are sent to
    // "Detention"."
    @ParameterizedTest
    @CsvSource({"12, 3, DETENTION", "4, 4, RESISTANCE_HQ"})
    void thePresidentRollsForHisQuorumCard(long seed, int roll, Location place) {
        startAwayFromAJump(KARA_STARBUCK_THRACE, seed, all(single(new MakePresidentEvent(KARA_STARBUCK_THRACE)),
                single(new GiveQuorumCardToPresidentEvent(ENACT_PRODUCTION_QUOTAS)), single(new ActionStepEvent()), CYLONS_WIN));

        choose(1, single(new PlayerDecisionEvent<>(1, ActionEvent.class)));
        play(engine -> engine.submit(1, new EnactProductionQuotasEvent(1)));

        assertEquals(PRESIDENT_DETENTION, game().turn().dieRoll().source());
        assertEquals(roll, game().turn().dieRoll().result());
        assertEquals(place, whereIs(1));
        assertEquals(KARA_STARBUCK_THRACE, game().president());
        assertEquals(new Finished(CYLONS), engine.status(1));
    }

    // The second Mutiny Card sends its player there, and his Movement step asks nothing.
    @Test
    void aMutineerOfTwoCardsStaysInDetention() {
        startAwayFromAJump(KARA_STARBUCK_THRACE, 42, all(single(new DrawMutinyCardEvent(1)), single(new DrawMutinyCardEvent(1)),
                single(new MovementStepEvent()), CYLONS_WIN));

        assertEquals(DETENTION, whereIs(1));
        val held = game().player(1).mutinyCards().cards().getFirst();
        play(engine -> engine.submit(1, new Discard1MutinyCardEvent(1, held)));

        assertEquals(DETENTION, whereIs(1));
        assertEquals(1, game().player(1).mutinyCards().size());
        assertEquals(new Finished(CYLONS), engine.status(1));
    }

    // The new character starts at "Resistance HQ" (rule 14.4.7), and Boomer, after the Sleeper Agent phase, goes to
    // "Detention" from there (rule A2.1.1.15).
    @Test
    void theCharactersChosenAfterAnExecution() {
        startAwayFromAJump(KARA_STARBUCK_THRACE, 42, all(single(new ExecuteEvent(1)), CYLONS_WIN));
        play(engine -> engine.submit(1, new SelectCharacterEvent(1, LEE_APOLLO_ADAMA)));
        assertEquals(RESISTANCE_HQ, whereIs(1));
        assertEquals(new Finished(CYLONS), engine.status(1));

        startAwayFromAJump(KARA_STARBUCK_THRACE, 42, all(single(new ExecuteEvent(1)), CYLONS_WIN));
        play(engine -> engine.submit(1, new SelectCharacterEvent(1, SHARON_BOOMER_VALERII)));
        assertEquals(DETENTION, whereIs(1));
        assertEquals(new Finished(CYLONS), engine.status(1));
    }

    private Location whereIs(int player) {
        return game().locate(game().player(player).character()).orElseThrow();
    }
}
