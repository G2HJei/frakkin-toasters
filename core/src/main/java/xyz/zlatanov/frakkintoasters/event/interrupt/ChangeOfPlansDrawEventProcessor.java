package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DRAW_EXACTLY_2;

public class ChangeOfPlansDrawEventProcessor extends EventProcessor<ChangeOfPlansDrawEvent> {

    static Followup draws(GameView game) {
        return all(playersFrom(game, game.turn().currentPlayerNumber()).stream()
                .filter(PlayerView::isHuman)
                .map(human -> new PlayerDecisionEvent<>(human.number(), DrawSkillCardsEvent.class, DRAW_EXACTLY_2))
                .toArray(Event[]::new));
    }

    @Override
    public Followup process() {
        return draws(game);
    }
}
