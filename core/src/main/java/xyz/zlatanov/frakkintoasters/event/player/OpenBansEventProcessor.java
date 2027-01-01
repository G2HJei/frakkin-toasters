package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;

import java.util.ArrayList;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.simultaneous;

public class OpenBansEventProcessor extends EventProcessor<OpenBansEvent> {

    @Override
    protected boolean isValid() {
        return event.bansEach() > 0 && event.bansEach() <= BanCharacterEventProcessor.bansEach(game);
    }

    @Override
    public Followup process() {
        List<PlayerDecisionEvent<?>> bans = new ArrayList<>();
        for (var player : playersFrom(game, game.turn().currentPlayerNumber())) {
            for (int ban = 0; ban < event.bansEach(); ban++) {
                bans.add(new PlayerDecisionEvent<>(player.number(), BanCharacterEvent.class));
            }
        }
        return all(simultaneous(bans), single(new RevealBansEvent()));
    }
}
