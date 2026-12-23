package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;

public class DiscardPickedCardsEventProcessor extends EventProcessor<DiscardPickedCardsEvent> {

    @Override
    public Followup process() {
        val picked = game.turn().pickedDiscards();
        ops.settleDiscards();
        return all(playersFrom(game, game.turn().currentPlayerNumber()).stream()
                .filter(player -> picked.containsKey(player.number()))
                .map(player -> new DiscardSkillCardsEvent(player.number(), picked.get(player.number())))
                .toArray(Event[]::new));
    }
}
