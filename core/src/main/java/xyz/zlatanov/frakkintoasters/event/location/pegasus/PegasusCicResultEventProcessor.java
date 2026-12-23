package xyz.zlatanov.frakkintoasters.event.location.pegasus;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ship.DamageBasestarEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamagePegasusEvent;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import static xyz.zlatanov.frakkintoasters.event.AttackCylonShipResultEventProcessor.bonusAgainst;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.location.pegasus.PegasusCicEventProcessor.isBasestarInSpace;

public class PegasusCicResultEventProcessor extends EventProcessor<PegasusCicResultEvent> {

    @Override
    protected boolean isValid() {
        return isBasestarInSpace(game, event.basestarId());
    }

    private static final int HIGHEST_ROLL_TO_DAMAGE_PEGASUS = 3;
    private static final int HIGHEST_ROLL_TO_DAMAGE_ONCE    = 6;

    public static RollFor rollFor(GameView game, int basestarId) {
        val bonus = bonus(game, basestarId);
        return RollFor.of(RollSource.PEGASUS_CIC, result -> basestarDamage(result + bonus));
    }

    @Override
    public Followup process() {
        val damageBasestar = new DamageBasestarEvent(event.basestarId());
        val dieRoll = game.turn().dieRoll();
        // "Hotshot" and "Longshot" are no die roll (AttackCylonShipResultEventProcessor)
        val bonus = dieRoll.fixed() ? 0 : bonus(game, event.basestarId());
        return switch (basestarDamage(dieRoll.result() + bonus)) {
            case 0 -> single(new DamagePegasusEvent());
            case 1 -> single(damageBasestar);
            default -> all(damageBasestar, damageBasestar);
        };
    }

    private static int bonus(GameView game, int basestarId) {
        return bonusAgainst(game.boards().galactica().shipInSpace(basestarId, Ship.class));
    }

    // Pegasus takes the damage instead on a low roll
    private static int basestarDamage(int roll) {
        if (roll <= HIGHEST_ROLL_TO_DAMAGE_PEGASUS) {
            return 0;
        }
        return roll <= HIGHEST_ROLL_TO_DAMAGE_ONCE ? 1 : 2;
    }
}
