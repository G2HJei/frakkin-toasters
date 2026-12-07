package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;

import java.util.List;

public class StackCrisisCardEventProcessor extends EventProcessor<StackCrisisCardEvent> {

    @Override
    public Followup process() {
        ops.player(1).putBack(DeckId.CRISIS, List.of(event.card()), List.of());
        return Followup.NONE;
    }
}
