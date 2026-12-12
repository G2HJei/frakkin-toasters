package xyz.zlatanov.frakkintoasters.event.turn;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ally.DealStartingAlliesEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawStartingTraumaEvent;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;

public class SetUpTraumaAndAlliesEventProcessor extends EventProcessor<SetUpTraumaAndAlliesEvent> {

    @Override
    protected boolean isValid() {
        return game.objective() == ObjectiveCard.IONIAN_NEBULA;
    }

    // Each player draws 3 trauma tokens, clockwise from the first player, then the first allies are dealt.
    @Override
    public Followup process() {
        return all(Stream.concat(
                        playersFrom(game, game.turn().currentPlayerNumber()).stream()
                                .map(player -> new DrawStartingTraumaEvent(player.number())),
                        Stream.of(new DealStartingAlliesEvent()))
                .toArray(Event[]::new));
    }
}
