package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.FollowupUtils;
import xyz.zlatanov.frakkintoasters.event.board.IncreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.Arrays;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.location.newcaprica.ActionSide.takesHumanAction;

public class BreedersCanyonEventProcessor extends LocationActionProcessor<BreedersCanyonEvent> {

    // The jump track isn't used after Galactica's return (rule 8.7.2).
    public static boolean canAct(GameView game) {
        return game.galacticaAway();
    }

    @Override
    protected boolean isValidAction() {
        return takesHumanAction(game, player) && canAct(game);
    }

    // The current player picks among the resources that tie for the highest (rule 13.2).
    @Override
    protected Followup act() {
        val highest = Arrays.stream(Resource.values()).mapToInt(this::level).max().orElseThrow();
        return all(
                one(Arrays.stream(Resource.values())
                        .filter(resource -> level(resource) == highest)
                        .map(resource -> FollowupUtils.lose(resource, 1))
                        .toArray(Event[]::new)),
                single(new IncreaseJumpPreparationEvent()));
    }

    private int level(Resource resource) {
        return switch (resource) {
            case FUEL -> galacticaBoard.fuel();
            case FOOD -> galacticaBoard.food();
            case MORALE -> galacticaBoard.morale();
            case POPULATION -> galacticaBoard.population();
        };
    }
}
