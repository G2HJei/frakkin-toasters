package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.FollowupUtils;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.location.newcaprica.ActionSide.takesHumanAction;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.RESISTANCE_HQ;

public class ResistanceHqEventProcessor extends LocationActionProcessor<ResistanceHqEvent> {

    public static boolean canAct(GameView game, PlayerView player) {
        return game.players().stream().anyMatch(target -> isTarget(game, player, target));
    }

    @Override
    protected boolean isValidAction() {
        return takesHumanAction(game, player) && isPlayer(event.targetPlayer()) && isTarget(game, player, game.player(event.targetPlayer()));
    }

    @Override
    protected Followup act() {
        ops.skillCheck().start(RESISTANCE_HQ, event.targetPlayer());
        return FollowupUtils.beforeSkillCheckFollowups(game);
    }

    // another character: nobody asks for his own execution (choices.md)
    private static boolean isTarget(GameView game, PlayerView player, PlayerView target) {
        return target.number() != player.number() && game.onNewCaprica(target);
    }
}
