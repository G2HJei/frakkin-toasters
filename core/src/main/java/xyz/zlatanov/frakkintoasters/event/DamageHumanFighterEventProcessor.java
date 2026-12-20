package xyz.zlatanov.frakkintoasters.event;

import xyz.zlatanov.frakkintoasters.event.character.CharacterPenalties;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEventProcessor;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

public class DamageHumanFighterEventProcessor extends EventProcessor<DamageHumanFighterEvent> {

    @Override
    protected boolean isValid() {
        return event.shipId() != null && canBeDamaged(game, event.shipId());
    }

    @Override
    public Followup process() {
        // "Forced to Eject": Brendan "Hot Dog" Costanza's viper is destroyed instead.
        if (CharacterPenalties.destroyedInsteadOfDamaged(game, event.shipId())) {
            ops.ship(event.shipId()).destroy();
        } else {
            ops.ship(event.shipId()).damage();
        }
        return Followup.NONE;
    }

    // A viper in a space area or in the "Reserves", e.g. for "Dogfight".
    public static boolean canBeDamaged(GameView game, int shipId) {
        return DamageVipersEventProcessor.candidates(game, DamageVipersEvent.Area.SPACE_OR_RESERVES).stream()
                .anyMatch(fighter -> fighter.id() == shipId);
    }
}
