package xyz.zlatanov.frakkintoasters.event.action.quorum;

import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardPlays;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsOfColorEvent;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.POLITICS;

public class PlayQuorumCardWithoutTargetEventProcessor extends QuorumCardEventProcessor<PlayQuorumCardWithoutTargetEvent> {

    @Override
    public QuorumCard card() {
        return event.card();
    }

    // "Can one play a Quorum card with no legal target?" "Yes. However, when you play a Quorum card, you must choose a
    // legal target if able." (Corey Konieczka in the BoardGameGeek FAQ)
    @Override
    protected boolean isValidPlay() {
        return !QuorumCardPlays.hasEffect(game, player, card());
    }

    // What the card does besides still happens.
    @Override
    protected Followup resolve() {
        return switch (card()) {
            case ASSIGN_ARBITRATOR, ASSIGN_CHIEF_OF_STAFF, ASSIGN_MISSION_SPECIALIST, ASSIGN_VICE_PRESIDENT ->
                    all(new DrawSkillCardsOfColorEvent(player.number(), POLITICS, 2), thenDiscard());
            case RELEASE_CYLON_MUGSHOTS -> rollDie(player.number(), ReleaseCylonMugshotsResultEventProcessor.ROLL_FOR,
                    new ReleaseCylonMugshotsResultEvent());
            case AUTHORIZATION_OF_BRUTAL_FORCE -> rollDie(player.number(),
                    AuthorizationOfBrutalForceResultEventProcessor.ROLL_FOR, new AuthorizationOfBrutalForceResultEvent());
            default -> single(thenDiscard());
        };
    }
}
