package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardPlays;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.location.newcaprica.ActionSide.takesHumanAction;

public class OccupationAuthorityEventProcessor extends LocationActionProcessor<OccupationAuthorityEvent> {

    public static boolean canAct(GameView game, PlayerView player) {
        return player.character() == game.president();
    }

    @Override
    protected boolean isValidAction() {
        return takesHumanAction(game, player) && canAct(game, player);
    }

    @Override
    protected Followup act() {
        if (game.decks().quorumCardsLeft() > 0) {
            ops.titles().drawQuorumCard();
        }
        return QuorumCardPlays.canPlayAny(game, player)
                ? one(new PlayerDecisionEvent<>(player.number(), QuorumCardEvent.class), new NoOpEvent(player.number()))
                : NONE;
    }
}
