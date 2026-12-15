package xyz.zlatanov.frakkintoasters.event.location.cylon;

import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscards;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class HubDestroyedEventProcessor extends LocationActionProcessor<HubDestroyedEvent> {

    static final int DISCARDS = 3;

    // The discard is what the action needs. With no Super Crisis Card in the deck or its discard pile (rule 13.4: the
    // discards are shuffled in first), the player still discards and moves (see choices.md).
    public static boolean canAct(PlayerView player) {
        return player.skillCards().size() >= DISCARDS;
    }

    @Override
    protected Followup act() {
        return all(single(ForcedDiscards.cost(game, player.number(), DISCARDS)),
                single(new HubDestroyedDrawEvent(player.number())));
    }
}
