package xyz.zlatanov.frakkintoasters.event.jump;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.board.GainResourceEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DestroyRaptorEvent;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEvent.Area.RESERVES;

public class RiskResultEventProcessor extends EventProcessor<RiskResultEvent> {

    public static RollFor rollFor(RiskShipsEvent.Risk risk) {
        val source = switch (risk) {
            case CYLON_REFINERY -> RollSource.CYLON_REFINERY;
            case ICY_MOON -> RollSource.ICY_MOON;
            case TYLIUM_PLANET -> RollSource.TYLIUM_PLANET;
        };
        return RollFor.of(source, result -> result >= risk.target());
    }

    @Override
    protected boolean isValid() {
        return event.risk() != null;
    }

    @Override
    public Followup process() {
        val risk = event.risk();
        if (game.turn().dieRoll().result() >= risk.target()) {
            return single(new GainResourceEvent(risk.reward(), risk.amount()));
        }
        return single(risk.vipers() ? new DamageVipersEvent(risk.count(), RESERVES) : new DestroyRaptorEvent());
    }
}
