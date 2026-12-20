package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.FollowupUtils;
import xyz.zlatanov.frakkintoasters.event.character.FriendsInLowPlacesEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.DETENTION;

public class DetentionEventProcessor extends LocationActionProcessor<DetentionEvent> {

    @Override
    protected Followup act() {
        // The pass result moves the character who took the action, so he is the target.
        ops.skillCheck().start(DETENTION, player.number());
        return allOf(FriendsInLowPlacesEventProcessor.offer(game), FollowupUtils.beforeSkillCheckFollowups(game));
    }
}
