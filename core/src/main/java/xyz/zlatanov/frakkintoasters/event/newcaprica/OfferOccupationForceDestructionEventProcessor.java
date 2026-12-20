package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.view.NewCapricaBoardView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class OfferOccupationForceDestructionEventProcessor extends EventProcessor<OfferOccupationForceDestructionEvent> {

    @Override
    public Followup process() {
        val board = game.boards().newCaprica();
        val options = NewCapricaBoardView.OCCUPATION_TRACK.stream()
                .filter(location -> board.occupationForces(location) > 0)
                .map(location -> (Event) new DestroyOccupationForceEvent(player.number(), location))
                .toArray(Event[]::new);
        return switch (options.length) {
            case 0 -> NONE;
            case 1 -> single(options[0]);
            default -> one(options);
        };
    }
}
