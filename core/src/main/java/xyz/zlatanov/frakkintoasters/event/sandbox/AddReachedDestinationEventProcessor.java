package xyz.zlatanov.frakkintoasters.event.sandbox;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.jump.ObjectiveInstructionsEvent;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class AddReachedDestinationEventProcessor extends EventProcessor<AddReachedDestinationEvent> {

    @Override
    protected boolean isValid() {
        return event.card() != null && game.decks().deck(DeckId.DESTINATION).cards().contains(event.card());
    }

    @Override
    public Followup process() {
        val distanceBefore = game.distanceTraveled();
        ops.sandbox().reachDestination(event.card());
        // the objective's phases the distance reaches, as after a jump's destination: the Sleeper Agent phase, the
        // Crossroads phase
        return single(new ObjectiveInstructionsEvent(distanceBefore));
    }
}
