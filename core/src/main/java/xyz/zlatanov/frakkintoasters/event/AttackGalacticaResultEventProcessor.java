package xyz.zlatanov.frakkintoasters.event;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import static xyz.zlatanov.frakkintoasters.event.AttackGalacticaEventProcessor.canAttackGalactica;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.damageGalactica;
import static xyz.zlatanov.frakkintoasters.state.RollKind.BASESTAR_ATTACK;
import static xyz.zlatanov.frakkintoasters.state.RollKind.RAIDER_ATTACK;

public class AttackGalacticaResultEventProcessor extends EventProcessor<AttackGalacticaResultEvent> {

    static final int LOWEST_ROLL_FOR_A_RAIDER   = 8;
    static final int LOWEST_ROLL_FOR_A_BASESTAR = 4;

    @Override
    protected boolean isValid() {
        return canAttackGalactica(game, event.cylonShipId());
    }

    @Override
    public Followup process() {
        return hits(game, event.cylonShipId(), game.turn().dieRoll().result()) ? damageGalactica() : NONE;
    }

    public static RollFor rollFor(GameView game, int cylonShipId) {
        return RollFor.of(byRaider(game, cylonShipId) ? RAIDER_ATTACK : BASESTAR_ATTACK, result -> hits(game, cylonShipId, result));
    }

    private static boolean hits(GameView game, int cylonShipId, int result) {
        return result >= (byRaider(game, cylonShipId) ? LOWEST_ROLL_FOR_A_RAIDER : LOWEST_ROLL_FOR_A_BASESTAR);
    }

    private static boolean byRaider(GameView game, int cylonShipId) {
        return game.boards().galactica().shipInSpace(cylonShipId, Ship.class) instanceof Raider;
    }
}
