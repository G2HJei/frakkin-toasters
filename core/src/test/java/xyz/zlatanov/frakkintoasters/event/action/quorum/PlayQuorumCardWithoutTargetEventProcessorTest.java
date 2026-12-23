package xyz.zlatanov.frakkintoasters.event.action.quorum;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsOfColorEvent;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.POLITICS;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

class PlayQuorumCardWithoutTargetEventProcessorTest extends EventTestHarness<PlayQuorumCardWithoutTargetEvent> {

    @BeforeEach
    void setUp() {
        player(1).character(LAURA_ROSLIN);
        player(2).character(WILLIAM_ADAMA);
        moveTo(COMMAND, WILLIAM_ADAMA);
        president(LAURA_ROSLIN);
        presidentHand.addOnTop(QuorumCard.values());
    }

    @ParameterizedTest
    @EnumSource(value = QuorumCard.class, names = {"EXECUTE_PRISONER", "PRESIDENTIAL_PARDON", "EULOGY", "CIVILIAN_SELF_DEFENSE"})
    void theCardIsDiscarded(QuorumCard card) {
        execute(new PlayQuorumCardWithoutTargetEvent(1, card));

        assertFollowup(new DiscardPlayedQuorumCardEvent(card));
    }

    // "You must choose a legal target if able."
    @ParameterizedTest
    @EnumSource(value = QuorumCard.class, names = {"EXECUTE_PRISONER", "PRESIDENTIAL_PARDON", "INSPIRATIONAL_SPEECH"})
    void notWithALegalTarget(QuorumCard card) {
        moveTo(BRIG, WILLIAM_ADAMA);

        assertInvalid(new PlayQuorumCardWithoutTargetEvent(1, card));
    }

    // "Draw 2 politics cards and give this card to any other player."
    @ParameterizedTest
    @EnumSource(value = QuorumCard.class, names = "ASSIGN_.*", mode = EnumSource.Mode.MATCH_ALL)
    void theCardsOfTheAssignCardsAreDrawn(QuorumCard card) {
        revealed(2);

        execute(new PlayQuorumCardWithoutTargetEvent(1, card));

        assertFollowup(all(new DrawSkillCardsOfColorEvent(1, POLITICS, 2), new DiscardPlayedQuorumCardEvent(card)));
    }

    @Test
    void theDieOfReleaseCylonMugshotsIsRolled() {
        execute(new PlayQuorumCardWithoutTargetEvent(1, RELEASE_CYLON_MUGSHOTS));

        assertFollowup(rollDie(1, ReleaseCylonMugshotsResultEventProcessor.ROLL_FOR, new ReleaseCylonMugshotsResultEvent()));
    }

    @Test
    void theDieOfAuthorizationOfBrutalForceIsRolled() {
        execute(new PlayQuorumCardWithoutTargetEvent(1, AUTHORIZATION_OF_BRUTAL_FORCE));

        assertFollowup(rollDie(1, AuthorizationOfBrutalForceResultEventProcessor.ROLL_FOR, new AuthorizationOfBrutalForceResultEvent()));
    }

    @Test
    void onlyACardThePlayerHas() {
        presidentHand.remove(EXECUTE_PRISONER);

        assertInvalid(new PlayQuorumCardWithoutTargetEvent(1, EXECUTE_PRISONER));
    }

    @Test
    void onlyThePresident() {
        assertInvalid(new PlayQuorumCardWithoutTargetEvent(2, PRESIDENTIAL_PARDON));
    }

    @Test
    void notWithoutACard() {
        assertInvalid(new PlayQuorumCardWithoutTargetEvent(1, null));
    }

    private void revealed(int playerNumber) {
        player(playerNumber).loyaltyCards().addOnTop(CYLON_REDUCE_MORALE).reveal(CYLON_REDUCE_MORALE);
    }
}
